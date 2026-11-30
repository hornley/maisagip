# Group Annotation Server Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `workflow-implementation` to execute this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Copy the complete Maisagip working project to harley and provide a public HTTPS annotation workspace with individual accounts, whole-ear assignments, and safe shared label editing.

**Architecture:** Add a separate FastAPI app entry point dedicated to annotation, leaving the regular inspection app intact. Use SQLite for accounts, revocable sessions, assignments, and per-view label revisions; authorize each dataset request before it reaches the existing file-backed API. Serve the existing annotation canvas with a login screen and owner assignment controls. Transfer the full source tree over Tailscale Taildrop, verify it against a source manifest, install a Linux environment, then run the dedicated app behind Tailscale Funnel.

**Tech Stack:** FastAPI, Python standard library SQLite and `hashlib.scrypt`, existing vanilla JavaScript frontend, systemd user service, Tailscale Funnel and Taildrop.

---

## Preflight findings and constraints

- The linked harley machine is Linux x64. `/home/harley/Documents/maisagip` does not exist yet; `/home/harley/Documents` is owned by `harley`, and the disk has about 333 GB free.
- Tailscale is installed on both machines and they are on the same tailnet. SSH to harley is unavailable because key/password authentication was denied. Harley is tagged; [Tailscale's Taildrop documentation](https://tailscale.com/docs/features/taildrop) says Taildrop cannot send files to/from tagged devices, so use a one-time source stream bound to the Mac's Tailscale interface and restricted to harley's current Tailscale address. Recheck both addresses and connectivity immediately before transfer; do not use Funnel for the transfer.
- Funnel currently has tailnet-only endpoints. Public Funnel policy is not confirmed; enable it only after the annotation app is ready and authenticated. [Funnel's requirements](https://tailscale.com/docs/features/tailscale-funnel) include HTTPS and ports 443, 8443, or 10000. Inspect exact existing endpoint/port mappings before enabling; use an unused permitted port and preserve existing endpoints.
- Existing Funnel mappings occupy 443 (proxy to `127.0.0.1:8000`) and 8443 (proxy to `127.0.0.1:18765`); do not change them. The `8000` listener belongs to another application and `18765` is occupied. `127.0.0.1:18080` is free, so use it for the Maisagip app and expose it on Funnel HTTPS port 10000. Harley's systemd user manager has linger enabled; the three failed desktop portal/notification units are unrelated.
- The source `/Users/hornley/Thesis/maisagip` is about 11 GB with about 5.2 GB under `data/`, a 1.2 GB macOS `.venv`, and a 165 MB nested `external/yolov7` repository. It has roughly 100 modified/untracked status entries, including changes to `backend/app/main.py`, `backend/app/config.py`, `backend/app/dataset_api.py`, `frontend/dataset.html`, and `frontend/dataset.js`. Do not stage, commit, clean, reset, or update this source checkout.
- The active T3 worktree is rebased on the current `origin/main` (`5c84e51`) and contains the approved specification commits. Its unrelated untracked `.DS_Store` and `external/` entries must remain untouched.
- GitHub issue [#6](https://github.com/hornley/maisagip/issues/6) is already open and linked to this thread.

## File map

- `backend/app/collaboration_db.py` — SQLite connections, schema creation, and transaction helpers for users, sessions, ear assignments, and label revisions.
- `backend/app/auth.py` — password hashing, session lookup, authentication/role helpers, CSRF validation, and login throttling.
- `backend/app/auth_api.py` — login, logout, current-user, CSRF-token, and owner-only annotator-list endpoints.
- `backend/app/manage_accounts.py` — local owner bootstrap and owner commands to create, disable, and reset annotator accounts. Password input is interactive and never appears in command arguments.
- `backend/app/annotation_api.py` — owner assignment APIs, annotator workspace/status APIs, and owner-only labels export.
- `backend/app/annotation_server.py` — annotation-only FastAPI app, request authorization, login and Dataset entry pages, allow-listed static assets, and minimal health route.
- `backend/app/config.py` — annotation DB and secret-file configuration, overridable with environment variables for tests and deployment.
- `backend/app/dataset_api.py` — assigned-ear access checks, owner-only dataset-wide actions, and revision-checked atomic writes for per-view YOLO labels and per-ear annotation CSV fields.
- `frontend/login.html`, `frontend/login.js` — sign-in and sign-out.
- `frontend/dataset.html`, `frontend/dataset.js`, `frontend/styles.css` — assignment list, role-based controls, completion status, CSRF, label revisions, and visible stale-save errors while retaining the current canvas, per-ear grade/appearance/uniformity fields, and active YOLO class order.
- `backend/tests/test_collaboration_db.py`, `backend/tests/test_auth.py`, `backend/tests/test_annotation_access.py`, `backend/tests/test_annotation_api.py`, `backend/tests/test_annotation_server.py` — behavior tests for storage, access boundaries, assignments, save conflicts, and the reduced app surface.
- `ops/maisagip-annotation.service` — systemd user service for the dedicated app on loopback port 18080, using a Linux venv under `/home/harley/.venvs/maisagip` so the copied macOS `.venv` remains intact.
- `README.md` — local owner setup, annotator workflow, export, service operation, and Funnel URL instructions.

## Execution order

```text
Task 1: authentication and SQLite schema
               ↓
Task 2: assignment API, access control, conditional label writes
               ↓
Task 3: role-aware Dataset UI
               ↓
Task 4: annotation-only app, service unit, and operator documentation
               ↓
Task 5: integrated review and required checks
               ↓
Task 6: pull request, review, CI, merge
               ↓
Task 7: transfer, overlay merged server code, configure service and Funnel
               ↓
Task 8: verify live workspace and record closeout
```

The code tasks are sequential because each later task imports or modifies interfaces created by the previous one: Task 2 uses Task 1's DB/auth interfaces; Task 3 uses Tasks 1–2 APIs; Task 4 imports all three routers and owns only `annotation_server.py`, the systemd unit, README instructions, and its app-surface test. Shared GitHub operations and remote state changes remain coordinator-owned.

### Task 1: Authentication, revocable sessions, and account bootstrap

**Files:**
- Create: `backend/app/collaboration_db.py`
- Create: `backend/app/auth.py`
- Create: `backend/app/auth_api.py`
- Create: `backend/app/manage_accounts.py`
- Modify: `backend/app/config.py`
- Create: `backend/tests/test_collaboration_db.py`
- Create: `backend/tests/test_auth.py`

- [x] Create the SQLite schema under `config.DATA_DIR / "annotation.sqlite3"`: `users`, `sessions`, `ear_assignments`, and `label_revisions`. Enable foreign keys and a busy timeout for every connection. Use transactions for account/session changes.
- [x] Create the database with owner-only file permissions. Keep the HMAC signing key outside the repo and fail closed if the configured key is missing or has group/world permissions.
- [x] Hash passwords with `hashlib.scrypt` and a unique random salt. Store no plaintext passwords. Store only a hash of each random session token; set the browser cookie `Secure`, `HttpOnly`, `SameSite=Lax`, path `/`, with a bounded lifetime.
- [x] Add login throttling keyed by normalized username, with a temporary lockout after repeated failures. Do not rely on client IP headers because requests arrive through a local proxy. Return the same login error for unknown, disabled, and incorrect-password accounts.
- [x] Add `/auth/login`, `/auth/logout`, `/auth/me`, and `/auth/csrf`. Require same-origin validation and a session CSRF token for authenticated mutations. Login and logout must rotate or revoke tokens.
- [x] Add local `bootstrap-owner`, `create-annotator`, `disable-account`, and `reset-password` commands. `bootstrap-owner` refuses to run if an owner already exists. Read passwords with `getpass`; never accept them in command-line arguments or print them.
- [x] Write tests for successful and failed login, expired/revoked sessions, disabled accounts, password reset invalidating sessions, lockout behavior, CSRF rejection, and bootstrap refusing a second owner.
- [x] Run `python -m pytest backend/tests/test_collaboration_db.py backend/tests/test_auth.py -q`; all new auth and storage tests must pass.

### Task 2: Whole-ear assignments, request authorization, and conflict-safe label saves

**Files:**
- Create: `backend/app/annotation_api.py`
- Create: `backend/tests/test_annotation_access.py`
- Create: `backend/tests/test_annotation_api.py`
- Modify: `backend/app/dataset_api.py`

- [x] Add owner APIs to list annotators and assign/reassign an entire ear. Persist `assigned`, `in_progress`, `complete`, and unassigned state with owner and update time. Assignment changes share the SQLite serialization used by saves.
- [x] Add an annotator workspace API that returns only ears assigned to the signed-in user, each ear's views/label state, its completion state, and the current per-view revision. Add an owner view that includes all ears.
- [x] Restrict `/dataset/stats`, `/dataset/validate`, `/dataset/ground-truth`, uploads, ear deletion, dataset splitting, and export to owners. For annotators, return only assigned ears and scoped counts; deny global ground truth, validation, imports, deletion, and splitting. Permit the assigned annotator and owner to read/write per-ear `grading_class`, `appearance_state`, and `kernel_uniformity`; keep `ground_truth.csv` owner-only.
- [x] Permit both roles to read images and labels only for ears they own or have assigned. Permit annotators to write labels only for their assigned ears. Reject access after reassignment even when the annotator still has an open browser session.
- [x] For each label view and per-ear annotation record, return an ETag revision and require `If-Match` on writes. Under one SQLite write transaction, verify the caller's assignment and revision, atomically replace the label/CSV, then advance the revision. Build the ETag from both the stored revision and current content hash so a process restart after file replacement but before revision commit still rejects an old save. On a stale revision return HTTP 409 without changing the file or revision. Mark an ear in progress after its first successful annotation save.
- [x] Allow completion only when every present view has a valid label containing the required `corn_ear` box. On failure, return the exact views that remain incomplete. Reassignment resets completion to assigned unless the owner explicitly marks it complete afterward.
- [x] Add owner-only `GET /annotation/export` as a zip containing merged YOLO labels under `data/raw/detector/labels/` plus `appearance_state.csv` and `grading_class.csv`, preserving current class IDs/order. Keep source images and owner-only `ground_truth.csv` in the project data tree. The owner can run the existing validator against the raw dataset after export.
- [x] Test unauthed access to every data route, annotator cross-ear reads/writes, owner-only operations, reassignment during an open session, parallel stale writes to the same view, successful concurrent writes to different views, assignment/status persistence, and export contents.
- [x] Run `python -m pytest backend/tests/test_annotation_access.py backend/tests/test_annotation_api.py backend/tests/test_dataset_api.py -q`; all new behavior and existing Dataset API tests must pass.

### Task 3: Role-aware Dataset sign-in and assignment UI

**Files:**
- Create: `frontend/login.html`
- Create: `frontend/login.js`
- Modify: `frontend/dataset.html`
- Modify: `frontend/dataset.js`
- Modify: `frontend/styles.css`

- [x] Make the login page submit credentials to `/auth/login`, keep credentials out of browser storage, display neutral login errors, and navigate to the Dataset entry page after success. Provide a logout control that calls `/auth/logout`.
- [x] On Dataset startup, call `/auth/me`; redirect unauthenticated visitors to `/login`. Use the returned role to hide owner-only controls and choose the correct workspace/list/stats calls.
- [x] Show annotators only their assigned ears, views, current status, and label counts. Add owner controls to choose an annotator and assign/reassign whole ears, plus status filters. Do not render upload/delete/ground-truth/split/export/validation controls for annotators.
- [x] Keep assigned-ear grading class, appearance, and kernel-uniformity fields editable for annotators; keep global ground-truth editing owner-only. In annotation-only mode, remove the Inspect and History navigation links and hide demo-only UI.
- [x] Include the CSRF token on every mutation and the current ETag in label save `If-Match`. If the API returns HTTP 409, keep local drawings visible and tell the annotator to reload the view before retrying.
- [x] Let annotators mark an ear complete only after the API confirms all existing views are labeled. Refresh assignment and status after successful saves or reassignments.
- [x] Keep the existing canvas, keyboard controls, mobile layout, and YOLO class order. Add accessible labels and readable owner/annotator status messages.
- [x] Run the existing frontend test command `node --test frontend/tests/*.test.cjs` and add behavior coverage only where the current lightweight test harness supports it.

### Task 4: Dedicated annotation app, service configuration, and operator documentation

**Files:**
- Create: `backend/app/annotation_server.py`
- Create: `ops/maisagip-annotation.service`
- Modify: `README.md`
- Create: `backend/tests/test_annotation_server.py`

- [x] Build a separate FastAPI app that includes only auth, annotation, and required dataset routers. `/` serves the Dataset entry page, `/login` serves the login page, and only explicitly allow-listed static assets are public. Do not mount all of `frontend/`; allow only the login and Dataset assets, including `demo.js` where referenced.
- [x] Keep `/inspect`, `/report/*`, `/history`, model loaders, and the regular inspection page out of the annotation app entirely. If the current Dataset page requests `/ui-config`, return only `{"demo_mode": false}`. `/health` returns only a minimal liveness response.
- [x] Require a session on every dataset API and image/label response before reading any dataset file. Add route-level owner/assignment checks after authentication. Enforce same-origin requests; do not enable wildcard CORS.
- [x] Make the listening address configurable but default the annotation app to `127.0.0.1:18080`. Store the session secret in a harley-owned file under `~/.config/maisagip/` with mode `0600`; never place it in the repository or logs.
- [x] Accept only expected localhost and `*.ts.net` Host values. Do not trust client-supplied `Forwarded` or `X-Forwarded-For` headers for access control.
- [x] Add a systemd user service that runs `/home/harley/.venvs/maisagip/bin/uvicorn backend.app.annotation_server:app --host 127.0.0.1 --port 18080` from the copied project directory and reads a protected environment file. Document how to enable and inspect it, how to bootstrap the owner, how to create annotators, and how Funnel exposes the HTTPS `*.ts.net` address on port 10000.
- [x] Check whether harley's systemd user manager is active and whether linger is enabled. If linger is required and `sudo -n loginctl enable-linger harley` is unavailable, request the sudo password only through the T3 private secret card and pass it to `sudo -S` via a private file; never ask for it in chat or log it.
- [x] Test the app's route table, anonymous redirects, authenticated Dataset page, allow-listed assets, minimal health response, and absence of inspection/report/history routes.
- [x] Run `python -m pytest backend/tests/test_annotation_server.py backend/tests/test_auth.py backend/tests/test_annotation_access.py backend/tests/test_annotation_api.py -q`.

### Task 5: Integrated review and project checks

**Files:** all files changed by Tasks 1–4; no independent file ownership.

- [x] Review the integrated diff against every acceptance criterion in `docs/superpowers/specs/2026-11-30-group-annotation-server-design.md`.
- [x] Run the repository checks: `python -m pytest backend/tests -q` and `node --test frontend/tests/*.test.cjs`. Do not run model training or inference.
- [x] Run `python -m compileall -q backend` and `git diff --check`.
- [x] Confirm tests use temporary directories and never touch the source `data/` tree or user accounts.
- [x] Run a delegated final code review using GPT-6.1 Sol with low reasoning; fix any valid findings and re-review the final integrated diff.

### Task 6: Pull request, checks, and merge

**Files:** no additional source files beyond required review/documentation fixes.

- [ ] Open a PR against `main` linked to issue #6. Explain the public Funnel URL model, app-account boundary, owner/annotator permissions, and remote deployment steps.
- [ ] Link the PR to this T3 thread immediately after creation. Run required CI and review steps; resolve actionable findings and wait for checks to pass.
- [ ] Merge only after required reviews and checks pass. Do not publish any dataset or model files to GitHub.

### Task 7: Verify and transfer the full source project to harley

**Files:** remote copy at `/home/harley/Documents/maisagip`; source `/Users/hornley/Thesis/maisagip` remains unchanged.

- [ ] Generate a source manifest of every regular file's relative path, byte length, SHA-256, and executable bit, plus every symlink target. Save it outside the source tree.
- [ ] Recheck `/home/harley/Documents/maisagip` is still absent. Bind a one-time HTTP streaming handler to the Mac Tailscale interface; the handler accepts only GET requests from harley's current Tailscale address and streams a tar archive rooted at the source tree. On harley, pull the stream over its Tailscale address and extract as `harley`. Include `.git`, ignored data/weights, all uncommitted and untracked work, `.venv`, and the nested `external/yolov7` repository. Do not expose the transfer through Funnel or modify the Mac source. Stop the temporary handler immediately after transfer.
- [ ] Reassemble and extract the archive as user `harley`. Compare the destination manifest to the source manifest; verify the root and nested `external/yolov7` Git status/head and confirm all ignored weights/data are present. Keep the source copy intact.
- [ ] Install a fresh Linux virtual environment at `/home/harley/.venvs/maisagip` from the copied `requirements.txt`; never execute or replace the copied macOS `.venv`.
- [ ] Apply the merged annotation-server code onto the copied working state without staging or committing any unrelated source changes. Resolve only required app integration conflicts while preserving all pre-transfer files. Run the backend and frontend checks on this exact copied working tree before starting the service.
- [ ] Initialize the server secret file with cryptographically random bytes, owned by `harley`, mode `0600`; run the local owner-bootstrap command through a private input path. No secret is printed in chat or shell history.
- [ ] Register `/home/harley/Documents/maisagip` as a T3 project after the folder is present and verified.

### Task 8: Start Funnel and verify the live workspace

**Files:** remote service/configuration and issue #6 closeout record.

- [ ] Start and enable the systemd user service; confirm it listens only on `127.0.0.1:18080` and that its health route returns the minimal healthy response.
- [ ] Recheck current Funnel endpoint/port mappings and configure public Funnel HTTPS on port `10000` forwarding to `http://127.0.0.1:18080`. Preserve the existing 443 and 8443 endpoints. If policy blocks public Funnel or requires account-admin action unavailable to this session, stop and report the exact blocker; do not replace it with a different public tunnel.
- [ ] Record the generated `*.ts.net` URL. Before sharing it, verify unauthenticated requests reveal only the login page and receive no dataset bytes.
- [ ] Verify the owner can sign in, create/disable/reset an annotator through the local account command, assign one whole ear, and export/validate the combined labels.
- [ ] Verify an annotator can sign in from an ordinary browser, see only their assigned ears, save labels, and cannot access another ear or owner-only action. Confirm stale saves return a visible conflict and inspection/report/history paths are unavailable.
- [ ] Restart the service and confirm users, assignments, status, and labels persist. Confirm the Tailscale Funnel URL serves HTTPS without Tailscale installed on the client.
- [ ] Record transfer manifests, service health, public URL, verification results, and the remaining Mac source copy in the issue. Close issue #6 only after all acceptance criteria pass.

## Plan self-review

- **Spec coverage:** transfer, source retention, Linux setup, public HTTPS access, individual accounts, secure sessions, owner/annotator roles, whole-ear assignments, safe saves, YOLO export/validation, annotation-only routes, restart persistence, and operational requirements each map to Tasks 1–8.
- **Placeholders:** no TODO, TBD, or unspecified task; all commands and affected paths are named.
- **Consistency:** per-view ETags allow separate views of one ear to be saved concurrently while rejecting stale writes to the same view. Ear assignment and status remain whole-ear. The app uses the existing raw image and label tree and preserves the fixed YOLO class order.
- **Scope:** code changes are implemented and reviewed before the 11 GB transfer; the verified transfer is then overlaid only with the merged app code. No model training or external data hosting is included.
