#!/usr/bin/env bash
# Run only locally with the same signing keystore used for the APK.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${KEYSTORE:?Set KEYSTORE}"
: "${KEY_ALIAS:?Set KEY_ALIAS}"
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
export KEYSTORE_PASS
VERSION=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -1)
CODE=$(sed -n 's/.*android:versionCode="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -1)
MIN=$(sed -n 's/.*android:minSdkVersion="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -1)
APK="build/TrainingBeat-v$VERSION.apk"
test -f "$APK"
mkdir -p releases
cp "$APK" "releases/TrainingBeat-v$VERSION.apk"
NOTES="${1:-修复问题并优化体验。}"
export VERSION CODE MIN NOTES
python3 - <<'PY'
import os,json,hashlib,pathlib
v=os.environ["VERSION"];p=pathlib.Path("releases")/f"TrainingBeat-v{v}.apk";b=p.read_bytes()
obj={"packageName":"com.kiara.trainingbeat","versionName":v,"versionCode":int(os.environ["CODE"]),"minSdk":int(os.environ["MIN"]),"apk":p.as_posix(),"size":len(b),"sha256":hashlib.sha256(b).hexdigest(),"notes":os.environ["NOTES"]}
pathlib.Path("build/update-payload.json").write_bytes(json.dumps(obj,ensure_ascii=False,separators=(",",":")).encode("utf-8"))
PY
java scripts/SignFeed.java "$KEYSTORE" "$KEY_ALIAS" build/update-payload.json > build/update-signature.b64
python3 - <<'PY'
import json,pathlib,base64
payload=pathlib.Path("build/update-payload.json").read_bytes()
signature=pathlib.Path("build/update-signature.b64").read_text().strip()
release=json.loads(payload)
# Legacy v1.0.0 can discover the same APK; v1.1.0+ trusts only the signed payload.
pathlib.Path("update.json").write_text(json.dumps({"version":release["versionName"],"apk":release["apk"],"algorithm":"SHA256withRSA","payload":base64.b64encode(payload).decode("ascii"),"signature":signature},indent=2)+"\n")
print("Signed update manifest:",json.loads(payload)["versionName"])
PY
