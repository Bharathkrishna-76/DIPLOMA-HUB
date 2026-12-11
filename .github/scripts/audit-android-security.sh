#!/usr/bin/env bash
set -euo pipefail

echo "=== 1. Android Source Auth & Hardcoded Secret Audit ==="
if grep -rnE 'signInAnonymously|signInWithEmailAndPassword|\.apps\.googleusercontent\.com|BEGIN PRIVATE KEY|AIzaSy[0-9A-Za-z_-]{33}' app/src/main/; then
  echo "::error::Security audit failed: prohibited auth pattern or hardcoded credential found in app/src/main/"
  exit 1
fi
echo "OK: No prohibited auth patterns or hardcoded credentials found."

echo "=== 2. Dynamic Code Loading (DCL) Policy Audit ==="
if grep -rnE 'DexClassLoader|InMemoryDexClassLoader|PathClassLoader|System\.load\(' app/src/main/; then
  echo "::error::Play Policy audit failed: dynamic code loading detected in app/src/main/"
  exit 1
fi
echo "OK: No dynamic code loading detected."

echo "=== 3. Android Manifest & Google Play Permissions Audit ==="
python3 - <<'PY'
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
manifest_path = Path("app/src/main/AndroidManifest.xml")

if not manifest_path.exists():
    print("::error::app/src/main/AndroidManifest.xml not found")
    sys.exit(1)

tree = ET.parse(manifest_path)
root = tree.getroot()
errors = []

prohibited_permissions = {
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    "android.permission.READ_MEDIA_IMAGES",
    "android.permission.READ_MEDIA_VIDEO",
    "android.permission.READ_MEDIA_AUDIO",
    "android.permission.QUERY_ALL_PACKAGES",
    "android.permission.READ_SMS",
    "android.permission.RECEIVE_SMS",
    "android.permission.SEND_SMS",
    "android.permission.READ_CALL_LOG",
    "android.permission.PROCESS_OUTGOING_CALLS",
    "android.permission.READ_CONTACTS",
    "android.permission.ACCESS_BACKGROUND_LOCATION",
}

for perm in root.findall("uses-permission"):
    name = perm.attrib.get(f"{ANDROID_NS}name", "")
    if name in prohibited_permissions:
        errors.append(f"Prohibited/sensitive Play Store permission declared: {name}")

app = root.find("application")
if app is not None:
    if app.attrib.get(f"{ANDROID_NS}usesCleartextTraffic", "").lower() == "true":
        errors.append("android:usesCleartextTraffic=\"true\" is prohibited (HTTPS required).")
    if app.attrib.get(f"{ANDROID_NS}debuggable", "").lower() == "true":
        errors.append("android:debuggable=\"true\" must never be hardcoded in AndroidManifest.xml.")

    for tag in ("activity", "activity-alias", "service", "receiver", "provider"):
        for comp in app.findall(tag):
            exported = comp.attrib.get(f"{ANDROID_NS}exported", "").lower()
            comp_name = comp.attrib.get(f"{ANDROID_NS}name", "<unnamed>")
            if exported == "true":
                is_launcher = False
                for intent_filter in comp.findall("intent-filter"):
                    actions = {a.attrib.get(f"{ANDROID_NS}name", "") for a in intent_filter.findall("action")}
                    cats = {c.attrib.get(f"{ANDROID_NS}name", "") for c in intent_filter.findall("category")}
                    if "android.intent.action.MAIN" in actions and "android.intent.category.LAUNCHER" in cats:
                        is_launcher = True
                        break
                has_permission = bool(comp.attrib.get(f"{ANDROID_NS}permission", "").strip())
                if not is_launcher and not has_permission:
                    errors.append(
                        f"Exported <{tag} android:name=\"{comp_name}\"> has android:exported=\"true\" "
                        "without a launcher filter or android:permission guard."
                    )

if errors:
    for err in errors:
        print(f"::error::{err}")
    sys.exit(1)

print("OK: AndroidManifest.xml passed HTTPS, debuggable, exported-component, and Play permissions audits.")
PY
