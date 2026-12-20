from datetime import datetime

from fastapi.testclient import TestClient
from google.api_core.exceptions import AlreadyExists

from app.main import app
from app.v2 import current_uid, database


class FakeDocument:
    def __init__(self, doc_id):
        self.id = doc_id
        self.exists = False
        self.data = None
        self.collections = {}

    def batch(self):
        return FakeBatch()

    def collection(self, name):
        return self.collections.setdefault(name, FakeCollection())

    def set(self, data):
        self.exists = True
        self.data = data

    def get(self):
        return self

    def to_dict(self):
        return self.data

    def update(self, data):
        self.data.update(data)

    def delete(self):
        self.exists = False


class FakeBatch:
    def __init__(self):
        self.creates = []

    def create(self, ref, data):
        self.creates.append((ref, data))

    def commit(self):
        if any(ref.exists for ref, _ in self.creates):
            raise AlreadyExists("Document already exists")
        for ref, data in self.creates:
            ref.set(data)


class FakeCollection:
    def __init__(self):
        self.docs = {}

    def document(self, name):
        return self.docs.setdefault(name, FakeDocument(name))

    def limit(self, amount):
        return FakeQuery(self.docs, amount)


class FakeQuery:
    def __init__(self, docs, amount):
        self.docs = docs
        self.amount = amount

    def stream(self):
        return [doc for doc in self.docs.values() if doc.exists][:self.amount]


def test_missing_auth_rejected():
    with TestClient(app) as client:
        assert client.get("/api/v2/session").status_code == 401


def test_online_calendar_task_lifecycle_and_user_isolation():
    fake = FakeDocument("root")
    uid = "first-test-user"
    app.dependency_overrides[current_uid] = lambda: uid
    app.dependency_overrides[database] = lambda: fake
    try:
        with TestClient(app) as client:
            response = client.post(
                "/api/v2/tasks",
                json={"title": "First task", "due_at": "2026-12-20T15:00:00Z"},
            )
            assert response.status_code == 201, response.text
            task = response.json()
            task_url = "/api/v2/tasks/" + task["id"]
            assert datetime.fromisoformat(task["due_at"]) == datetime.fromisoformat(
                "2026-12-20T15:00:00+00:00"
            )
            assert client.get("/api/v2/tasks").json() == [task]

            changed = {"title": "Updated task", "due_at": task["due_at"], "completed": True}
            uid = "second-test-user"
            assert client.get("/api/v2/tasks").json() == []
            assert client.put(task_url, json=changed).status_code == 404
            assert client.delete(task_url).status_code == 404

            uid = "first-test-user"
            edited = client.put(task_url, json=changed)
            assert edited.status_code == 200, edited.text
            assert edited.json()["title"] == "Updated task"
            assert client.get("/api/v2/tasks").json()[0]["completed"] is True
            assert client.delete(task_url).status_code == 204
            assert client.get("/api/v2/tasks").json() == []
    finally:
        app.dependency_overrides.clear()


def test_offline_upload_retries_do_not_duplicate_overwrite_or_restore_tasks():
    fake = FakeDocument("root")
    uid = "first-test-user"
    endpoint = "/api/v2/tasks/offline/11111111-2222-4333-8444-555555555555"
    payload = {"title": "Saved in airplane mode"}
    app.dependency_overrides[current_uid] = lambda: uid
    app.dependency_overrides[database] = lambda: fake
    try:
        with TestClient(app) as client:
            saved = client.put(endpoint, json=payload)
            assert saved.status_code == 200, saved.text
            task_id = saved.json()["id"]
            task_path = "/api/v2/tasks/" + task_id
            assert client.put(task_path, json={"title": "Edited online"}).status_code == 200

            assert client.put(endpoint, json=payload).json() == {"id": task_id}
            assert [task["title"] for task in client.get("/api/v2/tasks").json()] == ["Edited online"]

            uid = "second-test-user"
            assert client.get("/api/v2/tasks").json() == []
            assert client.put(endpoint, json=payload).status_code == 200

            uid = "first-test-user"
            assert client.delete(task_path).status_code == 204
            assert client.put(endpoint, json=payload).json() == {"id": task_id}
            assert client.get("/api/v2/tasks").json() == []

            uid = "second-test-user"
            assert [task["title"] for task in client.get("/api/v2/tasks").json()] == [payload["title"]]
            assert client.put("/api/v2/tasks/offline/not-a-uuid", json=payload).status_code == 422
    finally:
        app.dependency_overrides.clear()
