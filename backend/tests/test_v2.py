from datetime import datetime

from fastapi.testclient import TestClient

from app.main import app
from app.v2 import current_uid, database


class FakeDocument:
    def __init__(self, doc_id):
        self.id = doc_id
        self.exists = False
        self.data = None
        self.collections = {}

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
