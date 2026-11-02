#!/usr/bin/env bash
set -euo pipefail
mkdir -p build/android-preview
APK="app/build/outputs/apk/debug/app-debug.apk"
test -s "$APK" || { echo "::error::Missing debug APK"; exit 1; }
adb wait-for-device
adb install -r "$APK"
adb shell wm size 2560x1600
adb shell wm density 220
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell am start -n pl.librarium.reader/pl.librarium.MainActivity
sleep 12
if ! adb shell pidof pl.librarium.reader >/dev/null; then
  adb logcat -d -t 600 > build/android-preview/android-logcat.txt || true
  echo "::error::Librarium crashed or was not started on the emulator"
  exit 1
fi
adb exec-out screencap -p > build/android-preview/01-android-tablet-prawdziwy.png

# Try opening the sample EPUB via Android accessibility coordinates.
adb shell uiautomator dump /sdcard/librarium-ui.xml >/dev/null 2>&1 || true
adb pull /sdcard/librarium-ui.xml build/android-preview/ui.xml >/dev/null 2>&1 || true
python3 - <<'PY'
from pathlib import Path
from xml.etree import ElementTree as ET
import re, subprocess
p = Path("build/android-preview/ui.xml")
if not p.exists():
    print("Reader screenshot skipped: UI dump unavailable")
else:
    try:
        tree = ET.parse(p)
        for node in tree.iter():
            text = (node.attrib.get("text","") + " " + node.attrib.get("content-desc","")).lower()
            if "witaj w librarium" not in text:
                continue
            box = node.attrib.get("bounds","")
            values = [int(n) for n in re.findall(r"\d+",box)]
            if len(values)==4:
                x=(values[0]+values[2])//2;y=(values[1]+values[3])//2
                subprocess.run(["adb","shell","input","tap",str(x),str(y)],check=True)
                import time;time.sleep(5)
                with open("build/android-preview/02-android-czytnik.png","wb") as f:
                    subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
                print("Reader screenshot captured")
                break
        else:
            print("Reader screenshot skipped: sample book control not found")
    except Exception as e:
        print("Reader screenshot skipped:",e)
PY

adb shell settings put system user_rotation 0
adb shell wm size 1080x1920
adb shell wm density 420
sleep 3
adb exec-out screencap -p > build/android-preview/03-android-telefon.png
adb logcat -d -t 500 > build/android-preview/android-logcat.txt || true
cat > build/android-preview/OPIS.txt <<'EOF'
To sa zrzuty FAKTYCZNEJ aplikacji Librarium uruchomionej w emulatorze Android.
Rozmiar ekranu tabletu zostal zasymulowany; wyglad zalezy od emulatora.
Nie stanowia one testu dzialania wszystkich funkcji ani wydajnosci na sprzecie.
EOF
