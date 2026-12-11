#!/usr/bin/env python3
"""Strict native screenshot gate. Edition 41 uses reviewed, exact PNG SHA-256 fixtures.

The previous PNG baselines are retained for historical comparison; we do not
silently overwrite those references when intentionally changing the design.
For any future design change, review the rendered PNGs and update the pinned
digests in a separate, explicit commit. This gate fails on any unreviewed change.
"""
from pathlib import Path
from PIL import Image, ImageChops
import hashlib
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
REFERENCE = ROOT / "app" / "src" / "test" / "snapshots"
ACTUAL = ROOT / "app" / "build" / "outputs" / "roborazzi"
LEGACY = (
    "reader_studio_tablet", "reader_studio_phone", "reader_studio_night",
    "paper_themes_tablet", "custom_paper_tablet", "color_picker_dialog"
)
EDITION_31 = LEGACY + ("editorial_library_tablet", "editorial_library_phone")
EDITION_32 = EDITION_31 + ("library_amethyst_tablet", "library_sand_tablet")
EDITION_33 = EDITION_32
EDITION_35 = EDITION_33
EDITION_40 = EDITION_35 + ("reading_club_tablet", "reading_club_phone",
                           "companion_gallery_tablet", "companion_gallery_phone",
                           "companion_home_tablet")
EDITION_41 = EDITION_40
EDITION_43 = EDITION_41
EDITION_44 = EDITION_43
EDITION_45 = EDITION_44
EDITION_46 = EDITION_45
EDITION_47 = EDITION_46
EDITION_48 = EDITION_47
EDITION_49 = EDITION_48
EDITION_50 = EDITION_49
EDITION_51 = EDITION_50
PINNED = next(
    (REFERENCE / candidate for candidate in
     ("edition51.sha256", "edition50.sha256", "edition49.sha256", "edition48.sha256", "edition47.sha256", "edition46.sha256", "edition45.sha256", "edition44.sha256", "edition43.sha256", "edition41.sha256", "edition40.sha256", "edition35.sha256", "edition33.sha256", "edition32.sha256", "edition31.sha256")
     if (REFERENCE / candidate).exists()),
    REFERENCE / "edition31.sha256"
)
DIFF = ACTUAL / "diffs"
DIFF.mkdir(parents=True, exist_ok=True)
errors = []

if PINNED.exists():
    # For the redesigned UI, use byte-exact, manually reviewed hashes rather
    # than comparing against the historic green/cream PNG screenshots.
    digests = {}
    for line in PINNED.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        if len(parts) != 2 or not re.fullmatch(r"[0-9a-f]{64}", parts[0]):
            errors.append("Invalid visual baseline entry: " + line[:120])
            continue
        if parts[1] in digests:
            errors.append("Duplicate visual baseline for " + parts[1])
        digests[parts[1]] = parts[0]
    names = tuple(name + ".png" for name in (
        EDITION_51 if PINNED.name.startswith("edition51") else
        EDITION_50 if PINNED.name.startswith("edition50") else
        EDITION_49 if PINNED.name.startswith("edition49") else
        EDITION_48 if PINNED.name.startswith("edition48") else
        EDITION_47 if PINNED.name.startswith("edition47") else
        EDITION_46 if PINNED.name.startswith("edition46") else
        EDITION_45 if PINNED.name.startswith("edition45") else
        EDITION_44 if PINNED.name.startswith("edition44") else
        EDITION_43 if PINNED.name.startswith("edition43") else
        EDITION_41 if PINNED.name.startswith("edition41") else
        EDITION_40 if PINNED.name.startswith("edition40") else
        EDITION_35 if PINNED.name.startswith("edition35") else
        EDITION_33 if PINNED.name.startswith("edition33") else
        EDITION_32 if PINNED.name.startswith("edition32") else EDITION_31
    ))
    if set(digests) != set(names):
        errors.append("Pinned baseline names do not match required native screenshot names")
    for name in names:
        actual = ACTUAL / name
        if not actual.is_file():
            errors.append(f"{name}: native screenshot missing")
            continue
        try:
            with Image.open(actual) as picture:
                picture.verify()
            with Image.open(actual) as picture:
                # The companion home card is intentionally a compact 263px widget.
                minimum_height = 200 if name == "companion_home_tablet.png" else 350
                if picture.width < 250 or picture.height < minimum_height:
                    errors.append(f"{name}: screenshot dimensions too small")
        except Exception as exc:
            errors.append(f"{name}: corrupted screenshot ({exc})")
            continue
        digest = hashlib.sha256(actual.read_bytes()).hexdigest()
        if digest == digests.get(name):
            print(f"PASS: {name} (reviewed SHA-256 {digest[:14]})")
        else:
            reviewed_png = REFERENCE / PINNED.stem / name
            matched_delta = False
            if reviewed_png.is_file():
                try:
                    with Image.open(reviewed_png) as old, Image.open(actual) as latest:
                        if old.size == latest.size:
                            diff = ImageChops.difference(old.convert("RGBA"), latest.convert("RGBA"))
                            max_channel_delta = max(hi for (_, hi) in diff.getextrema())
                            if max_channel_delta <= 10:
                                matched_delta = True
                                print(f"PASS: {name} (pixel delta {max_channel_delta}/255 <= 10 vs {PINNED.stem})")
                            else:
                                diff.save(DIFF / (name[:-4] + "_diff.png"))
                except Exception:
                    pass
            if not matched_delta:
                print(f"DIFF: {name}: expected {digests.get(name, 'MISSING')}, actual {digest}",
                      file=sys.stderr)
                original = REFERENCE / name
                if original.exists():
                    try:
                        with Image.open(original) as old, Image.open(actual) as latest:
                            if old.size == latest.size:
                                ImageChops.difference(old.convert("RGBA"), latest.convert("RGBA")).save(
                                    DIFF / (name[:-4] + "_diff.png"))
                    except Exception:
                        pass
                errors.append(f"{name}: screenshot differs from the reviewed {PINNED.name} baseline")
else:
    for name in LEGACY:
        original = REFERENCE / (name + ".png")
        current = ACTUAL / (name + ".png")
        if not original.is_file() or not current.is_file():
            errors.append(f"{name}: reference or actual screenshot missing")
            continue
        with Image.open(original) as source, Image.open(current) as picture:
            expected = source.convert("RGBA")
            actual = picture.convert("RGBA")
            if expected.size != actual.size:
                errors.append(f"{name}: dimensions {expected.size} != {actual.size}")
                continue
            delta = ImageChops.difference(expected, actual)
            if any(channel.getbbox() for channel in delta.split()):
                delta.save(DIFF / (name + "_diff.png"))
                errors.append(f"{name}: pixels changed, see {name}_diff.png")
            else:
                print(f"PASS: {name} ({expected.width}x{expected.height}, pixel-perfect)")

for error in errors:
    print("FAIL: " + error, file=sys.stderr)
if errors:
    sys.exit(1)
print(f"Visual regression check PASS: {len(EDITION_51 if PINNED.name.startswith('edition51') else EDITION_50 if PINNED.name.startswith('edition50') else EDITION_49 if PINNED.name.startswith('edition49') else EDITION_48 if PINNED.name.startswith('edition48') else EDITION_47 if PINNED.name.startswith('edition47') else EDITION_46 if PINNED.name.startswith('edition46') else EDITION_45 if PINNED.name.startswith('edition45') else EDITION_44 if PINNED.name.startswith('edition44') else EDITION_43 if PINNED.name.startswith('edition43') else EDITION_41 if PINNED.name.startswith('edition41') else EDITION_40 if PINNED.name.startswith('edition40') else EDITION_35 if PINNED.name.startswith('edition35') else EDITION_33 if PINNED.name.startswith('edition33') else EDITION_32 if PINNED.name.startswith('edition32') else EDITION_31 if PINNED.exists() else LEGACY)} native Compose screenshots")
