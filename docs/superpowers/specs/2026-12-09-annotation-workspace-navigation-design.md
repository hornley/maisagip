# Annotation workspace navigation design

## Intent

Make the group annotation workspace easier to scan and navigate by grouping its existing work into clear sections and reducing noise in the ear list.

## Chosen approach

Keep one page and add a role-aware section tablist with **Import**, **Overview**, and **Ear Annotation** tabs. Selecting a tab shows its associated tabpanel and hides the other panels. Import appears only for owners. Owners and local/demo mode start on Import; annotators start on Ear Annotation. The Ear Annotation panel keeps the status filter directly above the ear list. On small screens, the navigation becomes a compact horizontal control.

Remove the **Views**, **Labels**, and **Ground truth** columns from each ear row. Keep the existing **Details** action and its per-view information so annotators can still review views and labels when needed. Retain assignment, status, draw, completion, and owner delete controls.

Remove the Ground truth panel and its visible page controls entirely, including its editor and CSV export. Preserve existing ground-truth files, API routes, and stored values; this request is a UI cleanup and should not erase existing data or change backend behavior.

## Approaches considered

- **One-page section tabs (chosen):** matches the requested Import, Overview, and Ear Annotation sections while keeping the workflow in one page and showing one panel at a time.
- **One-page sidebar anchors:** leaves all sections in the document flow and moves the viewport instead of selecting a focused work area.
- **Separate pages:** creates clearer isolation but adds navigation steps between overview and annotation.
- **Delete the underlying ground-truth data and API too:** goes beyond the unused UI and risks destroying existing records or affecting other callers.

## Goals and constraints

- Preserve current owner and annotator permissions and all annotation behavior.
- Keep the existing vanilla HTML, CSS, and JavaScript structure; add no dependencies.
- Use tablist, tab, and tabpanel semantics, with selected-tab state, panel labeling, and keyboard navigation using arrow keys, Home, and End.
- Make the section navigation usable on narrow screens as a compact horizontal control.
- Remove ground-truth controls and requests from the page while leaving backend and stored data intact.

## Non-goals

- Redesigning the login page or box-drawing editor.
- Changing assignment, upload, validation, or label formats.
- Deleting `ground_truth.csv`, ground-truth API routes, or database records.
