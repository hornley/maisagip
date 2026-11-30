"""Local-only account administration. Passwords are always entered interactively."""
import argparse
from getpass import getpass
import time

from . import auth, collaboration_db as db


def _password():
    first = getpass("Password: ")
    second = getpass("Confirm password: ")
    if len(first) < 12 or first != second:
        raise SystemExit("Passwords must match and contain at least 12 characters.")
    return first


def bootstrap_owner(username, *, password=None):
    db.init_db()
    if db.owner_exists():
        raise SystemExit("An owner account already exists.")
    try:
        username = db.normalize_username(username)
    except ValueError as exc:
        raise SystemExit(str(exc)) from exc
    password = password if password is not None else _password()
    digest, salt = auth.hash_password(password)
    return db.create_user(username, digest, salt, "owner", now=time.time())


def create_annotator(username, *, password=None):
    db.init_db()
    try:
        username = db.normalize_username(username)
    except ValueError as exc:
        raise SystemExit(str(exc)) from exc
    password = password if password is not None else _password()
    digest, salt = auth.hash_password(password)
    return db.create_user(username, digest, salt, "annotator", now=time.time())


def disable_account(username):
    db.init_db()
    with db.transaction() as conn:
        user = conn.execute("SELECT id FROM users WHERE username=? COLLATE NOCASE", (username,)).fetchone()
        if not user:
            raise SystemExit("Account not found.")
        conn.execute("UPDATE users SET disabled=1 WHERE id=?", (user["id"],))
        conn.execute("DELETE FROM sessions WHERE user_id=?", (user["id"],))


def reset_password(username, *, password=None):
    db.init_db()
    password = password if password is not None else _password()
    digest, salt = auth.hash_password(password)
    with db.transaction() as conn:
        user = conn.execute("SELECT id FROM users WHERE username=? COLLATE NOCASE", (username,)).fetchone()
        if not user:
            raise SystemExit("Account not found.")
        conn.execute("UPDATE users SET password_hash=?,password_salt=? WHERE id=?", (digest, salt, user["id"]))
        conn.execute("DELETE FROM sessions WHERE user_id=?", (user["id"],))


def main(argv=None):
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)
    for command in ("bootstrap-owner", "create-annotator", "disable-account", "reset-password"):
        p = sub.add_parser(command)
        p.add_argument("username")
    args = parser.parse_args(argv)
    if args.command == "bootstrap-owner":
        bootstrap_owner(args.username)
    elif args.command == "create-annotator":
        create_annotator(args.username)
    elif args.command == "disable-account":
        disable_account(args.username)
    else:
        reset_password(args.username)


if __name__ == "__main__":
    main()
