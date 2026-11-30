from fastapi import APIRouter
from fastapi.testclient import TestClient

from backend.app import annotation_server


def test_restricted_routes_and_static_allowlist(monkeypatch, tmp_path):
    monkeypatch.setattr(annotation_server.config, "FRONTEND_DIR", tmp_path)
    for name in ("login.html", "styles.css", "dataset.js", "login.js", "index.html", "app.js"):
        (tmp_path / name).write_text(name)
    (tmp_path / "dataset.html").write_text('<a class="active" href="dataset.html">Dataset</a><script src="dataset.js"></script>')
    client = TestClient(annotation_server.app, base_url="https://pcbox.ostrich-clownfish.ts.net:10000")

    paths = {route.path for route in annotation_server.app.routes}
    assert "/inspect" not in paths
    assert not any(path.startswith("/report") or path.startswith("/history") for path in paths)
    assert client.get("/", follow_redirects=False).status_code == 303
    assert client.get("/").url.path == "/login"
    assert client.get("/login").text == "login.html"
    for asset in ("styles.css", "dataset.js", "login.js"):
        assert client.get(f"/assets/{asset}").text == asset
    for path in ("/index.html", "/app.js", "/frontend/dataset.html", "/../README.md"):
        assert client.get(path).status_code == 404


def test_authenticated_home_and_minimal_public_metadata(monkeypatch, tmp_path):
    monkeypatch.setattr(annotation_server.config, "FRONTEND_DIR", tmp_path)
    (tmp_path / "dataset.html").write_text('<a class="active" href="dataset.html">Dataset</a><script src="dataset.js"></script>')
    client = TestClient(annotation_server.app, base_url="http://localhost")
    monkeypatch.setattr("backend.app.auth.session_for_token", lambda token: {"user_id": 9, "username": "ada", "role": "owner"} if token == "valid" else None)
    client.cookies.set("maisagip_session", "valid")
    response = client.get("/")
    assert response.status_code == 200
    assert 'href="/"' in response.text
    assert client.get("/").status_code == 200
    assert "/assets/dataset.js" in response.text
    assert client.get("/health").json() == {"status": "ok"}
    assert client.get("/ui-config").json() == {"demo_mode": False}


def test_host_validation_rejects_untrusted_hosts():
    client = TestClient(annotation_server.app, base_url="http://localhost")
    assert client.get("/health", headers={"host": "evil.example"}).status_code == 400
    assert client.get("/health", headers={"host": "bad host"}).status_code == 400
    assert client.get("/health", headers={"host": "pcbox.ostrich-clownfish.ts.net:10000"}).status_code == 200


def test_dataset_api_requires_authentication_before_route_execution(monkeypatch):
    client = TestClient(annotation_server.app, base_url="http://127.0.0.1:18080")
    response = client.get("/dataset/stats")
    assert response.status_code == 401
    assert response.json() == {"detail": "Authentication required."}


def test_dataset_router_includes_only_reviewed_routes():
    source_specific = APIRouter(prefix="/dataset")

    @source_specific.put("/ears/{ear_id}/appearance-state")
    def appearance_state(ear_id: str):
        return {"ear_id": ear_id}

    routes = annotation_server._reviewed_dataset_routes(
        [*annotation_server.dataset_router.routes, *source_specific.routes]
    )
    selected = {(route.path, method) for route in routes for method in route.methods}

    assert ("/dataset/ears/{ear_id}/appearance-state", "PUT") not in selected
    assert ("/dataset/ears/{ear_id}/labels/{view}", "PUT") in selected
    assert ("/dataset/ears/{ear_id}/views/{view}/image", "GET") in selected
    assert ("/dataset/ground-truth", "GET") in selected
