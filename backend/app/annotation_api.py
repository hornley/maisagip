"""Assignment, per-ear annotation, and dataset export APIs."""
import csv
import hashlib
import io
import os
import tempfile
import time
import zipfile
from pathlib import Path

from fastapi import APIRouter, HTTPException, Request, Response
from pydantic import BaseModel

from . import collaboration_db as db, config, dataset_api as dataset
from training.validate_dataset import check_label_lines, ear_id as parse_ear_id, view_number as parse_view_number

router = APIRouter(prefix="/annotation", tags=["annotation"])

APPEARANCE_STATES = {"", "plump_appearance", "semi_dry_appearance", "dry_appearance"}
KERNEL_UNIFORMITIES = {"", "uniform", "semi_uniform", "irregular"}
GRADING_CLASSES = {"", "Extra Class", "Class I", "Class II", "Reject"}


class AssignmentUpdate(BaseModel):
    user_id: int | None


class EarAnnotationUpdate(BaseModel):
    grading_class: str | None = None
    appearance_state: str | None = None
    kernel_uniformity: str | None = None


def _actor(request: Request):
    actor = getattr(request.state, "actor", None)
    if actor is None:
        raise HTTPException(status_code=401, detail="Authentication required.")
    return actor


def _owner(request: Request):
    actor = _actor(request)
    if actor["role"] != "owner":
        raise HTTPException(status_code=403, detail="Owner access required.")
    return actor


def _assert_assigned(conn, actor, ear_id):
    if actor["role"] == "owner":
        return
    row = conn.execute(
        "SELECT 1 FROM ear_assignments WHERE ear_id=? AND user_id=? AND status!='unassigned'",
        (ear_id, actor["id"]),
    ).fetchone()
    if row is None:
        raise HTTPException(status_code=404, detail="Ear not found.")


def _require_ear_access(actor, ear_id):
    db.init_db()
    with db.transaction() as conn:
        dataset._recover_annotation_csv_transaction(conn)
        _assert_assigned(conn, actor, ear_id)


def _present_views(ear_id):
    root = dataset._detector_images()
    if root.is_symlink():
        raise HTTPException(status_code=400, detail="Detector images path must not be a symlink.")
    if not root.exists():
        return []
    return sorted(
        {
            parse_view_number(path)
            for path in dataset._iter_regular_files(root, dataset.IMAGE_EXTS)
            if parse_ear_id(path) == ear_id and 1 <= parse_view_number(path) <= config.VIEWS_PER_EAR
        }
    )


def _all_ear_ids():
    root = dataset._detector_images()
    if root.is_symlink():
        raise HTTPException(status_code=400, detail="Detector images path must not be a symlink.")
    if not root.exists():
        return []
    return sorted(
        {parse_ear_id(path) for path in dataset._iter_regular_files(root, dataset.IMAGE_EXTS)}
    )


def _assignment(conn, ear_id):
    row = conn.execute(
        "SELECT a.ear_id,a.user_id,a.status,a.updated_at,u.username "
        "FROM ear_assignments a LEFT JOIN users u ON u.id=a.user_id WHERE a.ear_id=?",
        (ear_id,),
    ).fetchone()
    if row:
        return dict(row)
    return {"ear_id": ear_id, "user_id": None, "username": None, "status": "unassigned", "updated_at": None}


def _revision(conn, ear_id, view):
    row = conn.execute(
        "SELECT revision FROM label_revisions WHERE ear_id=? AND view=?", (ear_id, view)
    ).fetchone()
    return int(row["revision"]) if row else 0


def _etag(revision, content):
    return f'"r{revision}-{hashlib.sha256(content).hexdigest()}"'


def _check_if_match(request, current_etag):
    supplied = request.headers.get("if-match")
    if supplied is None:
        raise HTTPException(status_code=428, detail="If-Match is required.")
    if supplied != current_etag:
        raise HTTPException(status_code=409, detail="Annotation changed since it was loaded. Reload before saving.")


def _read_bytes(path):
    if path.is_symlink():
        raise HTTPException(status_code=400, detail=f"Annotation path must not be a symlink: {path.name}.")
    if not path.exists():
        return b""
    if not path.is_file():
        raise HTTPException(status_code=400, detail=f"Annotation path must be a regular file: {path.name}.")
    return path.read_bytes()


def _csv_rows(path, columns):
    content = _read_bytes(path)
    if not content:
        return [], content
    try:
        rows = list(csv.DictReader(io.StringIO(content.decode("utf-8-sig"))))
    except (UnicodeDecodeError, csv.Error) as exc:
        raise HTTPException(status_code=400, detail=f"Invalid {path.name}: {exc}") from exc
    return [{column: row.get(column, "") or "" for column in columns} for row in rows], content


def _encode_csv(rows, columns):
    buffer = io.StringIO(newline="")
    writer = csv.DictWriter(buffer, fieldnames=columns, lineterminator="\n")
    writer.writeheader()
    writer.writerows(rows)
    return buffer.getvalue().encode("utf-8")


def _metadata_paths():
    raw = dataset._raw_dir()
    dataset._validate_real_dir(raw)
    return raw / "appearance_state.csv", raw / "grading_class.csv"

    
def _get_ear_annotation(ear_id):
    appearance_path, grading_path = _metadata_paths()
    appearance_rows, appearance_bytes = _csv_rows(
        appearance_path, ["ear_id", "appearance_state", "kernel_uniformity"]
    )
    grading_rows, grading_bytes = _csv_rows(grading_path, ["ear_id", "grading_class"])
    appearance = next((row for row in appearance_rows if row["ear_id"] == ear_id), {})
    grading = next((row for row in grading_rows if row["ear_id"] == ear_id), {})
    return {
        "ear_id": ear_id,
        "grading_class": grading.get("grading_class", ""),
        "appearance_state": appearance.get("appearance_state", ""),
        "kernel_uniformity": appearance.get("kernel_uniformity", ""),
    }, appearance_rows, grading_rows, appearance_bytes, grading_bytes


def _metadata_etag(conn, ear_id, annotation):
    revision = _revision(conn, ear_id, 0)
    content = "\0".join(
        annotation[field] for field in ("grading_class", "appearance_state", "kernel_uniformity")
    ).encode("utf-8")
    return _etag(revision, content)


def _ear_record(actor, ear_id, conn):
    assignment = _assignment(conn, ear_id)
    views = _present_views(ear_id)
    labels = []
    label_dir = dataset._detector_labels()
    dataset._validate_real_dir(label_dir)
    annotation, _, _, _, _ = _get_ear_annotation(ear_id)
    metadata_tag = _metadata_etag(conn, ear_id, annotation)
    for view in views:
        label_path = label_dir / f"{ear_id}_v{view}.txt"
        content = _read_bytes(label_path)
        revision = _revision(conn, ear_id, view)
        problems = []
        has_ear = check_label_lines(label_path.name, content.decode("utf-8", "replace").splitlines(), problems) if content else False
        labels.append({
            "view": view,
            "labeled": bool(content),
            "valid": bool(content) and has_ear and not problems,
            "etag": _etag(revision, content),
        })
    return {
        **assignment,
        "views": views,
        "labels": labels,
        "annotation": annotation,
        "annotation_etag": metadata_tag,
    }


@router.get("/workspace")
def workspace(request: Request):
    actor = _actor(request)
    db.init_db()
    with db.transaction() as conn:
        dataset._recover_annotation_csv_transaction(conn)
        if actor["role"] == "owner":
            ear_ids = _all_ear_ids()
        else:
            ear_ids = [
                row["ear_id"] for row in conn.execute(
                    "SELECT ear_id FROM ear_assignments WHERE user_id=? AND status!='unassigned' ORDER BY ear_id",
                    (actor["id"],),
                )
            ]
        result = []
        for ear_id in ear_ids:
            assignment = _assignment(conn, ear_id)
            if actor["role"] != "owner" and assignment["user_id"] != actor["id"]:
                continue
            result.append(_ear_record(actor, ear_id, conn))
    return {"ears": result}


@router.get("/assignments")
def assignments(request: Request):
    _owner(request)
    db.init_db()
    with db.connect() as conn:
        rows = conn.execute(
            "SELECT a.ear_id,a.user_id,a.status,a.updated_at,u.username "
            "FROM ear_assignments a LEFT JOIN users u ON u.id=a.user_id ORDER BY a.ear_id"
        ).fetchall()
    return [dict(row) for row in rows]


@router.put("/assignments/{ear_id}")
def set_assignment(ear_id: str, update: AssignmentUpdate, request: Request):
    _owner(request)
    db.init_db()
    ear_id = dataset._normalize_ear_id(ear_id)
    if ear_id not in _all_ear_ids():
        raise HTTPException(status_code=404, detail="Ear not found.")
    now = time.time()
    with db.transaction() as conn:
        if update.user_id is not None:
            user = conn.execute(
                "SELECT id FROM users WHERE id=? AND role='annotator' AND disabled=0", (update.user_id,)
            ).fetchone()
            if user is None:
                raise HTTPException(status_code=400, detail="Choose an active annotator account.")
            status = "assigned"
        else:
            status = "unassigned"
        conn.execute(
            "INSERT INTO ear_assignments(ear_id,user_id,status,updated_at) VALUES(?,?,?,?) "
            "ON CONFLICT(ear_id) DO UPDATE SET user_id=excluded.user_id,status=excluded.status,updated_at=excluded.updated_at",
            (ear_id, update.user_id, status, now),
        )
        return _assignment(conn, ear_id)


@router.get("/ears/{ear_id}/annotation")
def get_annotation(ear_id: str, request: Request, response: Response):
    actor = _actor(request)
    ear_id = dataset._normalize_ear_id(ear_id)
    if ear_id not in _all_ear_ids():
        raise HTTPException(status_code=404, detail="Ear not found.")
    _require_ear_access(actor, ear_id)
    db.init_db()
    with db.transaction() as conn:
        dataset._recover_annotation_csv_transaction(conn)
        _assert_assigned(conn, actor, ear_id)
        record, _, _, _, _ = _get_ear_annotation(ear_id)
        response.headers["ETag"] = _metadata_etag(conn, ear_id, record)
        return record


@router.put("/ears/{ear_id}/annotation")
def update_annotation(ear_id: str, update: EarAnnotationUpdate, request: Request, response: Response):
    actor = _actor(request)
    ear_id = dataset._normalize_ear_id(ear_id)
    if ear_id not in _all_ear_ids():
        raise HTTPException(status_code=404, detail="Ear not found.")
    values = update.model_dump(exclude_unset=True)
    if not values:
        raise HTTPException(status_code=400, detail="Provide at least one annotation field.")
    if "appearance_state" in values and values["appearance_state"] not in APPEARANCE_STATES:
        raise HTTPException(status_code=400, detail="Unknown appearance state.")
    if "kernel_uniformity" in values and values["kernel_uniformity"] not in KERNEL_UNIFORMITIES:
        raise HTTPException(status_code=400, detail="Unknown kernel uniformity.")
    if "grading_class" in values and values["grading_class"] not in GRADING_CLASSES:
        raise HTTPException(status_code=400, detail="Unknown grading class.")

    db.init_db()
    journal_id = None
    try:
        with db.transaction() as conn:
            _assert_assigned(conn, actor, ear_id)
            dataset._recover_annotation_csv_transaction(conn)
            appearance_path, grading_path = _metadata_paths()
            record, appearance_rows, grading_rows, appearance_bytes, grading_bytes = _get_ear_annotation(ear_id)
            current = _metadata_etag(conn, ear_id, record)
            _check_if_match(request, current)
            if "appearance_state" in values or "kernel_uniformity" in values:
                row = next((item for item in appearance_rows if item["ear_id"] == ear_id), None)
                if row is None:
                    row = {"ear_id": ear_id, "appearance_state": "", "kernel_uniformity": ""}
                    appearance_rows.append(row)
                row.update({key: value for key, value in values.items() if key in {"appearance_state", "kernel_uniformity"}})
            if "grading_class" in values:
                row = next((item for item in grading_rows if item["ear_id"] == ear_id), None)
                if row is None:
                    row = {"ear_id": ear_id, "grading_class": ""}
                    grading_rows.append(row)
                row["grading_class"] = values["grading_class"]

            new_appearance = _encode_csv(appearance_rows, ["ear_id", "appearance_state", "kernel_uniformity"]) if ("appearance_state" in values or "kernel_uniformity" in values) else appearance_bytes
            new_grading = _encode_csv(grading_rows, ["ear_id", "grading_class"]) if "grading_class" in values else grading_bytes
            files = {
                **({appearance_path: new_appearance} if new_appearance != appearance_bytes else {}),
                **({grading_path: new_grading} if new_grading != grading_bytes else {}),
            }
            journal_id = dataset._write_annotation_csv_files(conn, ear_id, files)
            revision = _revision(conn, ear_id, 0) + 1
            conn.execute(
                "INSERT INTO label_revisions(ear_id,view,revision,updated_at) VALUES(?,0,?,?) "
                "ON CONFLICT(ear_id,view) DO UPDATE SET revision=excluded.revision,updated_at=excluded.updated_at",
                (ear_id, revision, time.time()),
            )
            assignment = conn.execute("SELECT user_id FROM ear_assignments WHERE ear_id=?", (ear_id,)).fetchone()
            user_id = assignment["user_id"] if assignment else (actor["id"] if actor["role"] == "annotator" else None)
            conn.execute(
                "INSERT INTO ear_assignments(ear_id,user_id,status,updated_at) VALUES(?,?,?,?) "
                "ON CONFLICT(ear_id) DO UPDATE SET status='in_progress',updated_at=excluded.updated_at",
                (ear_id, user_id, "in_progress", time.time()),
            )
            record, _, _, _, _ = _get_ear_annotation(ear_id)
            response.headers["ETag"] = _metadata_etag(conn, ear_id, record)
    except Exception:
        if journal_id:
            with db.transaction() as recovery_conn:
                dataset._recover_annotation_csv_transaction(recovery_conn)
        raise
    dataset._finalize_annotation_csv_transaction(journal_id)
    return record


@router.put("/ears/{ear_id}/complete")
def complete_ear(ear_id: str, request: Request):
    actor = _actor(request)
    ear_id = dataset._normalize_ear_id(ear_id)
    db.init_db()
    if ear_id not in _all_ear_ids():
        raise HTTPException(status_code=404, detail="Ear not found.")
    now = time.time()
    with db.transaction() as conn:
        _assert_assigned(conn, actor, ear_id)
        views = _present_views(ear_id)
        incomplete = []
        label_dir = dataset._detector_labels()
        dataset._validate_real_dir(label_dir)
        for view in views:
            path = label_dir / f"{ear_id}_v{view}.txt"
            content = _read_bytes(path)
            problems = []
            valid = bool(content) and check_label_lines(path.name, content.decode("utf-8", "replace").splitlines(), problems) and not problems
            if not valid:
                incomplete.append(view)
        if incomplete:
            raise HTTPException(status_code=409, detail={"message": "Every present view needs a valid corn_ear label.", "incomplete_views": incomplete})
        if not views:
            raise HTTPException(status_code=409, detail={"message": "Ear has no views.", "incomplete_views": []})
        current = _assignment(conn, ear_id)
        conn.execute(
            "INSERT INTO ear_assignments(ear_id,user_id,status,updated_at) VALUES(?,?,?,?) "
            "ON CONFLICT(ear_id) DO UPDATE SET status='complete',updated_at=excluded.updated_at",
            (ear_id, current["user_id"], "complete", now),
        )
    return {"ear_id": ear_id, "status": "complete", "updated_at": now}


@router.get("/export")
def export_dataset(request: Request):
    _owner(request)
    db.init_db()
    buffer = io.BytesIO()
    raw = dataset._raw_dir()
    label_dir = dataset._detector_labels()
    dataset._validate_real_dir(label_dir)
    with db.transaction() as conn:
        dataset._recover_annotation_csv_transaction(conn)
        with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for label in sorted(dataset._iter_regular_files(label_dir, {".txt"})):
                archive.write(label, f"data/raw/detector/labels/{label.name}")
            for path, filename, columns in (
                (raw / "appearance_state.csv", "appearance_state.csv", ["ear_id", "appearance_state", "kernel_uniformity"]),
                (raw / "grading_class.csv", "grading_class.csv", ["ear_id", "grading_class"]),
            ):
                rows, _ = _csv_rows(path, columns)
                archive.writestr(f"data/raw/{filename}", _encode_csv(rows, columns))
    return Response(
        buffer.getvalue(),
        media_type="application/zip",
        headers={"Content-Disposition": 'attachment; filename="maisagip-annotations.zip"'},
    )
