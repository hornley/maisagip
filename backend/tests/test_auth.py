import threading
from concurrent.futures import ThreadPoolExecutor, wait

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from backend.app import auth, auth_api, collaboration_db as db, config
from backend.app.manage_accounts import bootstrap_owner, create_annotator, disable_account, reset_password


@pytest.fixture
def client(tmp_path, monkeypatch):
    database = tmp_path / "annotation.sqlite3"
    secret = tmp_path / "session.key"
    secret.write_bytes(b"s" * 48)
    secret.chmod(0o600)
    monkeypatch.setattr(config, "ANNOTATION_DB_PATH", database)
    monkeypatch.setattr(config, "ANNOTATION_SECRET_FILE", secret)
    auth.clear_login_failures()
    db.init_db()
    app = FastAPI()
    app.add_middleware(auth.AuthMiddleware)
    app.include_router(auth_api.router)
    bootstrap_owner("owner", password="owner-password-long")
    return TestClient(app, base_url="https://testserver")


def test_password_hash_is_salted_and_verifies():
    one, salt_one = auth.hash_password("correct horse battery")
    two, salt_two = auth.hash_password("correct horse battery")
    assert one != two
    assert salt_one != salt_two
    assert auth.verify_password("correct horse battery", one, salt_one)
    assert not auth.verify_password("wrong", one, salt_one)


def test_key_fails_closed_when_missing_or_permissive(tmp_path, monkeypatch):
    path = tmp_path / "key"
    monkeypatch.setattr(config, "ANNOTATION_SECRET_FILE", path)
    with pytest.raises(RuntimeError, match="missing"):
        auth.signing_key()
    path.write_bytes(b"x" * 32)
    path.chmod(0o644)
    with pytest.raises(RuntimeError, match="0600"):
        auth.signing_key()


def test_login_neutral_errors_and_cookie_security(client):
    bad = client.post("/auth/login", json={"username": "missing", "password": "bad"}, headers={"origin": "https://testserver"})
    assert bad.status_code == 401
    assert bad.json()["detail"] == "Invalid username or password."
    good = client.post("/auth/login", json={"username": "OWNER", "password": "owner-password-long"}, headers={"origin": "https://testserver"})
    assert good.status_code == 200
    cookie = good.headers["set-cookie"].lower()
    assert "secure" in cookie and "httponly" in cookie and "samesite=lax" in cookie and "path=/" in cookie
    assert client.get("/auth/me").json()["role"] == "owner"


def test_oversized_login_username_is_neutral_and_not_throttled(client):
    username = "u" * (db.MAX_USERNAME_LENGTH + 1)
    response = client.post(
        "/auth/login",
        json={"username": username, "password": "wrong"},
        headers={"origin": "https://testserver"},
    )
    assert response.status_code == 401
    assert response.json()["detail"] == "Invalid username or password."
    assert username not in auth._failures


def test_oversized_account_names_are_rejected_before_creation(client):
    username = "u" * (db.MAX_USERNAME_LENGTH + 1)
    with pytest.raises(SystemExit, match="Username must be"):
        create_annotator(username, password="annotator-password-long")
    with db.connect() as conn:
        assert conn.execute("SELECT count(*) FROM users WHERE username=?", (username,)).fetchone()[0] == 0


def test_login_rejects_cross_origin(client):
    response = client.post("/auth/login", json={"username": "owner", "password": "owner-password-long"}, headers={"origin": "https://evil.example"})
    assert response.status_code == 403


def test_expired_and_revoked_sessions_fail(client):
    owner = db.get_user("owner")
    token, _ = auth.create_session(owner["id"], now=10)
    assert auth.session_for_token(token, now=10) is not None
    assert auth.session_for_token(token, now=10 + auth.SESSION_TTL) is None
    token, _ = auth.create_session(owner["id"])
    auth.revoke_session(token)
    assert auth.session_for_token(token) is None


def test_disabled_and_reset_account_revoke_all_sessions(client):
    create_annotator("sam", password="annotator-password-long")
    user = db.get_user("sam")
    token, _ = auth.create_session(user["id"])
    reset_password("sam", password="new-password-long")
    assert auth.session_for_token(token) is None
    token, _ = auth.create_session(user["id"])
    disable_account("sam")
    assert auth.session_for_token(token) is None
    assert auth.authenticate("sam", "new-password-long") is None


def test_password_reset_between_authentication_and_session_creation_fails(client, monkeypatch):
    authenticate = auth.authenticate

    def authenticate_then_reset(*args, **kwargs):
        user = authenticate(*args, **kwargs)
        reset_password("owner", password="new-owner-password-long")
        return user

    monkeypatch.setattr(auth, "authenticate", authenticate_then_reset)
    response = client.post(
        "/auth/login",
        json={"username": "owner", "password": "owner-password-long"},
        headers={"origin": "https://testserver"},
    )

    assert response.status_code == 401
    assert response.json()["detail"] == "Invalid username or password."
    assert "set-cookie" not in response.headers
    with db.connect() as conn:
        assert conn.execute("SELECT count(*) FROM sessions").fetchone()[0] == 0
    assert auth.authenticate("owner", "new-owner-password-long") is not None


def test_lockout_after_repeated_failures(client):
    for _ in range(5):
        assert auth.authenticate("owner", "wrong", now=100) is None
    assert auth.authenticate("owner", "owner-password-long", now=101) is None
    assert auth.authenticate("owner", "owner-password-long", now=401) is not None


def test_concurrent_login_attempts_are_reserved_before_password_checks(client, monkeypatch):
    entered = threading.Event()
    release = threading.Event()
    count_lock = threading.Lock()
    verified = 0
    start = threading.Barrier(12)

    def held_password_check(*args):
        nonlocal verified
        with count_lock:
            verified += 1
        entered.set()
        assert release.wait(timeout=10)
        return False

    monkeypatch.setattr(auth, "verify_password", held_password_check)

    def attempt_login():
        start.wait(timeout=5)
        return auth.authenticate("owner", "wrong", now=200)

    with ThreadPoolExecutor(max_workers=12) as pool:
        futures = [pool.submit(attempt_login) for _ in range(12)]
        assert entered.wait(timeout=5)
        try:
            # The five reserved requests are held in password verification;
            # the other seven should return as throttled.
            done, _ = wait(futures, timeout=3)
            assert len(done) >= 7
            assert verified == auth._LOCKOUT_THRESHOLD
        finally:
            release.set()
        assert all(future.result(timeout=5) is None for future in futures)


def test_login_throttle_prunes_expired_names_globally_and_caps_buckets(client, monkeypatch):
    monkeypatch.setattr(auth, "_MAX_TRACKED_LOGIN_NAMES", 3)

    for username in ("unknown-a", "unknown-b", "unknown-c"):
        assert auth.authenticate(username, "bad", now=100) is None
    assert len(auth._failures) == 3

    # Active names are kept; new names fail closed instead of evicting a
    # potentially rate-limited account's history.
    assert auth.authenticate("unknown-d", "bad", now=101) is None
    assert set(auth._failures) == {"unknown-a", "unknown-b", "unknown-c"}

    # A different username request removes all expired buckets globally.
    assert auth.authenticate("unknown-d", "bad", now=400) is None
    assert set(auth._failures) == {"unknown-d"}


def test_csrf_rejected_for_mutations_and_logout_revokes_session(client):
    login = client.post("/auth/login", json={"username": "owner", "password": "owner-password-long"}, headers={"origin": "https://testserver"})
    assert login.status_code == 200
    assert client.post("/auth/logout", headers={"origin": "https://testserver"}).status_code == 403
    csrf = login.json()["csrf_token"]
    assert client.post("/auth/logout", headers={"origin": "https://testserver", "x-csrf-token": csrf}).status_code == 200
    assert client.get("/auth/me").status_code == 401


def test_bootstrap_refuses_second_owner(client):
    with pytest.raises(SystemExit, match="already exists"):
        bootstrap_owner("another-owner", password="another-password-long")
    with db.connect() as conn:
        assert conn.execute("SELECT count(*) FROM users WHERE role='owner'").fetchone()[0] == 1
