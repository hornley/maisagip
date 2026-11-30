# Group Annotation Server Design

**Status:** Design direction approved by the user on 2026-11-30; written-spec review is pending.

## Goal

Move the complete Maisagip working project and dataset to harley, then serve an invite-only annotation workspace that groupmates can reach from ordinary browsers over the internet.

## Current state

The Dataset page already supports uploads and local YOLO box annotation. Dataset images and labels live under `data/raw`; the app serves them from FastAPI. The existing server is designed for local use, binds to loopback, has no collaborator accounts or work assignments, and includes inspection/model routes.

The full source project is `/Users/hornley/Thesis/maisagip`. It is about 11 GB, including about 5.2 GB under `data/`, a nested YOLOv7 repository, and substantial uncommitted and untracked work. The active T3 worktree is only a partial copy and does not contain the full local dataset or weights. The destination is `~/Documents/maisagip` on harley, which resolves to `/home/harley/Documents/maisagip`.

## Approved direction

Use Tailscale Funnel on harley. Funnel provides a public HTTPS `*.ts.net` URL, so groupmates can use a browser without installing Tailscale or configuring a custom domain. Funnel is public: anyone can reach the sign-in page. The application must require an account before serving dataset content or accepting changes.

Use individual application accounts rather than a shared password. An owner creates and disables accounts; there is no public registration, external identity provider, or email-domain requirement. Account credentials are distributed by the owner outside this application.

## Project transfer

Copy the complete working tree from `/Users/hornley/Thesis/maisagip` to `/home/harley/Documents/maisagip`. Preserve tracked files, ignored dataset and model files, uncommitted and untracked work, the main Git history, and the nested `external/yolov7` Git repository. Do not overwrite an existing non-empty destination. Keep the source project intact until the copied files and running annotation server are verified. Compare source and destination manifests, including file sizes and cryptographic hashes, and confirm the Git status and nested repository state match. Recreate the Python environment on Linux instead of relying on a copied macOS virtual environment.

The server uses the copied project directory as its persistent data root. Annotation changes continue to update the existing YOLO labels and annotation metadata in that copy; no cloud dataset store or data-format migration is part of this change.

## Annotation-only server

Add a dedicated server mode that serves the Dataset UI as its entry page and exposes only the dataset APIs it requires. It must not serve the general inspection page or expose `/inspect`, inference reports, inspection history, or model-loading routes. Bind FastAPI to loopback on harley and place Tailscale Funnel in front of it over HTTPS.

Authentication applies to the Dataset page, dataset reads, uploads, label reads and writes, annotation metadata, validation, export, and destructive dataset actions. Unauthenticated requests receive no dataset content. Use password hashes, server-checked sessions in `Secure`, `HttpOnly`, `SameSite=Lax` cookies, CSRF protection for mutating requests, and login throttling. Store the session-signing secret outside Git with restrictive file permissions. Create the first owner only through a local bootstrap command; never offer public first-account registration. Disabling an account or resetting its password revokes all of its active sessions.

## Accounts and assignments

Store accounts and assignment state in a small SQLite database under the project data directory. An owner can create, disable, and reset annotator accounts and assign whole ears. All views for an ear share one assignment. Annotators can read and edit labels, and update completion state, only for their assigned ears; the owner can view and reassign all ears. Uploading or deleting ears, editing global ground truth, creating dataset splits, and exporting the merged dataset are owner-only. Dataset-wide counts and validation details are owner-only; annotators see status and counts only for their own assignments.

Track each ear as unassigned, assigned, in progress, or complete, along with its owner and last update. Saves must identify the signed-in user and compare the submitted revision while holding the same serialized operation that writes the label file and advances the revision. Assignment changes use the same serialization so a reassignment cannot race with an in-flight save. Write label files atomically and advance revisions only after persistence succeeds. Keep YOLO `.txt` labels in the existing class order and directory layout; export the combined annotations in the same layout and allow the existing dataset validator to check the result.

## Acceptance criteria

- The complete source working state, dataset, weights, and nested YOLOv7 repository are present at `/home/harley/Documents/maisagip`; source and destination file manifests match, Git and nested-repository status are preserved, the Linux environment is recreated, and the source remains available until verification succeeds.
- The annotation server starts from the copied folder and persists data and assignment state across restarts.
- The app is reachable at the Funnel HTTPS URL without Tailscale on annotator devices or a custom domain.
- Only owner-created accounts can view or change dataset content; every dataset API and destructive action enforces the same access boundary.
- The annotation-only server does not expose inspection or model-inference routes.
- The server entry page is the Dataset UI; general inspection pages and APIs are unavailable in annotation-only mode.
- The owner can assign and reassign complete ears; annotators see their assignments and completion state.
- Concurrent or stale saves fail visibly instead of overwriting another saved annotation; the label write and revision update are serialized with assignment changes.
- The owner can export the merged YOLO dataset and validate it with the existing validator.

## Out of scope

- Public account registration, Google or other OAuth, and email delivery.
- Custom domains, Cloudflare Access, or requiring annotators to install Tailscale.
- Model training or inference in the annotation server.
- Deleting the source copy immediately after transfer.
- Multi-server deployment or cloud-hosted dataset storage.

## Operational notes

Harley must remain online for the shared workspace to be available. Tailscale Funnel must be enabled for the tailnet, and the server owner must keep the Tailscale client and the Maisagip service running. The Funnel URL is public, so account authentication is mandatory before sharing it.
