import stat

from backend.app import collaboration_db as db


def test_schema_has_collaboration_tables_and_private_permissions(tmp_path):
    path = tmp_path / "nested" / "annotation.sqlite3"
    db.init_db(path)
    with db.connect(path) as conn:
        names = {r["name"] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        assert {"users", "sessions", "ear_assignments", "label_revisions"} <= names
        assert conn.execute("PRAGMA foreign_keys").fetchone()[0] == 1
        assert conn.execute("PRAGMA busy_timeout").fetchone()[0] >= 1000
    assert stat.S_IMODE(path.stat().st_mode) == 0o600


def test_transaction_rolls_back(tmp_path):
    path = tmp_path / "annotation.sqlite3"
    db.init_db(path)
    try:
        with db.transaction(path) as conn:
            conn.execute("INSERT INTO users(username,password_hash,password_salt,role,created_at) VALUES('a',x'00',x'00','owner',0)")
            raise ValueError("rollback")
    except ValueError:
        pass
    with db.connect(path) as conn:
        assert conn.execute("SELECT count(*) FROM users").fetchone()[0] == 0
