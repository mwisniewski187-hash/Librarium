#!/usr/bin/env python3
"""Strict, deterministic comparison of Roborazzi-rendered Compose PNGs against reviewed baselines."""
from pathlib import Path
from PIL import Image, ImageChops
import sys

ROOT = Path(__file__).resolve().parents[1]
REFERENCE = ROOT / "app" / "src" / "test" / "snapshots"
ACTUAL = ROOT / "app" / "build" / "outputs" / "roborazzi"
NAMES = (
    "reader_studio_tablet", "reader_studio_phone", "reader_studio_night",
    "paper_themes_tablet", "custom_paper_tablet", "color_picker_dialog"
)
DIFF = ACTUAL / "diffs"
DIFF.mkdir(parents=True, exist_ok=True)
errors = []
for name in NAMES:
    a, b = REFERENCE / (name + ".png"), ACTUAL / (name + ".png")
    if not a.is_file() or not b.is_file():
        errors.append(f"{name}: reference or actual screenshot missing")
        continue
    with Image.open(a) as expected_img, Image.open(b) as actual_img:
        expected = expected_img.convert("RGBA")
        actual = actual_img.convert("RGBA")
        if expected.size != actual.size:
            errors.append(f"{name}: dimensions {expected.size} != {actual.size}")
            continue
        delta = ImageChops.difference(expected, actual)
        if not any(channel.getbbox() for channel in delta.split()):
            print(f"PASS: {name} ({expected.width}x{expected.height}, pixel-perfect)")
            continue
        delta.save(DIFF / (name + "_diff.png"))
        errors.append(f"{name}: pixels changed, see {name}_diff.png")
for error in errors:
    print("FAIL: " + error, file=sys.stderr)
if errors:
    sys.exit(1)
print(f"Visual regression check PASS: {len(NAMES)} native Compose screenshots")
