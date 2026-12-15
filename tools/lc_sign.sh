#!/usr/bin/env bash
# Sign the LiveCard APK.
#  - Old phones (Android 8 and older) keep the old key (ci/debug.keystore) so nobody must reinstall.
#  - Android 9+ gets the new private key, with a rotation proof (ci/signing/lineage.bin), so the app
#    updates in place and afterwards refuses fake updates signed with the old public key.
# The new private key comes only from the GitHub secret LC_SIGN_PHRASE (see tools/lc_key.py).
# Usage: tools/lc_sign.sh <apk>   (signs the file in place)
set -euo pipefail
apk="$1"
here="$(cd "$(dirname "$0")/.." && pwd)"
dir="$here/ci/signing"; old="$here/ci/debug.keystore"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
echo "build-tools: $BT"
if ! python3 "$here/tools/lc_key.py" ok; then
  if [ -f "$dir/new_cert.pem" ]; then
    echo "::error::Secret LC_SIGN_PHRASE is missing, but the key was already changed. Phones would reject this APK, so it is not published."
    exit 1
  fi
  echo "::warning::Secret LC_SIGN_PHRASE not set yet (or shorter than 20 characters). APK stays on the old key."
  exit 0
fi
python3 -c 'import cryptography' 2>/dev/null || python3 -m pip install -q cryptography
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
python3 "$here/tools/lc_key.py" derive "$T/new.pk8"
OLDSIGN=(--ks "$old" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android)
NEWSIGN=(--key "$T/new.pk8" --cert "$dir/new_cert.pem")
if [ ! -f "$dir/new_cert.pem" ]; then
  echo "First run with the new key: making the public certificate and rotation proof"
  mkdir -p "$dir"
  python3 "$here/tools/lc_key.py" newcert "$T/new.pk8" "$dir/new_cert.pem"
  "$BT/apksigner" rotate --out "$dir/lineage.bin" --old-signer "${OLDSIGN[@]}" --new-signer "${NEWSIGN[@]}"
  [ -n "${GITHUB_ENV:-}" ] && echo "LC_SIGN_BOOTSTRAP=1" >> "$GITHUB_ENV"
fi
python3 "$here/tools/lc_key.py" check "$T/new.pk8" "$dir/new_cert.pem"
"$BT/apksigner" lineage --in "$dir/lineage.bin" --print-certs
"$BT/zipalign" -p -f 4 "$apk" "$T/aligned.apk"
"$BT/apksigner" sign "${OLDSIGN[@]}" --next-signer "${NEWSIGN[@]}" \
  --lineage "$dir/lineage.bin" --rotation-min-sdk-version 28 --out "$T/signed.apk" "$T/aligned.apk"
"$BT/apksigner" verify -v --print-certs "$T/signed.apk" | tee "$T/v.txt"
newsha=$(openssl x509 -in "$dir/new_cert.pem" -outform DER | sha256sum | cut -d' ' -f1)
grep -qi "Verified using v3 scheme (APK Signature Scheme v3): true" "$T/v.txt" || { echo "::error::no v3 signature"; exit 1; }
grep -qi "$newsha" "$T/v.txt" || { echo "::error::new key not in APK signature"; exit 1; }
cp "$T/signed.apk" "$apk"
echo "Signed with rotation (Android 9+ new key $newsha)"
