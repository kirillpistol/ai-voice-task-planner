from datetime import datetime, timezone
from typing import Optional
from uuid import UUID, uuid4

from fastapi import APIRouter, Depends, Header, HTTPException, Query, status
from firebase_admin import auth as firebase_auth
import firebase_admin
from google.api_core.exceptions import AlreadyExists
from google.cloud import firestore
from pydantic import BaseModel, Field

router = APIRouter(prefix="/api/v2", tags=["v2"])
MAX_PAGE_SIZE = 100


def current_uid(authorization: Optional[str] = Header(default=None)) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Bearer token required")
    token = authorization[7:].strip()
    if not token:
        raise HTTPException(status_code=401, detail="Bearer token required")
    try:
        firebase_admin.get_app()
    except ValueError:
        firebase_admin.initialize_app()
    try:
        decoded = firebase_auth.verify_id_token(token, check_revoked=True)
        uid = decoded.get("uid")
        if not isinstance(uid, str) or not uid:
            raise ValueError("Invalid uid")
        return uid
    except Exception:
        raise HTTPException(status_code=401, detail="Invalid or revoked token")


def database():
    return firestore.Client()


class TaskInput(BaseModel):
    title: str = Field(min_length=1, max_length=200)
    description: str = Field(default="", max_length=5000)
    due_at: Optional[datetime] = None
    completed: bool = False


class TaskOutput(TaskInput):
    id: str


def task_collection(uid: str, db):
    return db.collection("users").document(uid).collection("tasks")


@router.get("/session")
def session(uid: str = Depends(current_uid)):
    return {"uid": uid}


@router.post("/tasks", response_model=TaskOutput, status_code=status.HTTP_201_CREATED)
def create_task(task: TaskInput, uid: str = Depends(current_uid), db=Depends(database)):
    task_id = uuid4().hex
    payload = task.model_dump(mode="json")
    payload["created_at"] = datetime.now(timezone.utc).isoformat()
    task_collection(uid, db).document(task_id).set(payload)
    return TaskOutput(id=task_id, **task.model_dump())


class OfflineTaskReceipt(BaseModel):
    id: str


@router.put("/tasks/offline/{operation_id}", response_model=OfflineTaskReceipt)
def sync_offline_task(operation_id: UUID, task: TaskInput,
                      uid: str = Depends(current_uid), db=Depends(database)):
    """Create one task per client operation. Replays never overwrite or restore it."""
    task_id = f"sync-{operation_id.hex}"
    user_ref = db.collection("users").document(uid)
    receipt_ref = user_ref.collection("task_create_receipts").document(operation_id.hex)
    task_ref = task_collection(uid, db).document(task_id)
    payload = task.model_dump(mode="json")
    payload["created_at"] = datetime.now(timezone.utc).isoformat()
    batch = db.batch()
    # Both preconditioned creates commit atomically, even when requests race.
    batch.create(receipt_ref, {"task_id": task_id})
    batch.create(task_ref, payload)
    try:
        batch.commit()
    except AlreadyExists:
        receipt = receipt_ref.get()
        if not receipt.exists or receipt.to_dict().get("task_id") != task_id:
            raise HTTPException(status_code=409, detail="Offline task ID conflict")
    return OfflineTaskReceipt(id=task_id)


@router.get("/tasks", response_model=list[TaskOutput])
def list_tasks(limit: int = Query(default=50, ge=1, le=MAX_PAGE_SIZE),
               uid: str = Depends(current_uid), db=Depends(database)):
    docs = task_collection(uid, db).limit(limit).stream()
    return [TaskOutput(id=doc.id, **{k: v for k, v in doc.to_dict().items()
                                     if k in TaskInput.model_fields}) for doc in docs]


@router.put("/tasks/{task_id}", response_model=TaskOutput)
def update_task(task_id: str, task: TaskInput, uid: str = Depends(current_uid),
                db=Depends(database)):
    ref = task_collection(uid, db).document(task_id)
    if not ref.get().exists:
        raise HTTPException(status_code=404, detail="Task not found")
    ref.update(task.model_dump(mode="json"))
    return TaskOutput(id=task_id, **task.model_dump())


@router.delete("/tasks/{task_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_task(task_id: str, uid: str = Depends(current_uid), db=Depends(database)):
    ref = task_collection(uid, db).document(task_id)
    if not ref.get().exists:
        raise HTTPException(status_code=404, detail="Task not found")
    ref.delete()
    return None
