#!/usr/bin/env python3
"""
collect_media.py

Download sample media into a local folder structure for seeding the app.

Usage:
  python collect_media.py --videos 100 --shorts 100 --images 100 --out ../storage_seed

Notes:
- Uses publicly-available sample assets (Blender Foundation clips and picsum.photos).
- Downloads may be large; adjust counts for bandwidth.
"""
from __future__ import annotations

import argparse
import csv
import json
import os
import sys
import time
from pathlib import Path
from urllib.request import urlopen, Request


LONG_VIDEO_SOURCES = [
    # Big Buck Bunny (Blender Foundation) - permissively licensed sample
    "https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_1mb.mp4",
    "https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_5mb.mp4",
    "https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_10mb.mp4",
]

SHORT_VIDEO_SOURCES = [
    "https://download.sample-videos.com/video123/mp4/240/big_buck_bunny_240p_1mb.mp4",
    "https://download.sample-videos.com/video123/mp4/240/big_buck_bunny_240p_2mb.mp4",
]


def safe_mkdir(path: Path) -> None:
    path.mkdir(parents=True, exist_ok=True)


def download(url: str, dest: Path, retries: int = 3, timeout: int = 30) -> dict:
    dest_parent = dest.parent
    safe_mkdir(dest_parent)
    headers = {"User-Agent": "anvorax-media-collector/1.0"}
    for attempt in range(1, retries + 1):
        try:
            req = Request(url, headers=headers)
            with urlopen(req, timeout=timeout) as resp, open(dest, "wb") as out:
                out.write(resp.read())
            return {
                "path": str(dest),
                "url": url,
                "size": dest.stat().st_size,
            }
        except Exception as ex:
            print(f"Download failed (attempt {attempt}/{retries}): {url} -> {ex}")
            time.sleep(1)
    raise RuntimeError(f"Failed to download {url} after {retries} attempts")


def generate_image_url(seed: int, w: int = 1280, h: int = 720) -> str:
    # picsum.photos provides placeholder images suitable for demos
    return f"https://picsum.photos/seed/{seed}/{w}/{h}"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--videos", type=int, default=10, help="Number of long videos to download")
    parser.add_argument("--shorts", type=int, default=10, help="Number of short videos to download")
    parser.add_argument("--images", type=int, default=20, help="Number of images to download")
    parser.add_argument("--out", default="./storage_seed", help="Output directory")
    parser.add_argument("--csv", default="manifest.csv", help="Write CSV manifest filename")
    args = parser.parse_args(argv)

    out = Path(args.out).resolve()
    vids_dir = out / "videos"
    shorts_dir = out / "shorts"
    images_dir = out / "images"

    safe_mkdir(vids_dir)
    safe_mkdir(shorts_dir)
    safe_mkdir(images_dir)

    manifest = []

    # Download long videos by cycling through available sources
    for i in range(args.videos):
        src = LONG_VIDEO_SOURCES[i % len(LONG_VIDEO_SOURCES)]
        filename = f"video_{i+1:03d}.mp4"
        dest = vids_dir / filename
        print(f"Downloading long video {i+1}/{args.videos} -> {dest}")
        info = download(src, dest)
        manifest.append({"kind": "video", "file": str(dest), **info})

    # Download shorts
    for i in range(args.shorts):
        src = SHORT_VIDEO_SOURCES[i % len(SHORT_VIDEO_SOURCES)]
        filename = f"short_{i+1:03d}.mp4"
        dest = shorts_dir / filename
        print(f"Downloading short {i+1}/{args.shorts} -> {dest}")
        info = download(src, dest)
        manifest.append({"kind": "short", "file": str(dest), **info})

    # Download images using picsum.photos seeded URLs
    for i in range(args.images):
        seed = i + 1
        src = generate_image_url(seed)
        filename = f"image_{i+1:03d}.jpg"
        dest = images_dir / filename
        print(f"Downloading image {i+1}/{args.images} -> {dest}")
        info = download(src, dest)
        manifest.append({"kind": "image", "file": str(dest), **info})

    # Write CSV and JSON manifests
    csv_path = out / args.csv
    json_path = out / "manifest.json"
    with open(csv_path, "w", newline='', encoding="utf-8") as cf:
        writer = csv.DictWriter(cf, fieldnames=["kind", "file", "url", "size"])
        writer.writeheader()
        for row in manifest:
            writer.writerow({k: row.get(k, "") for k in writer.fieldnames})

    with open(json_path, "w", encoding="utf-8") as jf:
        json.dump(manifest, jf, indent=2)

    print(f"Done. Files saved under {out}. Manifest: {csv_path}, {json_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
