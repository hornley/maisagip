# Annotation Workspace Navigation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the group annotation page easier to navigate, simplify its ear list, and remove the unused ground-truth UI.

**Architecture:** Keep the existing single-page vanilla HTML/CSS/JavaScript workspace. Add a role-aware sidebar linking to section anchors, remove the Views, Labels, and Ground truth columns, and remove the ground-truth panel and its page-side loading/edit/export code. Preserve the current view/label details, role controls, backend API, and stored ground-truth data.

**Tech Stack:** HTML, CSS, browser JavaScript.

**Spec:** `docs/superpowers/specs/2026-12-09-annotation-workspace-navigation-design.md`

## Global Constraints

- Preserve current owner and annotator permissions and all annotation behavior.
- Keep the existing vanilla HTML, CSS, and JavaScript structure; add no dependencies.
- Make the sidebar usable on narrow screens and by keyboard.
- Remove ground-truth controls and requests from the page while leaving backend and stored data intact.

## Review Focus

- Owner mode shows Import navigation and all owner-only import actions.
- Annotator mode hides Import and keeps assignment and annotation actions available.
- Ear status filtering stays directly above the ear list reached by the Ear Annotation link.
- Collaborative and local dataset modes render the correct compact table columns and empty-state colspan.
- Details still exposes view and label review after the summary columns are removed.
- At phone widths, only the table scrolls horizontally; the Ear Annotation filter stays within the page width.
- Around 900px, owner import views use two columns so their paired upload controls fit the available content width.
- Narrow screens keep the compact horizontal section navigation usable.

---

### Task 1: Restructure the dataset workspace

**Files:**
- Modify: `frontend/dataset.html`
- Modify: `frontend/styles.css`
- Modify: `frontend/dataset.js`

**Interfaces:**
- Keep the existing page sections and role state; use anchor IDs for Import, Overview, and Ear Annotation.
- Keep backend ground-truth APIs and files unchanged.

- [ ] **Step 1: Add role-aware section navigation and semantic section anchors.**

Add a sidebar with links to the existing Import, Overview, and Ear Annotation sections. Mark Import with `data-owner-only`, matching the existing role visibility mechanism. Keep the dataset heading and current session controls. Group the status filter and ear list under Ear Annotation so the filter remains adjacent to its list.

Remove the Ground truth panel markup and its Export CSV control from `frontend/dataset.html`.

- [ ] **Step 2: Add responsive sidebar and compact table styling.**

Use a persistent sidebar on wide screens and a compact horizontal navigation on narrow screens. Constrain the Ear Annotation grid to its available width so the existing table wrapper owns horizontal scrolling. At viewport widths below 1100px, use two columns for the owner import views. Preserve visible focus styles and avoid trapping keyboard focus. Remove the Views, Labels, and Ground truth table headers and cells; keep status, assignment, and row actions. Keep view and label details in the existing expanded Details row.

- [ ] **Step 3: Remove the ground-truth UI path from the page script.**

In `frontend/dataset.js`, remove the `/dataset/ground-truth` page request, row rendering input, panel rendering and saving functions, and CSV export handler. Remove the table-column logic and ground-truth wording from the ear-delete confirmation. Update rendered-row `colspan` values for collaborative and local modes. Leave backend routes and stored data untouched.

- [ ] **Step 4: Inspect the final diff and changed UI paths.**

Run `git diff --check`, inspect the HTML/CSS/JS changes, and search the dataset page sources for leftover ground-truth UI references. Confirm the remaining references are only unrelated backend/API or stored-data code, which this plan leaves intact.
