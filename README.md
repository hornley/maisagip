# Maisagip

## Group annotation server (Linux)

The annotation server is a separate, restricted FastAPI app for group dataset work. It serves the Dataset workspace, login, and the authentication, annotation, and dataset APIs. It does not expose inspection, reports, history, or model inference.

Install the project into the dedicated Harley checkout and virtual environment:

```bash
cd /home/harley/Documents/maisagip
/usr/bin/python3 -m venv /home/harley/.venvs/maisagip
/home/harley/.venvs/maisagip/bin/pip install -r requirements.txt
```

Create the private config directory, a random signing key, and the environment file. Keep both files readable only by your account (`0600`); never put the signing key in the repository or service unit. The DB path below keeps shared annotation state in the project dataset.

```bash
install -d -m 0700 /home/harley/.config/maisagip
umask 077
python -c 'import secrets; print(secrets.token_urlsafe(48))' > /home/harley/.config/maisagip/session.key
chmod 0600 /home/harley/.config/maisagip/session.key
cat > /home/harley/.config/maisagip/annotation.env <<'EOF'
MAISAGIP_ANNOTATION_SECRET_FILE=/home/harley/.config/maisagip/session.key
MAISAGIP_ANNOTATION_DB=/home/harley/Documents/maisagip/data/annotation.sqlite3
EOF
chmod 0600 /home/harley/.config/maisagip/annotation.env
```

Create the owner once, locally on Harley, then add individual annotator accounts. These commands prompt for passwords; do not pass passwords as command-line arguments:

```bash
cd /home/harley/Documents/maisagip
/home/harley/.venvs/maisagip/bin/python -m backend.app.manage_accounts bootstrap-owner OWNER_USERNAME
/home/harley/.venvs/maisagip/bin/python -m backend.app.manage_accounts create-annotator ANNOTATOR_USERNAME
/home/harley/.venvs/maisagip/bin/python -m backend.app.manage_accounts disable-account USERNAME
/home/harley/.venvs/maisagip/bin/python -m backend.app.manage_accounts reset-password USERNAME
```

Install and start the user service:

```bash
mkdir -p ~/.config/systemd/user
cp ops/maisagip-annotation.service ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now maisagip-annotation.service
systemctl --user status maisagip-annotation.service
journalctl --user -u maisagip-annotation.service -f
```

The app listens only on `127.0.0.1:18080`. After checking the service locally, publish that port through Tailscale Funnel on HTTPS port `10000`:

```bash
tailscale funnel --https=10000 http://127.0.0.1:18080
```

Groupmates sign in at `https://<your-machine>.<your-tailnet>.ts.net:10000` using their own accounts. Tailscale must stay running on Harley while they need access. Do not use Funnel to publish ports 443 or 8443; those are used by other services on this machine.

A Hybrid Deep Learning Framework for Corn Ear Quality Grading and Defect Detection Using Computer Vision (CS 307 Thesis 1).

Full pipeline: FastAPI backend, YOLO11s-seg ear instance segmentation, EfficientNetV2-S variety classification, YOLO11s defect detection, multi-view ear merge, PNS/BAFS-based coverage rule engine, mobile-responsive web frontend, training harness, and evaluation scripts. Missing model weights use the documented demo or unavailable providers.

## Quickstart

```bash
python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn backend.app.main:app --reload --port 8000
```

Open http://localhost:8000 and upload one photo containing one or more ears, or multiple roll views of a single ear. HEIC, HEIF, JPG, JPEG, and PNG inputs are accepted. `GET /health` shows which providers are active.

## Architecture

```
backend/app/
├── main.py       POST /inspect (single or multi-file), report/view and multi-ear preview routes, /health, / (frontend)
├── pipeline.py   one photo -> segment ears -> analyze and grade each ear; multi-photo -> merge views
├── models.py     EfficientNetV2-S + YOLO11s + YOLO11s-seg providers
├── views.py      multi-view merge: variety vote, defect dedup, coverage %, traits
├── traits.py     ear size + kernel completeness from detection geometry
├── rules/        coverage-based RDSS engine + config_rules.json (PNS-based)
└── report.py     report JSON + per-view annotated images + grid
```

Pipeline stages are independent, testable units. Heavy ML stacks (`torch`, `ultralytics`) are lazy-imported only when real weights exist, so the web app and tests run on the light requirements alone.

## Inspection flow

1. **One photo:** YOLO11s-seg finds each ear instance and returns a mask. The app crops and masks each ear, then analyzes each crop independently.
2. **Multiple photos:** these are treated as views of one ear (recommended: four roll views at 0°/90°/180°/270°); the app does not segment multiple ears in a multi-photo upload.
3. For each ear crop or view, EfficientNetV2-S predicts variety and YOLO11s detects defects with bounding boxes. `views.py` merges multiple views into one ear-level result:
   - **Variety:** majority vote; ties break on confidence.
   - **Defects:** the same physical defect seen in adjacent views is deduplicated by size similarity → merged count; each class reports coverage, confidence, and which views show it.
   - **Defect coverage %:** Σ per-physical-defect largest-area / largest ear-box area.
   - Kernel completeness = worst (min) across views; ear size from the longest ear box.
4. The rule engine assigns a grade and utilization recommendation per ear. Ear segmentation isolates the ear; defect coverage is still estimated from defect bounding-box areas relative to the ear box. The report shows an individual result for each ear in a single-photo inspection, or merged view results for a multi-photo inspection.

## Grading rules (PNS-based, in `rules/config_rules.json`)

| Grade | Defect coverage |
| --- | --- |
| Extra Class | 0% |
| Class I | < 5% |
| Class II | < 10% |
| Reject | ≥ 10% |

Utilization overrides: coverage ≥ 10% → reject; any mold/insect damage → animal feed (non-human); else < 5% → human consumption; < 10% → food processing. Numbers in the JSON are your authoritative thresholds verbatim, so calibrating later requires zero code changes.

## Demo mode vs. trained models

| Provider | When active |
| --- | --- |
| Demo classifier (color heuristic) | `data/weights/efficientnetv2_s_corn.pt` missing or fails to load |
| Real EfficientNetV2-S | weights present |
| Demo defect detector (rule-based boxes) | `data/weights/yolo11s_colab_best_2026-10-08.pt` missing or fails to load |
| Real YOLO11s defect detector | `data/weights/yolo11s_colab_best_2026-10-08.pt` loads successfully |
| YOLO11s-seg ear segmenter | `data/weights/best.pt` loads successfully; used for single-photo, multi-ear inspection |
| Segmenter unavailable | `data/weights/best.pt` missing or fails to load; one-photo inspection falls back to the existing non-segmented path |

The defect detector predicts boxes, not masks. Older detector checkpoints may not include the appended `shriveled_kernels` class and must be retrained to predict it.

## Extract video frames

Install FFmpeg and use Python 3 to extract JPEG frames from every `.mov` file in a folder and its subfolders. Set the number of frames per second with `--fps`; for example, `--fps 3` extracts three frames per second.

```bash
python3 scripts/extract_mov_frames.py "/path/to/videos" --fps 3 --output-dir "/path/to/extracted-frames"
```

Each video gets a folder named after the video, under the same relative category folder. Existing nonempty video folders are skipped. Use a new output folder for a different extraction rate, or pass `--overwrite` to replace those video folders. The source videos remain in place. On macOS the script uses VideoToolbox when available; pass `--software-decode` to use software decoding.

The Dataset page can import individual images, including multiple files with their original names. Select one variety for each import. Each image receives its own dataset ID and can be assigned and annotated. Existing multi-image records remain accessible. The training bundle accepts single images and existing multi-image records.

## Dataset conventions

For variety and defect training, use individual images containing one ear. The Dataset page gives each imported image its own ID and stores it as `earNNN_v1.jpg`. Existing records with multiple views remain supported. The segmenter dataset is separate and contains photos with one or more ears, each annotated as its own mask.

HEIC/HEIF inputs are decoded with `pillow-heif`, orientation-corrected, converted to RGB, and stored for training as canonical JPEGs. The untouched upload is archived under `data/raw/originals/` with its dataset-relative path. Install this support with the normal dependencies:

```bash
pip install -r requirements.txt
```

To migrate HEIC/HEIF files already in the raw dataset, run:

```bash
python -m training.normalize_heic_dataset --input-root data/raw --originals-root data/raw/originals
```

The migration never removes HEIC/HEIF files or overwrites an existing JPEG. It requires POSIX descriptor-relative no-follow filesystem I/O and fails closed on platforms without it. Corrupt files are reported and must be reviewed before training.

### Group related images for splitting

The training splitter groups existing images by ear ID. For images imported by the Dataset page, it also recognizes the extractor's original names such as `IMG_1234_000001.jpg` in `data/raw/originals/` and keeps frames with the same video filename together. Keep the original filenames and archived originals. If different videos share a filename, they are conservatively treated as one group.

For other filenames, provide `data/raw/source_groups.csv` to identify related images. For example:

```csv
ear_id,source_group
ear1001,corn-video-a
ear1002,corn-video-a
ear1003,corn-video-b
```

Use the same group for all images of the same physical ear, including images from different videos when applicable. A CSV entry overrides automatic filename detection. Images without a recognized or explicit group are split by their dataset ID, so provide groups for related images before training. Source groups are assigned as units; split proportions are approximate when groups have different sizes. Review the cloud bundle's `manifest.json` before training. The historical fixed split rejects source groups that conflict with its fixed assignments.

### Per-ear defect detector annotations

The defect model uses one-ear images or crops with YOLO bounding-box labels. Multi-ear photos belong to the separate segmentation dataset; they need one polygon mask per visible ear instance. The segmenter expects the ear class at index 0. Keep images from the same source capture or video in one split to avoid near-duplicate leakage.

**Defect detector class order (fixed — matches `config.DEFECT_CLASSES`):**

```
0  corn_ear      3  discoloration
1  mold          4  deformity
2  insect_damage 5  missing_kernels
                       6  ear_decay
                       7  shriveled_kernels
```

`shriveled_kernels` is appended to preserve the meaning of existing class IDs
and detector outputs. Existing seven-class detector weights remain compatible
with their original classes, but the detector must be retrained with the
expanded dataset to predict the new class.

Annotation protocol:
- For each single-ear view/crop, include one `corn_ear` box (drives size/completeness).
- Box every visible defect, in **every view where it appears**, same class per physical spot.
- Deformity and extensive discoloration get ear-sized boxes — coverage % handles them.
- Box visibly dried or shriveled kernel regions as `shriveled_kernels`, using a tight box around the affected patch rather than the whole ear unless the defect truly spans the whole ear.
- Defect detector export: YOLO box format `class x y w h` (normalized), filename = image stem. This box format is not a segmentation label.

For the ear segmenter, export YOLO segmentation polygons instead: annotate every ear separately, including multiple ears in the same photo. Do not infer an ear mask from a `corn_ear` bounding box.

The Dataset page includes a local annotation desk. Click **Draw boxes** for an imported ear, choose a class, drag boxes over the processed image, and save each view. Existing YOLO labels can be edited in place; the tool requires a `corn_ear` box before saving. To replace an uploaded `.txt`, expand **Annotate**, choose **replace .txt**, and click **Save labels**.

The Dataset page edits defect detector boxes; use a segmentation annotation tool to create ear polygons for the separate multi-ear segmentation dataset.

```bash
data/raw/ear-segmentation/images/{train,val,test}/scene001_frame001.jpg ...
data/raw/ear-segmentation/labels/{train,val,test}/scene001_frame001.txt ...
data/raw/classifier/{white_corn,yellow_sweet_corn}/ear001_v1.jpg ...
data/raw/detector/images/ear001_v1.jpg ...
data/raw/detector/labels/ear001_v1.txt ...
```

Validate → split → train:

```bash
python -m training.validate_dataset
python -m training.make_dataset_split --seed 42
pip install -r requirements-ml.txt
python -m training.train_classifier --epochs 30
python -m training.train_detector --epochs 100
```

`training.train_detector` remains a YOLO11n box-detector training utility and writes
`data/weights/corn_yolov11n.pt`; it does not create the YOLO11s inference checkpoint
or the YOLO11s-seg ear segmenter. The current inference weights are loaded from the
paths listed above. Comparison runs do not change or populate `data/weights/`.

### Combined Colab experiment

Create the joint classifier-and-detector archive from the validated raw dataset:

```bash
python -m training.validate_dataset
python -m training.prepare_cloud_bundle \
  --output maisagip-cloud-joint-training-2026-10-08.zip
```

The bundle builds one shared train/validation/test assignment for both
tasks. When the complete historical yellow-corn set is present without source-group
assignments, it preserves the approved assignments for `ear001`–`ear015`. It assigns remaining source groups
within each variety using seed 42. The archive stores each
image once, plus detector labels, eight-class metadata, training and evaluation
scripts, and `CLOUD_README.md` with the Colab commands. A setup command in that
guide creates the classifier folders after extraction. It does not alter the
local prepared splits. The current snapshot has no `shriveled_kernels` (class 7)
or `mold` boxes, so a detector trained from it cannot be evaluated for those
classes yet.
The Colab classifier command uses batch size 4 and CUDA mixed precision to
fit the 448-pixel EfficientNetV2-S training run on a typical 15 GB GPU.

### YOLO comparison experiment

The comparison catalog is exactly:

| Family | Models | Training implementation |
| --- | --- | --- |
| YOLOv7 | `yolov7-tiny`, `yolov7`, `yolov7x` | Official YOLOv7 checkout, using its native `train.py` and `test.py` |
| YOLOv8/11 | `yolov8n`, `yolov8s`, `yolov8m`, `yolo11s` | Ultralytics |

Prepare the shared detector split and run all seven models with:

```bash
python -m training.validate_dataset
python -m training.make_dataset_split --seed 42
python -m training.yolo_comparison \
  --epochs 100 --batch 16 --imgsz 640 --seed 42 \
  --yolov7-root /path/to/yolov7
```

Images with the same recorded source group and existing views of one ear stay
together in train, validation, or test. Results and
comparison checkpoints are isolated under `data/comparisons/yolo/`. The runner may
regenerate the shared `data/detector/data.yaml`, but it does not modify the source
detector images or labels and never copies comparison checkpoints into production
`data/weights/`.

Use `--dry-run` to inspect every planned command without importing the heavy ML
packages or starting training:

```bash
python -m training.yolo_comparison \
  --seed 42 --yolov7-root /path/to/yolov7 --dry-run
```

To run only one model, use the comma-separated `--models` filter. Ultralytics-only
runs do not need a YOLOv7 checkout:

```bash
python -m training.yolo_comparison \
  --models yolo11s --epochs 100 --batch 16 --imgsz 640 --seed 42
```

For YOLOv7, `--yolov7-python /path/to/yolov7-venv/bin/python` selects the Python
environment for the native scripts, and `--yolov7-weights-dir /path/to/weights`
selects local files such as `yolov7x.pt` instead of relying on the native download.
The official YOLOv7 `train.py` does not accept `--seed`. The runner records the
requested seed and `PYTHONHASHSEED` in run metadata, warns that YOLOv7's internal
seed remains hardcoded, and treats those results as exploratory rather than claiming
identical internal seeding across all models.

The dataset remains small relative to the protocol targets. Treat comparison
results as exploratory and revisit conclusions after collecting substantially
more ears and annotations for each defect class.

## Ground truth & eval

Per-ear ground truth CSV at `data/raw/ground_truth.csv`:

```
ear_id,variety,coverage,mold_count,insect_count,missing_count,other_count,grade
ear001,yellow_sweet_corn,0.03,1,0,0,0,Class I
```

```bash
python -m eval.eval_merge            # model coverage/grade vs. human CSV
python -m eval.eval_classifier       # classifier accuracy/precision/recall/F1
python -m eval.eval_detector         # mAP@0.5, mAP@0.5:0.95, IoU, latency
```

## Tests

```bash
python -m pytest backend/tests -v
```

Covers the merge truth table (dedup across views, coverage, whole-ear defects, tie-breaks), coverage grades, per-ear leak-free splitting, dataset validation, and the multi-view API end-to-end.

## Scope

RGB images only; externally visible traits only (no moisture, sweetness, aflatoxin, etc.). Inspection assists post-harvest grading decisions and does not replace official PNS grading by authorized agencies.

## Native Android app

The `android/` module is a standalone Kotlin app. Inspection, model inference, and harvest history run on the device without a server or internet connection. The FastAPI service and Python workflows above remain available for web use, training, and evaluation.

Build prerequisites: JDK 17, Android SDK Platform 37.0, and Android Build Tools 36.0.0. Model export also needs the packages in `requirements-ml.txt` and these checkpoints in `data/weights/` (they are not stored in Git): `best.pt`, `efficientnetv2_s_corn.pt`, and `yolo11s_colab_best_2026-10-08.pt`.

Export the three local ONNX assets, then build the app:

```bash
python -m training.export_android_models \
  --weights-dir data/weights \
  --output-dir android/app/src/main/assets/models
cd android
./gradlew :app:assembleDebug
./gradlew :app:bundleDebug
```

Run source checks without exported model assets:

```bash
bash android/gradlew -p android compileDebugKotlin testDebugUnitTest lintDebug
```

Gradle verifies model presence and SHA-256 checksums when packaging assets. The generated ONNX files are ignored by Git. The debug APK is at `android/app/build/outputs/apk/debug/app-debug.apk`; the Android App Bundle is at `android/app/build/outputs/bundle/debug/app-debug.aab`.

The FP32 models total about 152 MiB. Package sizes must be measured after exporting the assets and building with the current dependencies. The APK includes native libraries for all supported CPU architectures. Device-specific download size and inspection speed need an Android device to measure.

The Android batch view currently supports a single photo of multiple visible ears without husks. It stores a reduced-resolution batch preview and per-ear positions for new inspections; earlier results remain readable without an overlay. Multiple selected photos still represent views of one ear. A low-confidence detection or an ear touching the image boundary is marked for review rather than given a final grade.

Intact-husk screening is not enabled: the existing model manifest does not establish a validated husk-defect detector or validated external rejection criteria. Supporting this mode requires labeled images of husked ears and external indicators, independent evaluation across devices and lighting, and agreed criteria for manual review and rejection. Blur, lighting, overlap, and occlusion detection also require validated quality checks; absence of a detected defect does not establish its absence. Archived harvests currently retain summary counts only, so historical batch images and individual results are not available after starting a new harvest.
