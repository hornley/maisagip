import argparse
import csv
import hashlib
import os
import random
import re
import shutil
import stat
from pathlib import Path

from backend.app import config

RATIOS = {"train": 0.8, "val": 0.1, "test": 0.1}

_EAR_SUFFIX = re.compile(r"_v\d+$")
_EXTRACTED_FRAME = re.compile(r"^(.+)_\d{6}$")
_SPLITS = ("train", "val", "test")
COLAB_FIXED_DETECTOR_SPLITS = {
    "ear001": "val",
    "ear002": "test",
    "ear003": "train",
    "ear004": "train",
    "ear005": "train",
    "ear006": "train",
    "ear007": "train",
    "ear008": "train",
    "ear009": "train",
    "ear010": "train",
    "ear011": "test",
    "ear012": "train",
    "ear013": "val",
    "ear014": "train",
    "ear015": "test",
}
_AMBIGUOUS_OUT_ROOT_SUFFIXES = {
    ("classifier", split) for split in _SPLITS
} | {
    ("detector", branch, split)
    for branch in ("images", "labels")
    for split in _SPLITS
} | {
    (branch, split)
    for branch in ("images", "labels")
    for split in _SPLITS
}


def ear_id(path: Path):
    return _EAR_SUFFIX.sub("", path.stem)


def source_groups(originals_root, ears):
    originals_root = Path(originals_root)
    groups = {}
    mapping_path = originals_root.parent / "source_groups.csv"
    if mapping_path.is_symlink():
        raise ValueError(f"Source group file must not be a symlink: {mapping_path}")
    if mapping_path.exists():
        with mapping_path.open(encoding="utf-8-sig", newline="") as handle:
            reader = csv.DictReader(handle)
            if not reader.fieldnames or not {"ear_id", "source_group"}.issubset(reader.fieldnames):
                raise ValueError(f"{mapping_path} must contain ear_id and source_group columns")
            for row in reader:
                ear = (row.get("ear_id") or "").strip().lower()
                group = (row.get("source_group") or "").strip()
                if not ear or not group or ear in groups:
                    raise ValueError(f"Invalid or duplicate source group in {mapping_path}")
                groups[ear] = f"source:{group.casefold()}"
    for ear in ears:
        if ear in groups:
            continue
        directory = originals_root / ear
        if directory.is_symlink():
            raise ValueError(f"Source archive must not be a symlink: {directory}")
        if not directory.is_dir():
            continue
        matches = {
            match.group(1).casefold()
            for path in directory.iterdir()
            if not path.is_symlink() and path.is_file() and (match := _EXTRACTED_FRAME.fullmatch(path.stem))
        }
        if len(matches) > 1:
            raise ValueError(f"Ambiguous source videos for {ear}; specify source_groups.csv")
        if matches:
            groups[ear] = f"source:{next(iter(matches))}"
    return {ear: groups.get(ear, f"ear:{ear}") for ear in ears}


def group_by_ear(files, source_map=None):
    groups = {}
    for f in files:
        ear = ear_id(f)
        groups.setdefault((source_map or {}).get(ear, f"ear:{ear}"), []).append(f)
    return list(groups.values())


def _split_groups(groups, seed):
    random.seed(seed)
    random.shuffle(groups)
    n = len(groups)
    if n == 0:
        return {"train": [], "val": [], "test": []}
    t1 = int(n * RATIOS["train"])
    t2 = int(n * (RATIOS["train"] + RATIOS["val"]))
    return {"train": groups[:t1], "val": groups[t1:t2], "test": groups[t2:]}


def _split_source_groups(files, seed, source_map):
    grouped = group_by_ear(files, source_map)
    ordinary = [group for group in grouped if source_map[ear_id(group[0])].startswith("ear:")]
    splits = _split_groups(ordinary, seed)
    for group in grouped:
        key = source_map[ear_id(group[0])]
        if key.startswith("ear:"):
            continue
        digest = hashlib.sha256(f"{seed}:{key}".encode()).digest()
        value = int.from_bytes(digest[:8], "big") / 2**64
        split = "train" if value < RATIOS["train"] else "val" if value < 0.9 else "test"
        splits[split].append(group)
    return splits


def _preflight_out_root(out_root):
    """Return an absolute output path after checking every existing component."""
    out_root = Path(out_root)
    if not out_root.is_absolute():
        out_root = Path.cwd() / out_root

    current = Path(out_root.anchor)
    parts = out_root.parts[1:]
    missing_component = False
    for index, part in enumerate(parts):
        if part == ".":
            continue
        if part == "..":
            current = current.parent
            continue

        current /= part
        try:
            mode = current.lstat().st_mode
        except FileNotFoundError:
            missing_component = True
            break
        except NotADirectoryError as exc:
            raise ValueError(
                f"Split output path contains a non-directory ancestor: {current}"
            ) from exc

        if stat.S_ISLNK(mode):
            raise ValueError(f"Split output path contains a symlink: {current}")
        if index < len(parts) - 1 and not stat.S_ISDIR(mode):
            raise ValueError(
                f"Split output path contains a non-directory ancestor: {current}"
            )

    if not missing_component:
        out_root = Path(os.path.abspath(out_root))
    if out_root.exists() and not out_root.is_dir():
        raise ValueError(f"Split output root is not a directory: {out_root}")
    return out_root


def _clear_split_dirs(out_root, *relative_directories):
    """Clear generated split directories after validating the full cleanup set."""
    out_root = _preflight_out_root(out_root)
    if any(
        tuple(out_root.parts[-len(suffix) :]) == suffix
        for suffix in _AMBIGUOUS_OUT_ROOT_SUFFIXES
    ):
        raise ValueError(f"Ambiguous split output root: {out_root}")
    if out_root.exists() and not out_root.is_dir():
        raise ValueError(f"Split output root is not a directory: {out_root}")

    directories = []
    for relative_directory in relative_directories:
        relative_directory = Path(relative_directory)
        if (
            not relative_directory.parts
            or relative_directory.is_absolute()
            or ".." in relative_directory.parts
        ):
            raise ValueError(f"Invalid split cleanup target: {relative_directory}")

        directory = out_root / relative_directory
        if directory == out_root:
            raise ValueError(f"Split cleanup target is the output root: {directory}")
        try:
            directory.relative_to(out_root)
        except ValueError as exc:
            raise ValueError(
                f"Split cleanup target is outside output root: {directory}"
            ) from exc

        for parent in directory.parents:
            if parent == out_root:
                break
            if parent.is_symlink():
                raise ValueError(f"Split cleanup path contains a symlink: {parent}")
            if parent.exists() and not parent.is_dir():
                raise ValueError(f"Split cleanup path is not a directory: {parent}")

        if directory.is_symlink():
            raise ValueError(f"Refusing to remove symlink split target: {directory}")
        if directory.exists() and not directory.is_dir():
            raise ValueError(f"Refusing to remove non-directory split target: {directory}")

        resolved_directory = directory.resolve()
        try:
            resolved_directory.relative_to(out_root)
        except ValueError as exc:
            raise ValueError(f"Split cleanup target escapes output root: {directory}") from exc
        directories.append(directory)

    for directory in directories:
        if directory.exists():
            shutil.rmtree(directory)


def split_classifier(raw_root, out_root, seed):
    counts = {}
    raw_root = Path(raw_root)
    out_root = Path(out_root)
    files_by_variety = {
        directory: sorted(path for path in directory.iterdir() if path.suffix.lower() in {".jpg", ".jpeg", ".png"})
        for directory in sorted(raw_root.iterdir()) if directory.is_dir()
    }
    ears = {ear_id(path) for files in files_by_variety.values() for path in files}
    source_map = source_groups(raw_root.parent / "originals", ears)
    _clear_split_dirs(
        out_root, *(Path("classifier") / split for split in _SPLITS)
    )
    for variety_dir, files in files_by_variety.items():
        if not files:
            continue
        splits = _split_source_groups(files, seed, source_map)
        per_split = {}
        for split, groups in splits.items():
            dest = out_root / "classifier" / split / variety_dir.name
            dest.mkdir(parents=True, exist_ok=True)
            total = 0
            for group in groups:
                for src in group:
                    shutil.copy2(src, dest / src.name)
                    total += 1
            per_split[split] = total
        counts[variety_dir.name] = per_split
    return counts


def split_detector(raw_images, raw_labels, out_root, seed):
    out_root = Path(out_root)
    imgs = sorted(
        p
        for p in Path(raw_images).iterdir()
        if p.suffix.lower() in {".jpg", ".jpeg", ".png"}
    )
    source_map = source_groups(Path(raw_images).parent.parent / "originals", {ear_id(path) for path in imgs})
    splits = _split_source_groups(imgs, seed, source_map)
    _clear_split_dirs(
        out_root,
        *(Path("images") / split for split in _SPLITS),
        *(Path("labels") / split for split in _SPLITS),
    )
    if not imgs:
        return {}
    counts = {}
    for split, groups in splits.items():
        img_out = out_root / "images" / split
        lbl_out = out_root / "labels" / split
        img_out.mkdir(parents=True, exist_ok=True)
        lbl_out.mkdir(parents=True, exist_ok=True)
        total = 0
        for group in groups:
            for img in group:
                shutil.copy2(img, img_out / img.name)
                label = Path(raw_labels) / f"{img.stem}.txt"
                if label.exists():
                    shutil.copy2(label, lbl_out / label.name)
                total += 1
        counts[split] = total
    return counts


def split_detector_fixed(raw_images, raw_labels, out_root, seed=42):
    """Create the approved fixed-plus-seeded detector split for Colab.

    Ears 1 through 15 use ``COLAB_FIXED_DETECTOR_SPLITS``. Every other ear is
    assigned with the existing seeded 80/10/10 group split, keeping all of its
    views together. Unlike the generic splitter, this profile requires every
    image to have a same-stem YOLO label because it is intended for a complete
    cloud-training bundle.
    """
    out_root = Path(out_root)
    images = sorted(
        path
        for path in Path(raw_images).iterdir()
        if path.suffix.lower() in {".jpg", ".jpeg", ".png"}
    )
    if not images:
        raise ValueError(f"No detector images found in {raw_images}")

    groups = {}
    for image in images:
        groups.setdefault(ear_id(image), []).append(image)

    source_map = source_groups(Path(raw_images).parent.parent / "originals", set(groups))
    source_members = {}
    for ear, source in source_map.items():
        source_members.setdefault(source, []).append(ear)

    missing_fixed = sorted(set(COLAB_FIXED_DETECTOR_SPLITS) - set(groups))
    if missing_fixed:
        missing_text = ", ".join(missing_fixed)
        raise ValueError(
            "Fixed detector split is missing required source ears: "
            f"{missing_text}"
        )

    labels_root = Path(raw_labels)
    missing_labels = sorted(
        image.stem
        for image in images
        if not (labels_root / f"{image.stem}.txt").is_file()
    )
    if missing_labels:
        missing_text = ", ".join(missing_labels)
        raise ValueError(
            "Fixed detector split is missing labels for image stems: "
            f"{missing_text}"
        )

    assignments = dict(COLAB_FIXED_DETECTOR_SPLITS)
    for source, ears in source_members.items():
        fixed_splits = {assignments[ear] for ear in ears if ear in assignments}
        if len(fixed_splits) > 1:
            raise ValueError(f"Source group {source} conflicts with fixed split assignments")
        if fixed_splits:
            assignments.update({ear: next(iter(fixed_splits)) for ear in ears})
    remaining_images = [image for image in images if ear_id(image) not in assignments]
    for split, split_groups in _split_source_groups(remaining_images, seed, source_map).items():
        for group in split_groups:
            assignments.update({ear_id(image): split for image in group})

    missing_assignments = sorted(set(groups) - set(assignments))
    if missing_assignments:
        missing_text = ", ".join(missing_assignments)
        raise ValueError(
            "Fixed detector split could not assign source ears: " f"{missing_text}"
        )

    _clear_split_dirs(
        out_root,
        *(Path("images") / split for split in _SPLITS),
        *(Path("labels") / split for split in _SPLITS),
    )
    counts = {split: 0 for split in _SPLITS}
    for split in _SPLITS:
        (out_root / "images" / split).mkdir(parents=True, exist_ok=True)
        (out_root / "labels" / split).mkdir(parents=True, exist_ok=True)

    for ear in sorted(groups):
        split = assignments[ear]
        image_destination = out_root / "images" / split
        label_destination = out_root / "labels" / split
        for image in groups[ear]:
            shutil.copy2(image, image_destination / image.name)
            label = labels_root / f"{image.stem}.txt"
            shutil.copy2(label, label_destination / label.name)
            counts[split] += 1
    return counts


def detector_split_summary(root):
    """Return sorted ear IDs present in each generated detector split."""
    root = Path(root)
    return {
        split: sorted(
            {
                ear_id(path)
                for path in (root / "images" / split).iterdir()
                if path.is_file()
                and path.suffix.lower() in {".jpg", ".jpeg", ".png"}
            }
        )
        for split in _SPLITS
    }


def main():
    parser = argparse.ArgumentParser(
        description="Create leak-free per-ear train/val/test splits for Maisagip."
    )
    parser.add_argument("--classifier-raw", default="data/raw/classifier")
    parser.add_argument("--detector-images", default="data/raw/detector/images")
    parser.add_argument("--detector-labels", default="data/raw/detector/labels")
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument(
        "--detector-split-profile",
        choices=("random", "colab-fixed"),
        default="random",
        help="Detector split policy; colab-fixed preserves the approved ear IDs.",
    )
    args = parser.parse_args()

    cls_counts = split_classifier(args.classifier_raw, config.DATA_DIR, args.seed)
    det_counts = {}
    if Path(args.detector_images).exists():
        if args.detector_split_profile == "colab-fixed":
            det_counts = split_detector_fixed(
                args.detector_images,
                args.detector_labels,
                config.DATA_DIR / "detector",
                args.seed,
            )
        else:
            det_counts = split_detector(
                args.detector_images,
                args.detector_labels,
                config.DATA_DIR / "detector",
                args.seed,
            )

    print("Classifier split (images per variety):", cls_counts)
    print("Detector split (images):", det_counts)
    if det_counts and args.detector_split_profile == "colab-fixed":
        print("Detector split (ears):", detector_split_summary(config.DATA_DIR / "detector"))


if __name__ == "__main__":
    main()
