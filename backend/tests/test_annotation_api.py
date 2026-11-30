import io
import base64
import json
import threading
import zipfile
from concurrent.futures import ThreadPoolExecutor

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient
from PIL import Image

from backend.app import annotation_api, auth, auth_api, collaboration_db as db, config, dataset_api
from backend.app.manage_accounts import bootstrap_owner, create_annotator


@pytest.fixture
def app_clients(tmp_path, monkeypatch):
    data_dir = tmp_path / "data"
    secret = tmp_path / "session.key"
    secret.write_bytes(b"b" * 48)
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
    owner_auth = _login(owner, "owner", "owner-password-long")
    sam_auth = _login(annotator, "sam", "annotator-password-long")
    _make_ear(data_dir, "ear001", views=(1, 2), labeled=(1,))
    return owner, annotator, owner_auth, sam_auth, data_dir


def _login(client, username, password):
    response = client.post(
        "/auth/login", json={"username": username, "password": password},
        headers={"origin": "https://testserver"},
    )
    assert response.status_code == 200, response.text
    return {"cookie": response.headers["set-cookie"].split(";", 1)[0], "csrf": response.json()["csrf_token"]}


def _headers(credentials, etag=None):
    result = {
        "origin": "https://testserver",
        "cookie": credentials["cookie"],
        "x-csrf-token": credentials["csrf"],
    }
    if etag is not None:
        result["if-match"] = etag
    return result


def _make_ear(data_dir, ear_id, views=(1,), labeled=()):
    raw = data_dir / "raw"
    classifier = raw / "classifier" / "yellow_sweet_corn"
    images = raw / "detector" / "images"
    labels = raw / "detector" / "labels"
    for directory in (classifier, images, labels):
        directory.mkdir(parents=True, exist_ok=True)
    for view in views:
        name = f"{ear_id}_v{view}.jpg"
        image_path = images / name
        Image.new("RGB", (64, 64), color=(view * 25, 40, 150)).save(image_path, format="JPEG")
        Image.open(image_path).save(classifier / name, format="JPEG")
        if view in labeled:
            (labels / f"{ear_id}_v{view}.txt").write_text("0 0.5 0.5 0.8 0.8\n", encoding="utf-8")


def _assign(client, credentials, user_id=2):
    response = client.put(
        "/annotation/assignments/ear001",
        json={"user_id": user_id},
        headers=_headers(credentials),
    )
    assert response.status_code == 200, response.text
    return response.json()


def _valid_label(x=0.5):
    return f"0 {x} 0.5 0.4 0.4\n".encode()


def test_label_writes_require_etag_and_detect_stale_content(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    loaded = annotator.get("/dataset/ears/ear001/views/1/label")
    assert loaded.status_code == 200
    etag = loaded.headers["etag"]

    missing = annotator.put(
        "/dataset/ears/ear001/labels/1",
        files={"label": ("ear001_v1.txt", _valid_label(0.4), "text/plain")},
        headers=_headers(sam_auth),
    )
    assert missing.status_code == 428

    saved = annotator.put(
        "/dataset/ears/ear001/labels/1",
        files={"label": ("ear001_v1.txt", _valid_label(0.4), "text/plain")},
        headers=_headers(sam_auth, etag),
    )
    assert saved.status_code == 200, saved.text
    assert saved.headers["etag"] != etag
    assert (data_dir / "raw/detector/labels/ear001_v1.txt").read_bytes() == _valid_label(0.4)
    stale = annotator.put(
        "/dataset/ears/ear001/labels/1",
        files={"label": ("ear001_v1.txt", _valid_label(0.7), "text/plain")},
        headers=_headers(sam_auth, etag),
    )
    assert stale.status_code == 409
    assert (data_dir / "raw/detector/labels/ear001_v1.txt").read_bytes() == _valid_label(0.4)
    with db.connect() as conn:
        revision = conn.execute(
            "SELECT revision FROM label_revisions WHERE ear_id='ear001' AND view=1"
        ).fetchone()[0]
        status = conn.execute("SELECT status FROM ear_assignments WHERE ear_id='ear001'").fetchone()[0]
    assert revision == 1
    assert status == "in_progress"


def test_owner_alternate_label_writes_are_disabled_without_revision_protocol(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    path = data_dir / "raw/detector/labels/ear001_v1.txt"
    original = path.read_bytes()
    headers = _headers(owner_auth)
    new_label = _valid_label(0.4)
    requests = [
        owner.post(
            "/dataset/ears/ear001/labels",
            files={"view": (None, "1"), "label": ("ear001_v1.txt", new_label, "text/plain")},
            headers=headers,
        ),
        owner.put(
            "/dataset/ears/ear001/labels/bulk",
            files=[("views", (None, "1")), ("labels", ("ear001_v1.txt", new_label, "text/plain"))],
            headers=headers,
        ),
        owner.post(
            "/dataset/ears/ear001/labels/bulk",
            files=[("views", (None, "1")), ("labels", ("ear001_v1.txt", new_label, "text/plain"))],
            headers=headers,
        ),
    ]
    assert [response.status_code for response in requests] == [405, 405, 405]
    assert path.read_bytes() == original


def test_parallel_same_view_writes_conflict_but_different_views_succeed(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    loaded = annotator.get("/dataset/ears/ear001/views/1/label")
    etag = loaded.headers["etag"]
    barrier = threading.Barrier(2)

    def save_same_view(x):
        barrier.wait(timeout=5)
        return annotator.put(
            "/dataset/ears/ear001/labels/1",
            files={"label": ("ear001_v1.txt", _valid_label(x), "text/plain")},
            headers=_headers(sam_auth, etag),
        )

    with ThreadPoolExecutor(max_workers=2) as pool:
        same_view = list(pool.map(save_same_view, (0.3, 0.7)))
    assert sorted(response.status_code for response in same_view) == [200, 409]
    assert (data_dir / "raw/detector/labels/ear001_v1.txt").read_text().startswith("0 0.")

    workspace = annotator.get("/annotation/workspace").json()["ears"][0]
    tags = {item["view"]: item["etag"] for item in workspace["labels"]}
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(
            lambda view: annotator.put(
                f"/dataset/ears/ear001/labels/{view}",
                files={"label": (f"ear001_v{view}.txt", _valid_label(0.5), "text/plain")},
                headers=_headers(sam_auth, tags[view]),
            ),
            (1, 2),
        ))
    assert [response.status_code for response in results] == [200, 200]


def test_label_save_racing_with_reassignment_serializes_before_assignment_change(app_clients, monkeypatch):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    loaded = annotator.get("/dataset/ears/ear001/views/1/label")
    etag = loaded.headers["etag"]
    entered = threading.Event()
    release = threading.Event()
    original_check = dataset_api._assert_ear_access

    def pause_inside_write_transaction(conn, actor, ear_id):
        original_check(conn, actor, ear_id)
        if actor["username"] == "sam" and conn.in_transaction:
            entered.set()
            assert release.wait(timeout=5)

    monkeypatch.setattr(dataset_api, "_assert_ear_access", pause_inside_write_transaction)

    def delayed_save():
        return annotator.put(
            "/dataset/ears/ear001/labels/1",
            files={"label": ("ear001_v1.txt", _valid_label(0.4), "text/plain")},
            headers=_headers(sam_auth, etag),
        )

    with ThreadPoolExecutor(max_workers=2) as pool:
        save_future = pool.submit(delayed_save)
        assert entered.wait(timeout=5)
        assignment_future = pool.submit(
            owner.put,
            "/annotation/assignments/ear001",
            json={"user_id": 3},
            headers=_headers(owner_auth),
        )
        release.set()
        response = save_future.result(timeout=10)
        assignment = assignment_future.result(timeout=10)
    assert assignment.status_code == 200
    assert response.status_code in {200, 404}
    content = (data_dir / "raw/detector/labels/ear001_v1.txt").read_bytes()
    if response.status_code == 200:
        assert content == _valid_label(0.4)
    else:
        assert content == b"0 0.5 0.5 0.8 0.8\n"
    assert annotator.get("/dataset/ears/ear001/views/1/image").status_code == 404
    with db.connect() as conn:
        assignment = conn.execute("SELECT user_id,status FROM ear_assignments WHERE ear_id='ear001'").fetchone()
    assert assignment["user_id"] == 3
    assert assignment["status"] == "assigned"


def test_completion_requires_valid_labels_for_all_views_and_persists(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    incomplete = annotator.put(
        "/annotation/ears/ear001/complete", headers=_headers(sam_auth)
    )
    assert incomplete.status_code == 409
    assert incomplete.json()["detail"]["incomplete_views"] == [2]

    workspace = annotator.get("/annotation/workspace").json()["ears"][0]
    etag = next(item["etag"] for item in workspace["labels"] if item["view"] == 2)
    saved = annotator.put(
        "/dataset/ears/ear001/labels/2",
        files={"label": ("ear001_v2.txt", _valid_label(), "text/plain")},
        headers=_headers(sam_auth, etag),
    )
    assert saved.status_code == 200
    complete = annotator.put("/annotation/ears/ear001/complete", headers=_headers(sam_auth))
    assert complete.status_code == 200
    assert complete.json()["status"] == "complete"

    _assign(owner, owner_auth)
    assert annotator.get("/annotation/workspace").json()["ears"][0]["status"] == "assigned"
    with db.connect() as conn:
        assert conn.execute("SELECT status FROM ear_assignments WHERE ear_id='ear001'").fetchone()[0] == "assigned"


def test_metadata_revisions_preserve_legacy_appearance_csv_and_export_contents(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    raw = data_dir / "raw"
    appearance = raw / "appearance_state.csv"
    appearance.write_text("ear_id,appearance_state\near001,plump_appearance\n", encoding="utf-8")

    loaded = annotator.get("/annotation/ears/ear001/annotation")
    assert loaded.status_code == 200
    assert loaded.json()["appearance_state"] == "plump_appearance"
    saved = annotator.put(
        "/annotation/ears/ear001/annotation",
        json={"appearance_state": "semi_dry_appearance", "kernel_uniformity": "semi_uniform", "grading_class": "Class I"},
        headers=_headers(sam_auth, loaded.headers["etag"]),
    )
    assert saved.status_code == 200, saved.text
    assert appearance.read_text(encoding="utf-8").startswith("ear_id,appearance_state,kernel_uniformity\n")
    assert "ear001,semi_dry_appearance,semi_uniform" in appearance.read_text(encoding="utf-8")
    assert (raw / "grading_class.csv").read_text(encoding="utf-8").splitlines() == [
        "ear_id,grading_class", "ear001,Class I"
    ]
    stale = annotator.put(
        "/annotation/ears/ear001/annotation",
        json={"kernel_uniformity": "irregular"},
        headers=_headers(sam_auth, loaded.headers["etag"]),
    )
    assert stale.status_code == 409

    export = owner.get("/annotation/export")
    assert export.status_code == 200
    with zipfile.ZipFile(io.BytesIO(export.content)) as archive:
        names = set(archive.namelist())
        assert "data/raw/detector/labels/ear001_v1.txt" in names
        assert "data/raw/appearance_state.csv" in names
        assert "data/raw/grading_class.csv" in names
        assert archive.read("data/raw/appearance_state.csv").decode().startswith(
            "ear_id,appearance_state,kernel_uniformity\n"
        )
        assert archive.read("data/raw/detector/labels/ear001_v1.txt") == (
            raw / "detector/labels/ear001_v1.txt"
        ).read_bytes()


def test_metadata_csv_failure_after_first_replace_rolls_back_both_files(app_clients, monkeypatch):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    raw = data_dir / "raw"
    appearance = raw / "appearance_state.csv"
    grading = raw / "grading_class.csv"
    appearance_old = b"ear_id,appearance_state\near001,plump_appearance\n"
    grading_old = b"ear_id,grading_class\near001,Class II\n"
    appearance.write_bytes(appearance_old)
    grading.write_bytes(grading_old)
    current = annotator.get("/annotation/ears/ear001/annotation")
    original_atomic_write = dataset_api._atomic_write_bytes
    failed = False

    def fail_before_grading_replace(path, content):
        nonlocal failed
        if path == grading and not failed:
            failed = True
            raise OSError("simulated second-file failure")
        return original_atomic_write(path, content)

    monkeypatch.setattr(dataset_api, "_atomic_write_bytes", fail_before_grading_replace)
    safe_client = TestClient(annotator.app, base_url="https://testserver", raise_server_exceptions=False)
    response = safe_client.put(
        "/annotation/ears/ear001/annotation",
        json={"appearance_state": "dry_appearance", "grading_class": "Class I"},
        headers=_headers(sam_auth, current.headers["etag"]),
    )
    assert response.status_code == 500
    assert appearance.read_bytes() == appearance_old
    assert grading.read_bytes() == grading_old
    assert not (raw / dataset_api._ANNOTATION_CSV_JOURNAL).exists()
    with db.connect() as conn:
        assert conn.execute(
            "SELECT count(*) FROM label_revisions WHERE ear_id='ear001' AND view=0"
        ).fetchone()[0] == 0


def test_metadata_read_recovers_interrupted_first_csv_replace(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    raw = data_dir / "raw"
    appearance = raw / "appearance_state.csv"
    grading = raw / "grading_class.csv"
    appearance_old = b"ear_id,appearance_state\near001,plump_appearance\n"
    grading_old = b"ear_id,grading_class\near001,Class II\n"
    appearance_new = b"ear_id,appearance_state,kernel_uniformity\near001,dry_appearance,uniform\n"
    grading_new = b"ear_id,grading_class\near001,Class I\n"
    appearance.write_bytes(appearance_old)
    grading.write_bytes(grading_old)
    journal = {
        "transaction_id": "simulated-crash",
        "ear_id": "ear001",
        "old_revision": 0,
        "files": {
            "appearance_state.csv": {
                "old": {"exists": True, "content": base64.b64encode(appearance_old).decode("ascii")},
                "new": {"exists": True, "content": base64.b64encode(appearance_new).decode("ascii")},
            },
            "grading_class.csv": {
                "old": {"exists": True, "content": base64.b64encode(grading_old).decode("ascii")},
                "new": {"exists": True, "content": base64.b64encode(grading_new).decode("ascii")},
            },
        },
    }
    dataset_api._write_metadata_journal(dataset_api._metadata_journal_path(), journal)
    dataset_api._atomic_write_bytes(appearance, appearance_new)

    response = annotator.get("/annotation/ears/ear001/annotation")

    assert response.status_code == 200
    assert response.json()["appearance_state"] == "plump_appearance"
    assert response.json()["grading_class"] == "Class II"
    assert appearance.read_bytes() == appearance_old
    assert grading.read_bytes() == grading_old
    assert not (raw / dataset_api._ANNOTATION_CSV_JOURNAL).exists()


def test_metadata_read_finishes_committed_csv_journal(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    raw = data_dir / "raw"
    appearance = raw / "appearance_state.csv"
    grading = raw / "grading_class.csv"
    appearance_old = b"ear_id,appearance_state\near001,plump_appearance\n"
    grading_old = b"ear_id,grading_class\near001,Class II\n"
    appearance_new = b"ear_id,appearance_state,kernel_uniformity\near001,dry_appearance,uniform\n"
    grading_new = b"ear_id,grading_class\near001,Class I\n"
    appearance.write_bytes(appearance_new)
    grading.write_bytes(grading_old)
    journal = {
        "transaction_id": "committed-crash",
        "ear_id": "ear001",
        "old_revision": 0,
        "files": {
            "appearance_state.csv": {
                "old": {"exists": True, "content": base64.b64encode(appearance_old).decode("ascii")},
                "new": {"exists": True, "content": base64.b64encode(appearance_new).decode("ascii")},
            },
            "grading_class.csv": {
                "old": {"exists": True, "content": base64.b64encode(grading_old).decode("ascii")},
                "new": {"exists": True, "content": base64.b64encode(grading_new).decode("ascii")},
            },
        },
    }
    dataset_api._write_metadata_journal(dataset_api._metadata_journal_path(), journal)
    with db.transaction() as conn:
        conn.execute(
            "INSERT INTO label_revisions(ear_id,view,revision,updated_at) VALUES('ear001',0,1,1)"
        )

    response = annotator.get("/annotation/ears/ear001/annotation")

    assert response.status_code == 200
    assert response.json()["appearance_state"] == "dry_appearance"
    assert response.json()["grading_class"] == "Class I"
    assert appearance.read_bytes() == appearance_new
    assert grading.read_bytes() == grading_new
    assert not (raw / dataset_api._ANNOTATION_CSV_JOURNAL).exists()


def test_csv_journal_finalizer_cannot_remove_newer_writer_journal(app_clients, monkeypatch):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    journal_path = dataset_api._metadata_journal_path()
    old_entry = {"transaction_id": "older", "ear_id": "ear001", "old_revision": 0, "files": {}}
    new_entry = {"transaction_id": "newer", "ear_id": "ear001", "old_revision": 0, "files": {}}
    dataset_api._write_metadata_journal(journal_path, old_entry)

    inspected = threading.Event()
    release = threading.Event()
    writer_attempting = threading.Event()
    writer_done = threading.Event()
    original_read = dataset_api._read_metadata_journal

    def pause_after_finalizer_read(path):
        entry = original_read(path)
        if entry.get("transaction_id") == "older":
            inspected.set()
            assert release.wait(timeout=5)
        return entry

    monkeypatch.setattr(dataset_api, "_read_metadata_journal", pause_after_finalizer_read)

    def publish_newer_journal():
        writer_attempting.set()
        with db.transaction():
            dataset_api._write_metadata_journal(journal_path, new_entry)
        writer_done.set()

    with ThreadPoolExecutor(max_workers=2) as pool:
        finalizer = pool.submit(dataset_api._finalize_annotation_csv_transaction, "older")
        assert inspected.wait(timeout=5)
        writer = pool.submit(publish_newer_journal)
        assert writer_attempting.wait(timeout=5)
        # The finalizer still holds the shared SQLite write lock while paused.
        assert not writer_done.wait(timeout=0.1)
        release.set()
        finalizer.result(timeout=5)
        writer.result(timeout=5)

    dataset_api._finalize_annotation_csv_transaction("older")
    assert dataset_api._read_metadata_journal(journal_path)["transaction_id"] == "newer"


def test_stale_delete_finalizer_preserves_revision_from_newer_reimport(app_clients, monkeypatch):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    journal_path = dataset_api._metadata_journal_path()
    old_entry = {"transaction_id": "delete-old", "ear_id": "ear001", "old_revision": 4, "files": {}}
    new_entry = {"transaction_id": "reimport-new", "ear_id": "ear001", "old_revision": 5, "files": {}}
    dataset_api._write_metadata_journal(journal_path, old_entry)
    with db.transaction() as conn:
        conn.execute(
            "INSERT INTO label_revisions(ear_id,view,revision,updated_at) VALUES('ear001',0,5,1)"
        )

    inspected = threading.Event()
    release = threading.Event()
    writer_attempting = threading.Event()
    writer_done = threading.Event()
    original_read = dataset_api._read_metadata_journal

    def pause_after_delete_journal_read(path):
        entry = original_read(path)
        if entry.get("transaction_id") == "delete-old":
            inspected.set()
            assert release.wait(timeout=5)
        return entry

    monkeypatch.setattr(dataset_api, "_read_metadata_journal", pause_after_delete_journal_read)

    def publish_reimport():
        writer_attempting.set()
        with db.transaction() as conn:
            dataset_api._write_metadata_journal(journal_path, new_entry)
            conn.execute(
                "INSERT INTO label_revisions(ear_id,view,revision,updated_at) VALUES('ear001',0,6,2) "
                "ON CONFLICT(ear_id,view) DO UPDATE SET revision=excluded.revision,updated_at=excluded.updated_at"
            )
        writer_done.set()

    with ThreadPoolExecutor(max_workers=2) as pool:
        finalizer = pool.submit(
            dataset_api._finalize_annotation_csv_transaction,
            "delete-old",
            ("ear001", 5),
        )
        assert inspected.wait(timeout=5)
        writer = pool.submit(publish_reimport)
        assert writer_attempting.wait(timeout=5)
        assert not writer_done.wait(timeout=0.1)
        release.set()
        finalizer.result(timeout=5)
        writer.result(timeout=5)

    dataset_api._finalize_annotation_csv_transaction("delete-old", ("ear001", 5))
    with db.connect() as conn:
        revision = conn.execute(
            "SELECT revision FROM label_revisions WHERE ear_id='ear001' AND view=0"
        ).fetchone()[0]
    assert revision == 6
    assert dataset_api._read_metadata_journal(journal_path)["transaction_id"] == "reimport-new"


def test_owner_delete_removes_assignment_revisions_and_per_ear_metadata(app_clients):
    owner, annotator, owner_auth, sam_auth, data_dir = app_clients
    _assign(owner, owner_auth)
    raw = data_dir / "raw"
    (raw / "appearance_state.csv").write_text(
        "ear_id,appearance_state,kernel_uniformity\near001,dry_appearance,uniform\n", encoding="utf-8"
    )
    (raw / "grading_class.csv").write_text("ear_id,grading_class\near001,Class II\n", encoding="utf-8")
    label = annotator.get("/dataset/ears/ear001/views/1/label")
    saved = annotator.put(
        "/dataset/ears/ear001/labels/1",
        files={"label": ("ear001_v1.txt", _valid_label(), "text/plain")},
        headers=_headers(sam_auth, label.headers["etag"]),
    )
    assert saved.status_code == 200

    deleted = owner.delete("/dataset/ears/ear001", headers=_headers(owner_auth))
    assert deleted.status_code == 200
    with db.connect() as conn:
        assert conn.execute("SELECT count(*) FROM ear_assignments WHERE ear_id='ear001'").fetchone()[0] == 0
        assert conn.execute("SELECT count(*) FROM label_revisions WHERE ear_id='ear001'").fetchone()[0] == 0
    assert (raw / "appearance_state.csv").read_text(encoding="utf-8").splitlines() == [
        "ear_id,appearance_state,kernel_uniformity"
    ]
    assert (raw / "grading_class.csv").read_text(encoding="utf-8").splitlines() == [
        "ear_id,grading_class"
    ]
