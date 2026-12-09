# Annotation workspace navigation design

## Intent

Make the group annotation workspace easier to scan and navigate by grouping its existing work into clear sections and reducing noise in the ear list.

## Chosen approach

Keep one page and add a role-aware sidebar with links to **Import**, **Overview**, and **Ear Annotation**. The links navigate to sections on the page. Import appears only for owners. The Ear Annotation section keeps the status filter directly above the ear list. On small screens, the navigation becomes a compact horizontal control.

Remove the **Views**, **Labels**, and **Ground truth** columns from each ear row. Keep the existing **Details** action and its per-view information so annotators can still review views and labels when needed. Retain assignment, status, draw, completion, and owner delete controls.

Remove the Ground truth panel and its visible page controls entirely, including its editor and CSV export. Preserve existing ground-truth files, API routes, and stored values; this request is a UI cleanup and should not erase existing data or change backend behavior.

## Approaches considered

- **One-page sidebar anchors (chosen):** matches the requested Import, Overview, and Ear Annotation sections while keeping the workflow in one page.
- **Separate pages or tabs:** creates clearer isolation but adds navigation steps between overview and annotation.
- **Delete the underlying ground-truth data and API too:** goes beyond the unused UI and risks destroying existing records or affecting other callers.

## Goals and constraints

- Preserve current owner and annotator permissions and all annotation behavior.
- Keep the existing vanilla HTML, CSS, and JavaScript structure; add no dependencies.
- Make the sidebar usable on narrow screens and by keyboard.
- Remove ground-truth controls and requests from the page while leaving backend and stored data intact.

## Non-goals

- Redesigning the login page or box-drawing editor.
- Changing assignment, upload, validation, or label formats.
- Deleting `ground_truth.csv`, ground-truth API routes, or database records.
