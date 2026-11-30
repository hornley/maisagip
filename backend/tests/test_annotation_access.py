import io

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient
from PIL import Image

from backend.app import annotation_api, auth, auth_api, collaboration_db as db, config, dataset_api
from backend.app.manage_accounts import bootstrap_owner, create_annotator


@pytest.fixture
def clients(tmp_path, monkeypatch):
    data_dir = tmp_path / "data"
    secret = tmp_path / "session.key"
    secret.write_bytes(b"a" * 48)
    secret.chmod(0o600)
    monkeypatch.setattr(config, "DATA_DIR", data_dir)
    monkeypatch.setattr(config, "ORIGINALS_DIR", data_dir / "raw" / "originals")
    monkeypatch.setattr(config, "ANNOTATION_DB_PATH", tmp_path / "annotation.sqlite3")
    monkeypatch.setattr(config, "ANNOTATION_SECRET_FILE", secret)
    auth.clear_login_failures()
    db.init_db()
    bootstrap_owner("owner", password="owner-password-long")
    create_annotator("sam", password="annotator-password-long")
    create_annotator("lee", password="annotator-password-long")

    app = FastAPI()
    app.add_middleware(auth.AuthMiddleware)
    app.include_router(auth_api.router)
    app.include_router(annotation_api.router)
    app.include_router(dataset_api.router)

    owner = TestClient(app, base_url="https://testserver")
    annotator = TestClient(app, base_url="https://testserver")
    second_annotator = TestClient(app, base_url="https://testserver")
    owner_auth = _login(owner, "owner", "owner-password-long")
    sam_auth = _login(annotator, "sam", "annotator-password-long")
    lee_auth = _login(second_annotator, "lee", "annotator-password-long")
    _make_ear("ear001", views=(1, 2), labeled=(1,))
    _make_ear("ear002", views=(1,), labeled=(1,))
    return {
        "owner": owner,
        "annotator": annotator,
        "second_annotator": second_annotator,
        "owner_auth": owner_auth,
        "sam_auth": sam_auth,
        "lee_auth": lee_auth,
        "data_dir": data_dir,
    }


def _login(client, username, password):
    response = client.post(
        "/auth/login",
        json={"username": username, "password": password},
        headers={"origin": "https://testserver"},
    )
    assert response.status_code == 200, response.text
    return {"cookie": response.headers["set-cookie"].split(";", 1)[0], "csrf": response.json()["csrf_token"]}


def _headers(credentials, *, if_match=None):
    headers = {
        "origin": "https://testserver",
        "cookie": credentials["cookie"],
        "x-csrf-token": credentials["csrf"],
    }
    if if_match is not None:
        headers["if-match"] = if_match
    return headers


def _make_ear(ear_id, views=(1,), labeled=()):
    raw = config.DATA_DIR / "raw"
    classifier = raw / "classifier" / "yellow_sweet_corn"
    detector_images = raw / "detector" / "images"
    labels = raw / "detector" / "labels"
    for directory in (classifier, detector_images, labels):
        directory.mkdir(parents=True, exist_ok=True)
    for view in views:
        name = f"{ear_id}_v{view}.jpg"
        image_path = detector_images / name
        Image.new("RGB", (48, 48), color=(view * 30, 20, 100)).save(image_path, format="JPEG")
        Image.open(image_path).save(classifier / name, format="JPEG")
        if view in labeled:
            (labels / f"{ear_id}_v{view}.txt").write_text("0 0.5 0.5 0.8 0.8\n", encoding="utf-8")


def _png_bytes():
    buffer = io.BytesIO()
    Image.new("RGB", (8, 8), color=(10, 20, 30)).save(buffer, format="PNG")
    return buffer.getvalue()


def _assign(client, credentials, ear_id, user_id):
    response = client.put(
        f"/annotation/assignments/{ear_id}",
        json={"user_id": user_id},
        headers=_headers(credentials),
    )
    assert response.status_code == 200, response.text
    return response.json()


def test_unauthenticated_dataset_and_annotation_routes_are_blocked(clients):
    anonymous = TestClient(clients["owner"].app, base_url="https://testserver")
    routes = [
        ("GET", "/dataset/stats"),
        ("GET", "/dataset/ears"),
        ("GET", "/dataset/validate"),
        ("POST", "/dataset/ears"),
        ("POST", "/dataset/bulk-ears"),
        ("POST", "/dataset/ears/ear001/labels"),
        ("PUT", "/dataset/ears/ear001/labels/1"),
        ("PUT", "/dataset/ears/ear001/labels/bulk"),
        ("POST", "/dataset/ears/ear001/labels/bulk"),
        ("GET", "/dataset/ears/ear001/views/1/image"),
        ("GET", "/dataset/ears/ear001/views/1/label"),
        ("DELETE", "/dataset/ears/ear001"),
        ("GET", "/dataset/ground-truth"),
        ("PUT", "/dataset/ground-truth"),
        ("POST", "/dataset/split"),
        ("GET", "/annotation/workspace"),
        ("GET", "/annotation/assignments"),
        ("GET", "/annotation/ears/ear001/annotation"),
        ("PUT", "/annotation/ears/ear001/annotation"),
        ("PUT", "/annotation/ears/ear001/complete"),
        ("GET", "/annotation/export"),
    ]
    for method, path in routes:
        response = anonymous.request(method, path, json={} if method in {"PUT", "POST"} else None)
        assert response.status_code == 401, f"{method} {path}: {response.status_code} {response.text}"
    response = anonymous.put("/annotation/assignments/ear001", json={"user_id": 2})
    assert response.status_code == 401


def test_assignments_scope_workspace_images_labels_and_counts(clients):
    _assign(clients["owner"], clients["owner_auth"], "ear001", 2)

    workspace = clients["annotator"].get("/annotation/workspace").json()["ears"]
    assert [row["ear_id"] for row in workspace] == ["ear001"]
    assert workspace[0]["status"] == "assigned"
    assert [row["view"] for row in workspace[0]["labels"]] == [1, 2]
    assert workspace[0]["labels"][0]["valid"]
    assert not workspace[0]["labels"][1]["labeled"]

    assert clients["annotator"].get("/dataset/ears/ear001/views/1/image").status_code == 200
    assert clients["annotator"].get("/dataset/ears/ear001/views/1/label").status_code == 200
    assert clients["annotator"].get("/dataset/ears/ear002/views/1/image").status_code == 404
    assert clients["annotator"].get("/dataset/ears/ear002/views/1/label").status_code == 404
    owner_label = clients["owner"].get("/dataset/ears/ear002/views/1/label")
    denied_write = clients["annotator"].put(
        "/dataset/ears/ear002/labels/1",
        files={"label": ("ear002_v1.txt", b"0 0.5 0.5 0.5 0.5\n", "text/plain")},
        headers=_headers(clients["sam_auth"], if_match=owner_label.headers["etag"]),
    )
    assert denied_write.status_code == 404
    assert (clients["data_dir"] / "raw/detector/labels/ear002_v1.txt").read_text() == "0 0.5 0.5 0.8 0.8\n"

    stats = clients["annotator"].get("/dataset/stats").json()
    assert stats["ears"] == 1
    assert stats["detector_images"] == 2
    assert stats["missing_labels"] == ["ear001_v2.jpg"]
    assert clients["annotator"].get("/dataset/validate").status_code == 403
    assert clients["annotator"].get("/dataset/ground-truth").status_code == 403
    assert clients["annotator"].get("/annotation/export").status_code == 403


def test_reassignment_revokes_open_session_access(clients):
    _assign(clients["owner"], clients["owner_auth"], "ear001", 2)
    assert clients["annotator"].get("/dataset/ears/ear001/views/1/image").status_code == 200

    _assign(clients["owner"], clients["owner_auth"], "ear001", 3)

    assert clients["annotator"].get("/dataset/ears/ear001/views/1/image").status_code == 404
    assert clients["annotator"].get("/dataset/ears/ear001/views/1/label").status_code == 404
    assert [row["ear_id"] for row in clients["annotator"].get("/annotation/workspace").json()["ears"]] == []
    assert clients["second_annotator"].get("/dataset/ears/ear001/views/1/image").status_code == 200


def test_owner_only_dataset_operations_and_assignment_validation(clients):
    owner_response = clients["owner"].get("/dataset/validate")
    assert owner_response.status_code == 200
    for path in ("/dataset/ground-truth", "/annotation/assignments"):
        assert clients["annotator"].get(path).status_code == 403
    assert clients["annotator"].delete(
        "/dataset/ears/ear001", headers=_headers(clients["sam_auth"])
    ).status_code == 403
    assert clients["annotator"].post(
        "/dataset/split?confirm=true", headers=_headers(clients["sam_auth"])
    ).status_code == 403
    upload = clients["annotator"].post(
        "/dataset/ears",
        data={"ear_id": "ear003", "variety": "yellow_sweet_corn"},
        files={"images": ("photo.png", _png_bytes(), "image/png")},
        headers=_headers(clients["sam_auth"]),
    )
    assert upload.status_code == 403
    bad = clients["owner"].put(
        "/annotation/assignments/ear001", json={"user_id": 1}, headers=_headers(clients["owner_auth"])
    )
    assert bad.status_code == 400


def test_unassigned_annotator_cannot_read_or_write_ear_metadata(clients):
    response = clients["annotator"].get("/annotation/ears/ear001/annotation")
    assert response.status_code == 404
    response = clients["annotator"].put(
        "/annotation/ears/ear001/annotation",
        json={"appearance_state": "dry_appearance"},
        headers=_headers(clients["sam_auth"], if_match='"r0-empty"'),
    )
    assert response.status_code == 404
