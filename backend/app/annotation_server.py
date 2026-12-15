"""Small, annotation-only ASGI application for the group dataset workspace."""
import re

from fastapi import APIRouter, FastAPI, Request
from fastapi.responses import FileResponse, HTMLResponse, JSONResponse, RedirectResponse
from starlette.middleware.base import BaseHTTPMiddleware

from . import config
from .annotation_api import router as annotation_router
from .auth import AuthMiddleware
from .auth_api import router as auth_router
from .dataset_api import router as dataset_router

_ASSETS = {"styles.css", "dataset.js", "login.js"}
_HOST_LABEL = re.compile(r"^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")

# Keep the annotation app's dataset surface explicit. A source checkout can
# carry extra routes, so including its entire router would silently publish
# endpoints that have not been reviewed for collaboration access.
_DATASET_ROUTE_METHODS = {
    ("/dataset/stats", "GET"),
    ("/dataset/ears", "GET"),
    ("/dataset/validate", "GET"),
    ("/dataset/ears", "POST"),
    ("/dataset/bulk-ears", "POST"),
    ("/dataset/bulk-images", "POST"),
    ("/dataset/ears/{ear_id}/labels", "POST"),
    ("/dataset/ears/{ear_id}/labels/bulk", "PUT"),
    ("/dataset/ears/{ear_id}/labels/{view}", "PUT"),
    ("/dataset/ears/{ear_id}/labels/bulk", "POST"),
    ("/dataset/ears/{ear_id}/views/{view}/image", "GET"),
    ("/dataset/ears/{ear_id}/views/{view}/label", "GET"),
    ("/dataset/ears/{ear_id}", "DELETE"),
    ("/dataset/ground-truth", "GET"),
    ("/dataset/ground-truth", "PUT"),
    ("/dataset/split", "POST"),
}


def _reviewed_dataset_routes(routes):
    return [
        route
        for route in routes
        if route.methods
        and all((route.path, method) in _DATASET_ROUTE_METHODS for method in route.methods)
    ]


def _allowed_host(value: str) -> bool:
    host = value.lower().rstrip(".")
    if host.startswith("["):
        return False
    if ":" in host:
        hostname, port = host.rsplit(":", 1)
        if not port.isdigit() or not (1 <= int(port) <= 65535):
            return False
        host = hostname
    if host in {"localhost", "127.0.0.1"}:
        return True
    if not host.endswith(".ts.net"):
        return False
    labels = host.split(".")
    return len(labels) >= 3 and all(_HOST_LABEL.fullmatch(label) for label in labels)


class HostValidationMiddleware(BaseHTTPMiddleware):
    async def dispatch(self, request: Request, call_next):
        if not _allowed_host(request.headers.get("host", "")):
            return JSONResponse({"detail": "Invalid Host header."}, status_code=400)
        return await call_next(request)


app = FastAPI(title="Maisagip Annotation Workspace", docs_url=None, redoc_url=None, openapi_url=None)
app.add_middleware(AuthMiddleware)
app.add_middleware(HostValidationMiddleware)
app.include_router(auth_router)
app.include_router(annotation_router)
reviewed_dataset_router = APIRouter()
reviewed_dataset_router.routes.extend(_reviewed_dataset_routes(dataset_router.routes))
app.include_router(reviewed_dataset_router)


def _page(name: str) -> HTMLResponse:
    html = (config.FRONTEND_DIR / name).read_text(encoding="utf-8")
    # /dataset.js would be captured by the authentication middleware's
    # /dataset prefix guard, so keep UI assets under a distinct path.
    html = html.replace('href="dataset.html"', 'href="/"')
    html = html.replace('href="styles.css', 'href="/assets/styles.css')
    html = html.replace('src="dataset.js', 'src="/assets/dataset.js')
    html = html.replace('src="login.js', 'src="/assets/login.js')
    return HTMLResponse(html, headers={"Cache-Control": "no-store"})


@app.get("/", include_in_schema=False)
def home(request: Request):
    if not request.state.session:
        return RedirectResponse("/login", status_code=303)
    return _page("dataset.html")


@app.get("/login", include_in_schema=False)
def login_page():
    return _page("login.html")


@app.get("/assets/styles.css", include_in_schema=False)
def styles():
    return FileResponse(config.FRONTEND_DIR / "styles.css", media_type="text/css")


@app.get("/assets/dataset.js", include_in_schema=False)
def dataset_script():
    return FileResponse(config.FRONTEND_DIR / "dataset.js", media_type="application/javascript")


@app.get("/assets/login.js", include_in_schema=False)
def login_script():
    return FileResponse(config.FRONTEND_DIR / "login.js", media_type="application/javascript")


@app.get("/ui-config")
def ui_config():
    return {"demo_mode": False}


@app.get("/health")
def health():
    return {"status": "ok"}
