import argparse
import math
import shutil
import subprocess
import sys
import tempfile
import uuid
from pathlib import Path


def parse_args():
    parser = argparse.ArgumentParser(
        description="Extract JPEG frames from every MOV file under an input folder.",
        epilog="Requires ffmpeg. Each video is written to its own folder under the output directory.",
    )
    parser.add_argument("input_dir", type=Path, help="Folder to scan recursively for .mov files")
    parser.add_argument(
        "--output-dir",
        type=Path,
        help="Destination folder; defaults to a sibling folder named <input>_frames",
    )
    parser.add_argument(
        "--fps",
        type=float,
        default=1.0,
        help="Frames to extract per second (default: 1)",
    )
    parser.add_argument(
        "--overwrite",
        action="store_true",
        help="Replace existing output folders for videos being extracted",
    )
    parser.add_argument(
        "--software-decode",
        action="store_true",
        help="Disable automatic Apple VideoToolbox decoding on macOS",
    )
    return parser.parse_args()


def destination_for(video_path, input_root, output_root):
    relative_parent = video_path.parent.relative_to(input_root)
    return output_root / relative_parent / video_path.stem


def install_output(staging_dir, output_dir):
    backup_dir = None
    if output_dir.is_symlink():
        raise OSError(f"Output path is a symbolic link: {output_dir}")
    if output_dir.exists():
        backup_dir = output_dir.with_name(f".{output_dir.name}.backup-{uuid.uuid4().hex}")
        output_dir.rename(backup_dir)
    try:
        staging_dir.rename(output_dir)
    except OSError:
        if backup_dir is not None and backup_dir.exists():
            backup_dir.rename(output_dir)
        raise
    if backup_dir is not None:
        if backup_dir.is_dir():
            shutil.rmtree(backup_dir)
        else:
            backup_dir.unlink()


def hardware_acceleration_args(ffmpeg_path, software_decode):
    if software_decode or sys.platform != "darwin":
        return []
    result = subprocess.run(
        [ffmpeg_path, "-hide_banner", "-hwaccels"],
        capture_output=True,
        text=True,
        check=False,
    )
    if result.returncode == 0 and "videotoolbox" in result.stdout.split():
        return ["-hwaccel", "videotoolbox"]
    return []


def extract_video(ffmpeg_path, acceleration_args, video_path, output_dir, fps, overwrite):
    if output_dir.is_symlink():
        return "error", 0, f"Output path is a symbolic link: {output_dir}"
    if output_dir.exists():
        if not output_dir.is_dir():
            return "error", 0, f"Output path is not a folder: {output_dir}"
        if any(output_dir.iterdir()) and not overwrite:
            return "skipped", 0, "output already exists; use --overwrite to replace it"
    output_dir.parent.mkdir(parents=True, exist_ok=True)
    staging_dir = Path(tempfile.mkdtemp(prefix=f".{output_dir.name}.tmp-", dir=output_dir.parent))
    try:
        output_pattern = staging_dir / f"{video_path.stem}_%06d.jpg"
        command = [
            ffmpeg_path,
            "-hide_banner",
            "-loglevel",
            "error",
            "-nostdin",
            "-y",
            *acceleration_args,
            "-i",
            str(video_path),
            "-map",
            "0:v:0",
            "-vf",
            f"fps={fps:g}",
            "-q:v",
            "2",
            "-start_number",
            "1",
            str(output_pattern),
        ]
        result = subprocess.run(command, capture_output=True, text=True, check=False)
        frames = list(staging_dir.glob("*.jpg"))
        if result.returncode != 0:
            detail = result.stderr.strip().splitlines()
            message = detail[-1] if detail else f"ffmpeg exited with status {result.returncode}"
            return "error", len(frames), message
        if not frames:
            return "error", 0, "ffmpeg produced no frames"
        install_output(staging_dir, output_dir)
        return "complete", len(frames), ""
    except OSError as exc:
        return "error", 0, str(exc)
    finally:
        if staging_dir.exists():
            shutil.rmtree(staging_dir, ignore_errors=True)


def main():
    args = parse_args()
    if not math.isfinite(args.fps) or args.fps <= 0:
        print("--fps must be a finite number greater than zero.", file=sys.stderr)
        return 2
    ffmpeg_path = shutil.which("ffmpeg")
    if ffmpeg_path is None:
        print("ffmpeg was not found. Install ffmpeg and try again.", file=sys.stderr)
        return 2
    try:
        input_root = args.input_dir.expanduser().resolve(strict=True)
    except OSError as exc:
        print(f"Could not open input folder: {exc}", file=sys.stderr)
        return 2
    if not input_root.is_dir():
        print(f"Input path is not a folder: {input_root}", file=sys.stderr)
        return 2
    if args.output_dir is None:
        output_root = input_root.parent / f"{input_root.name}_frames"
    else:
        output_root = args.output_dir.expanduser().resolve()
    if output_root == input_root or input_root in output_root.parents:
        print("Output folder must be outside the input folder.", file=sys.stderr)
        return 2
    videos = sorted(
        (path for path in input_root.rglob("*") if path.is_file() and path.suffix.lower() == ".mov"),
        key=lambda path: str(path).casefold(),
    )
    if not videos:
        print(f"No .mov files found under {input_root}.")
        return 0
    destinations = {}
    for video_path in videos:
        output_dir = destination_for(video_path, input_root, output_root)
        key = str(output_dir).casefold()
        if key in destinations:
            print(
                f"Videos would share an output folder: {destinations[key]} and {video_path}",
                file=sys.stderr,
            )
            return 2
        destinations[key] = video_path
    try:
        output_root.mkdir(parents=True, exist_ok=True)
    except OSError as exc:
        print(f"Could not create output folder: {exc}", file=sys.stderr)
        return 2
    acceleration_args = hardware_acceleration_args(ffmpeg_path, args.software_decode)
    acceleration_name = "VideoToolbox" if acceleration_args else "off"
    print(
        f"Videos: {len(videos)} · FPS: {args.fps:g} · Hardware decode: {acceleration_name} · Output: {output_root}",
        flush=True,
    )
    complete = 0
    skipped = 0
    failed = 0
    total_frames = 0
    try:
        for index, video_path in enumerate(videos, start=1):
            output_dir = destination_for(video_path, input_root, output_root)
            status, frame_count, detail = extract_video(
                ffmpeg_path,
                acceleration_args,
                video_path,
                output_dir,
                args.fps,
                args.overwrite,
            )
            total_frames += frame_count
            if status == "complete":
                complete += 1
                print(f"[{index}/{len(videos)}] {video_path.name}: {frame_count} frames", flush=True)
            elif status == "skipped":
                skipped += 1
                print(f"[{index}/{len(videos)}] {video_path.name}: skipped ({detail})", flush=True)
            else:
                failed += 1
                print(f"[{index}/{len(videos)}] {video_path.name}: failed ({detail})", file=sys.stderr, flush=True)
    except KeyboardInterrupt:
        print("Extraction interrupted; completed video folders were kept.", file=sys.stderr)
        return 130
    print(
        f"Finished: {complete} videos extracted, {skipped} skipped, {failed} failed, "
        f"{total_frames} frames written."
    )
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
