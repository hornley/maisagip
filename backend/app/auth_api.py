"""Authentication endpoints for the annotation-only application."""
import hmac
from fastapi import APIRouter, HTTPException, Request, Response
from pydantic import BaseModel

from . import auth, collaboration_db as db

router = APIRouter(prefix="/auth", tags=["auth"])


class Credentials(BaseModel):
    username: str
    password: str


def _set_cookie(response, token):
    response.set_cookie(auth.SESSION_COOKIE, token, max_age=auth.SESSION_TTL, path="/", secure=True, httponly=True, samesite="lax")


@router.post("/login")
def login(credentials: Credentials, request: Request, response: Response):
    if not auth.same_origin(request):
        raise HTTPException(403, "Same-origin request required.")
    user = auth.authenticate(credentials.username, credentials.password)
    if not user:
        raise HTTPException(401, "Invalid username or password.")
    session = auth.create_session(user["id"], expected_user=user)
    if session is None:
        raise HTTPException(401, "Invalid username or password.")
    token, csrf = session
    _set_cookie(response, token)
    return {"id": user["id"], "username": user["username"], "role": user["role"], "csrf_token": csrf}


@router.post("/logout")
def logout(request: Request, response: Response):
    if not auth.same_origin(request):
        raise HTTPException(403, "Same-origin request required.")
    session = request.state.session
    if not session or not hmac.compare_digest(request.headers.get("x-csrf-token", ""), session["csrf_token"]):
        raise HTTPException(403, "CSRF validation failed.")
    auth.revoke_session(request.cookies.get(auth.SESSION_COOKIE))
    response.delete_cookie(auth.SESSION_COOKIE, path="/", secure=True, httponly=True, samesite="lax")
    return {"ok": True}


@router.get("/me")
def me(request: Request):
    actor = request.state.actor
    if not actor:
        raise HTTPException(401, "Authentication required.")
    return actor


@router.get("/csrf")
def csrf(request: Request):
    session = request.state.session
    if not session:
        raise HTTPException(401, "Authentication required.")
    return {"csrf_token": session["csrf_token"]}


@router.get("/annotators")
def annotators(request: Request):
    if not request.state.actor or request.state.actor["role"] != "owner":
        raise HTTPException(403, "Owner access required.")
    with db.connect() as conn:
        rows = conn.execute("SELECT id,username,disabled,created_at FROM users WHERE role='annotator' ORDER BY username").fetchall()
    return [dict(row) for row in rows]
