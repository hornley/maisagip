# Annotation workspace verification

Use this guide against one immutable candidate commit. It covers the restricted group workspace and the same dataset page in the inspection app's local/demo mode. The group app is `backend.app.annotation_server:app`; the inspection app is `backend.app.main:app`.

## Candidate and isolated resources

From the repository root, choose the commit under review and create a detached QA worktree. Keep disposable app resources under the QA directory and preserve evidence in its own mode-0700 temporary directory. Never point the server at the installed service, `/home/harley/Documents/maisagip`, or its database.

```bash
export REPO_ROOT="$(git rev-parse --show-toplevel)"
export QA_ROOT="$(mktemp -d /tmp/maisagip-annotation-qa.XXXXXX)"
export EVIDENCE_ROOT="$(mktemp -d /tmp/maisagip-annotation-evidence.XXXXXX)"
chmod 0700 "$EVIDENCE_ROOT"
export CANDIDATE_SHA="$(git -C "$REPO_ROOT" rev-parse HEAD)"
git -C "$REPO_ROOT" worktree add --detach "$QA_ROOT/app" "$CANDIDATE_SHA"
cd "$QA_ROOT/app"
python3 -m venv "$QA_ROOT/venv"
"$QA_ROOT/venv/bin/python" -m pip install -r requirements.txt
umask 077
mkdir -m 0700 "$QA_ROOT/config" "$QA_ROOT/data"
openssl rand -base64 48 > "$QA_ROOT/config/session.key"
export MAISAGIP_ANNOTATION_DB="$QA_ROOT/data/annotation.sqlite3"
export MAISAGIP_ANNOTATION_SECRET_FILE="$QA_ROOT/config/session.key"
```

Before starting the foreground server, print the exact environment exports for every additional terminal:

```bash
printf 'export QA_ROOT=%q\n' "$QA_ROOT"
printf 'export REPO_ROOT=%q\n' "$REPO_ROOT"
printf 'export EVIDENCE_ROOT=%q\n' "$EVIDENCE_ROOT"
printf 'export MAISAGIP_ANNOTATION_DB=%q\n' "$MAISAGIP_ANNOTATION_DB"
printf 'export MAISAGIP_ANNOTATION_SECRET_FILE=%q\n' "$MAISAGIP_ANNOTATION_SECRET_FILE"
```

Record the exact candidate version, then start the restricted server in the first terminal:

```bash
git -C "$QA_ROOT/app" rev-parse HEAD
"$QA_ROOT/venv/bin/python" -m uvicorn backend.app.annotation_server:app --host 127.0.0.1 --port 18082
```

In each additional terminal, paste all five exact export lines printed above, then use the QA worktree. Readiness must return `{"status":"ok"}` and the sign-in page must return HTTP 200:

```bash
cd "$QA_ROOT/app"
curl --fail --silent --show-error http://127.0.0.1:18082/health
curl --fail --silent --show-error --output /dev/null --write-out '%{http_code}\n' http://127.0.0.1:18082/login
```

The version under test is the SHA printed by `git rev-parse HEAD`; the page's JavaScript and CSS are served from that worktree. Do not use an existing systemd service as the target.

## Accounts and password handling

Create one QA owner and one QA annotator in the isolated database. The account commands prompt interactively. Enter passwords into the terminal's hidden prompt or the browser's password field; do not paste them into chat, shell arguments, environment variables, screenshots, or ordinary logs.

```bash
cd "$QA_ROOT/app"
"$QA_ROOT/venv/bin/python" -m backend.app.manage_accounts bootstrap-owner qa-owner
"$QA_ROOT/venv/bin/python" -m backend.app.manage_accounts create-annotator qa-annotator
```

Use the temporary accounts only. All test imports write beneath the detached worktree's `data/` directory; the annotation database and signing key are under `QA_ROOT`.

Create a small, visibly colored QA image for the import and drawing steps. It is stored outside the dataset tree until uploaded through the owner UI:

```bash
mkdir -m 0700 "$QA_ROOT/fixtures"
"$QA_ROOT/venv/bin/python" -c 'import os; from pathlib import Path; from PIL import Image, ImageDraw; image = Image.new("RGB", (640, 480), "#d5e7c1"); draw = ImageDraw.Draw(image); draw.ellipse((220, 55, 420, 430), fill="#f1c64c", outline="#684c22", width=8); [draw.line((250, y, 390, y), fill="#8d5a2d", width=3) for y in range(100, 400, 24)]; image.save(Path(os.environ["QA_ROOT"]) / "fixtures" / "qa-ear.jpg", quality=90)'
```

Use this single-view image for the UI flow. It is synthetic and is intended only to exercise upload, details, assignment, drawing, and save controls.

## Restricted workspace paths

Open `http://127.0.0.1:18082/login` in a browser. Use visible browser interaction and inspect the rendered page at desktop width and a phone width (for example 390 CSS pixels). Keep the browser console and network log free of credentials.

### Owner

1. Sign in as `qa-owner`. Expect `#session-identity` to show `qa-owner · Owner`, the `.workspace-sidebar[role="tablist"]` tablist to contain Import, Overview, and Ear annotation, and owner controls to be visible. The Import tab `#workspace-tab-import` is selected initially and controls `#import-section`; the other tabs control `#overview-panel` and `#ear-annotation-section`.
2. Activate `#workspace-tab-import`. Expect `#import-section` to be the visible tabpanel and the Overview and Ear annotation panels to be hidden. In `#ear-form`, leave `#ear-id` as `auto`, choose `#variety`, attach QA-owned image files through the `input[type="file"]` controls under `#view-slots`, and activate `#import-btn`. Expect the import status to report the created ear. Record the generated ear ID shown in the status or table row, and use it in the remaining steps. Explicitly activate `#workspace-tab-overview` before checking that the Overview counts updated.
3. Explicitly activate `#workspace-tab-ears` before using `#ears-table`. Confirm the recorded ID's row shows ear, variety, status, assignment, and actions; it has no Views, Labels, or Ground truth columns. Activate its Details control and confirm view and label information remains available.
4. Use the recorded ID's row assignment control to assign the QA ear to `qa-annotator`. Expect the row's assignee to update. The owner can still use the Ear annotation status filter `#status-filter` and the row's delete action.
5. At phone width, activate `#workspace-tab-ears`. Expect the compact horizontal tablist and status filter to remain within the page width; only the ear table may scroll horizontally. Confirm the Ear annotation panel is visible and the other tabpanels are hidden.

### Annotator

1. Sign out with `#logout-button`, then sign in as `qa-annotator`. Expect `#session-identity` to show `qa-annotator · Annotator`; Import and owner-only controls must be hidden. The Import tab `#workspace-tab-import` stays in the `.workspace-sidebar[role="tablist"]` DOM and is hidden, and `#workspace-tab-ears` is selected initially with `#ear-annotation-section` visible. Explicitly activate `#workspace-tab-ears` before using the table or assignment controls after sign in.
2. Verify keyboard navigation on the two visible tabs. Click `#workspace-tab-ears`, press `ArrowRight`, and expect focus and selection to move to `#workspace-tab-overview`; press `ArrowRight` again and expect focus and selection to wrap to `#workspace-tab-ears`. From Ear annotation, press `ArrowLeft` and expect Overview; press `ArrowLeft` again and expect Ear annotation. Repeat with `ArrowDown` and `ArrowUp` to confirm they behave like the corresponding horizontal arrows. From either focused tab, press `Home` and expect focus and selection on Overview; press `End` and expect focus and selection on Ear annotation. At every step, confirm Import remains hidden and is skipped, only the selected tab has `aria-selected="true"`, and the selected tabpanel is visible.
3. Explicitly activate `#workspace-tab-ears` after the keyboard checks to ensure Ear annotation is selected before using `#status-filter`. Select Assigned. Expect the ear with the recorded ID to remain visible. Activate its Draw boxes action. Expect the annotation dialog `#annotator-modal` to open with the view controls, class choices, image canvas, box list, and Save view action.
4. Select the `corn_ear` class and draw a box on the QA image. Save with `#annotator-save`; expect a saved confirmation and the recorded ID's status to change to in progress. Do not use existing dataset images.
5. Sign out and sign back in as owner. Expect the recorded ID's status to show in progress. Explicitly activate `#workspace-tab-ears` before using the table, then mark that QA ear complete using its completion action and confirm the status filter can show Complete.

### Local/demo workspace

Run the inspection app in a separate terminal from the same QA worktree. It uses the worktree's isolated `data/` directory and local owner mode; do not point it at another checkout.

```bash
cd "$QA_ROOT/app"
"$QA_ROOT/venv/bin/python" -m uvicorn backend.app.main:app --host 127.0.0.1 --port 18083
```

Open `http://127.0.0.1:18083/dataset.html`. Expect local owner mode to select the Import tab initially, with local dataset actions and no sign-in controls or collaboration status filter. Use `#workspace-tab-overview` and `#workspace-tab-ears` to switch panels; each selected tab has `aria-selected="true"`, and its associated tabpanel is visible while the other panels are hidden. Confirm compact ear rows and the Details view/label information. The inspection app is a separate local/demo path; it does not exercise owner/annotator access controls.

The candidate SHA remains the one recorded before either server starts. Confirm local-mode readiness with:

```bash
curl --fail --silent --show-error http://127.0.0.1:18083/health
```

## Evidence, side effects, and cleanup

Save screenshots and concise observations under `$EVIDENCE_ROOT/`, including candidate SHA, target URL/port, viewport, role, and outcomes. Never capture passwords, session cookies, CSRF values, or signing-key contents. The test creates two QA accounts, session rows, a temporary SQLite database, and QA ear image/label files in the detached worktree's `data/`; any annotation writes affect only those QA files. Avoid validation, split, export, or delete operations against non-QA records.

After recording evidence, stop both server processes. Remove only the worktree and disposable QA directory; retain the evidence directory at the printed `$EVIDENCE_ROOT` path:

```bash
cd "$REPO_ROOT"
git -C "$REPO_ROOT" worktree remove --force "$QA_ROOT/app"
rm -rf -- "$QA_ROOT"
```

Keep `$EVIDENCE_ROOT` intact for review and report its path with the candidate SHA.

This guide does not certify a candidate by itself. Record each owner, annotator, and local/demo path actually completed, and leave any unrun path pending.
