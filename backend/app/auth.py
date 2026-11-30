"""Password, session, CSRF, and request authentication helpers."""
import hashlib
import hmac
import secrets
import stat
import threading
import time
from collections import deque
from dataclasses import dataclass

from starlette.middleware.base import BaseHTTPMiddleware
from starlette.responses import JSONResponse

from . import collaboration_db as db, config

SESSION_COOKIE = "maisagip_session"
SESSION_TTL = 60 * 60 * 12
@dataclass
class _LoginAttempt:
    started_at: float
    state: str = "pending"


_failures = {}
_failure_lock = threading.Lock()
_LOCKOUT_THRESHOLD = 5
_LOCKOUT_SECONDS = 300
_MAX_TRACKED_LOGIN_NAMES = 4096


def hash_password(password, salt=None):
    salt = salt or secrets.token_bytes(16)
    return hashlib.scrypt(password.encode("utf-8"), salt=salt, n=2**14, r=8, p=1), salt


def verify_password(password, expected, salt):
    try:
        actual, _ = hash_password(password, salt)
        return hmac.compare_digest(actual, expected)
    except (ValueError, TypeError):
        return False


def signing_key():
    path = config.ANNOTATION_SECRET_FILE
    try:
        info = path.stat()
        if not stat.S_ISREG(info.st_mode) or stat.S_IMODE(info.st_mode) & 0o077:
            raise RuntimeError("Annotation signing key must be a regular file with mode 0600.")
        key = path.read_bytes()
        if len(key) < 32:
            raise RuntimeError("Annotation signing key must contain at least 32 bytes.")
        return key
    except FileNotFoundError as exc:
        raise RuntimeError("Annotation signing key is missing.") from exc


def _token_hash(token):
    return hmac.new(signing_key(), token.encode("ascii"), hashlib.sha256).digest()


def create_session(user_id, *, now=None, path=None, expected_user=None):
    now = time.time() if now is None else now
    token = secrets.token_urlsafe(32)
    csrf = secrets.token_urlsafe(32)
    with db.transaction(path) as conn:
        if expected_user is not None:
            current = conn.execute(
                "SELECT password_hash,password_salt,disabled FROM users WHERE id=?",
                (user_id,),
            ).fetchone()
            if (
                current is None
                or current["disabled"]
                or not hmac.compare_digest(current["password_hash"], expected_user["password_hash"])
                or not hmac.compare_digest(current["password_salt"], expected_user["password_salt"])
            ):
                return None
        conn.execute("DELETE FROM sessions WHERE user_id=?", (user_id,))
        conn.execute("INSERT INTO sessions VALUES(?,?,?,?,?)", (_token_hash(token), user_id, csrf, now, now + SESSION_TTL))
    return token, csrf


def revoke_session(token, *, path=None):
    if token:
        with db.transaction(path) as conn:
            conn.execute("DELETE FROM sessions WHERE token_hash=?", (_token_hash(token),))


def session_for_token(token, *, now=None, path=None):
    if not token:
        return None
    now = time.time() if now is None else now
    with db.transaction(path) as conn:
        row = conn.execute("""SELECT s.*,u.username,u.role,u.disabled FROM sessions s
            JOIN users u ON u.id=s.user_id WHERE s.token_hash=?""", (_token_hash(token),)).fetchone()
        if not row or row["expires_at"] <= now or row["disabled"]:
            conn.execute("DELETE FROM sessions WHERE token_hash=?", (_token_hash(token),))
            return None
        return row


def _prune_login_failures(now):
    cutoff = now - _LOCKOUT_SECONDS
    for username, attempts in list(_failures.items()):
        active = deque(
            attempt for attempt in attempts
            if attempt.state == "pending" or attempt.started_at > cutoff
        )
        if active:
            _failures[username] = active
        else:
            del _failures[username]


def clear_login_failures():
    """Clear process-local throttle state, primarily for isolated tests."""
    with _failure_lock:
        _failures.clear()


def _reserve_login_attempt(username, now):
    with _failure_lock:
        _prune_login_failures(now)
        attempts = _failures.get(username)
        if attempts is None:
            if len(_failures) >= _MAX_TRACKED_LOGIN_NAMES:
                return None
            attempts = deque()
            _failures[username] = attempts
        if len(attempts) >= _LOCKOUT_THRESHOLD:
            return None
        attempt = _LoginAttempt(now)
        attempts.append(attempt)
        return attempt


def _finish_login_attempt(username, attempt, succeeded):
    with _failure_lock:
        attempts = _failures.get(username)
        if attempts is None:
            return
        if succeeded:
            # Keep other requests that are still checking credentials; they
            # must count if they fail after this successful login.
            pending = deque(
                current for current in attempts
                if current is not attempt and current.state == "pending"
            )
            if pending:
                _failures[username] = pending
            else:
                del _failures[username]
        else:
            attempt.state = "failed"


def authenticate(username, password, *, now=None, path=None):
    now = time.time() if now is None else now
    try:
        normalized = db.normalize_username(username or "")
    except ValueError:
        return None
    attempt = _reserve_login_attempt(normalized, now)
    if attempt is None:
        return None
    try:
        user = db.get_user(normalized, path=path) if normalized else None
        ok = user is not None and not user["disabled"] and verify_password(password or "", user["password_hash"], user["password_salt"])
    except Exception:
        _finish_login_attempt(normalized, attempt, succeeded=False)
        raise
    _finish_login_attempt(normalized, attempt, succeeded=ok)
    if not ok:
        return None
    return user


def same_origin(request):
    origin = request.headers.get("origin")
    if origin:
        host = request.headers.get("host", "")
        return origin.lower() == f"{request.url.scheme}://{host}".lower()
    referer = request.headers.get("referer")
    return bool(referer and referer.split("/", 3)[:3] == [request.url.scheme + ":", "", request.headers.get("host", "")])


class AuthMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request, call_next):
        token = request.cookies.get(SESSION_COOKIE)
        session = session_for_token(token)
        request.state.session = session
        request.state.actor = ({"id": session["user_id"], "username": session["username"], "role": session["role"]} if session else None)
        if request.url.path.startswith("/dataset") and not session:
            return JSONResponse({"detail": "Authentication required."}, status_code=401)
        if request.method in {"POST", "PUT", "PATCH", "DELETE"} and session:
            if not same_origin(request) or not hmac.compare_digest(request.headers.get("x-csrf-token", ""), session["csrf_token"]):
                return JSONResponse({"detail": "CSRF validation failed."}, status_code=403)
        return await call_next(request)
