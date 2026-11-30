"""Private SQLite storage for annotation accounts and collaboration state."""
from contextlib import contextmanager
import os
import sqlite3
from pathlib import Path

from . import config

MAX_USERNAME_LENGTH = 128


def normalize_username(username):
    if not isinstance(username, str) or len(username) > MAX_USERNAME_LENGTH:
        raise ValueError(f"Username must be between 1 and {MAX_USERNAME_LENGTH} characters.")
    normalized = username.strip().lower()
    if not normalized:
        raise ValueError(f"Username must be between 1 and {MAX_USERNAME_LENGTH} characters.")
    return normalized


def connect(path=None):
    db_path = Path(path or config.ANNOTATION_DB_PATH)
    db_path.parent.mkdir(parents=True, exist_ok=True)
    fd = os.open(db_path, os.O_CREAT | os.O_RDWR, 0o600)
    os.close(fd)
    os.chmod(db_path, 0o600)
    connection = sqlite3.connect(db_path, timeout=10, isolation_level=None)
    connection.row_factory = sqlite3.Row
    connection.execute("PRAGMA foreign_keys = ON")
    connection.execute("PRAGMA busy_timeout = 10000")
    return connection


@contextmanager
def transaction(path=None, *, immediate=True):
    db = connect(path)
    try:
        db.execute("BEGIN IMMEDIATE" if immediate else "BEGIN")
        yield db
        db.commit()
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()


def init_db(path=None):
    db = connect(path)
    try:
        db.executescript("""
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY,
            username TEXT NOT NULL UNIQUE COLLATE NOCASE,
            password_hash BLOB NOT NULL,
            password_salt BLOB NOT NULL,
            role TEXT NOT NULL CHECK(role IN ('owner', 'annotator')),
            disabled INTEGER NOT NULL DEFAULT 0 CHECK(disabled IN (0, 1)),
            created_at REAL NOT NULL
        );
        CREATE UNIQUE INDEX IF NOT EXISTS only_one_owner ON users(role) WHERE role='owner';
        CREATE TABLE IF NOT EXISTS sessions (
            token_hash BLOB PRIMARY KEY,
            user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            csrf_token TEXT NOT NULL,
            created_at REAL NOT NULL,
            expires_at REAL NOT NULL
        );
        CREATE INDEX IF NOT EXISTS sessions_user_id ON sessions(user_id);
        CREATE TABLE IF NOT EXISTS ear_assignments (
            ear_id TEXT PRIMARY KEY,
            user_id INTEGER REFERENCES users(id),
            status TEXT NOT NULL DEFAULT 'unassigned'
                CHECK(status IN ('unassigned', 'assigned', 'in_progress', 'complete')),
            updated_at REAL NOT NULL
        );
        CREATE TABLE IF NOT EXISTS label_revisions (
            ear_id TEXT NOT NULL,
            view INTEGER NOT NULL,
            revision INTEGER NOT NULL DEFAULT 0,
            updated_at REAL NOT NULL,
            PRIMARY KEY (ear_id, view)
        );
        """)
    finally:
        db.close()


def create_user(username, password_hash, password_salt, role, *, path=None, now):
    normalized = normalize_username(username)
    with transaction(path) as db:
        cur = db.execute(
            "INSERT INTO users(username,password_hash,password_salt,role,created_at) VALUES(?,?,?,?,?)",
            (normalized, password_hash, password_salt, role, now),
        )
        return cur.lastrowid


def get_user(username, *, path=None):
    db = connect(path)
    try:
        return db.execute("SELECT * FROM users WHERE username=? COLLATE NOCASE", (username.strip(),)).fetchone()
    finally:
        db.close()


def get_user_by_id(user_id, *, path=None):
    db = connect(path)
    try:
        return db.execute("SELECT * FROM users WHERE id=?", (user_id,)).fetchone()
    finally:
        db.close()


def owner_exists(*, path=None):
    db = connect(path)
    try:
        return db.execute("SELECT 1 FROM users WHERE role='owner' LIMIT 1").fetchone() is not None
    finally:
        db.close()
