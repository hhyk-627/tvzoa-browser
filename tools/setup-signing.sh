#!/usr/bin/env bash
# Run locally on the owner's Termux. Never commit/upload the keystore except
# through GitHub's encrypted repository-secret API.
set -euo pipefail
umask 077
repo=hhyk-627/tvzoa-browser
secret=TVZOA_SIGNING_BUNDLE
for tool in gh keytool python3; do
  command -v "$tool" >/dev/null || { echo "Missing $tool. In Termux: pkg install gh openjdk-17 python"; exit 1; }
done
gh auth status --hostname github.com >/dev/null 2>&1 || {
  echo "Run: gh auth login --hostname github.com"
  exit 1
}
existing="$(gh secret list --repo "$repo" --json name --jq '.[] | select(.name=="TVZOA_SIGNING_BUNDLE") | .name')"
if [[ -n "$existing" ]]; then
  echo "TVZOA signing secret already exists. It will NOT be replaced."
  echo "To build: gh workflow run build.yml --repo $repo --ref main"
  exit 0
fi
keydir="$HOME/.tvzoa-signing"
mkdir -p "$keydir"
chmod 700 "$keydir"
key="$keydir/tvzoa-release.p12"
printf '%s\n' "TVZOA signing key (separate from MTV). Save the password securely."
if [[ -e "$key" ]]; then
  echo "Using existing local TVZOA key; it will not be overwritten."
  read -r -s -p "Existing TVZOA key password: " TVZOA_KEY_PASSWORD; echo
else
  read -r -s -p "New password (at least 8 printable ASCII characters): " TVZOA_KEY_PASSWORD; echo
  read -r -s -p "Confirm password: " confirm; echo
  [[ "$TVZOA_KEY_PASSWORD" == "$confirm" ]] || { echo "Passwords differ."; exit 1; }
  unset confirm
fi
export TVZOA_KEY_PASSWORD
trap 'unset TVZOA_KEY_PASSWORD TVZOA_KEYSTORE' EXIT
python3 - <<'PY'
import os
p = os.environ['TVZOA_KEY_PASSWORD']
if len(p) < 8 or any(not 32 <= ord(c) <= 126 for c in p):
    raise SystemExit("Use at least 8 printable ASCII characters.")
PY
if [[ ! -e "$key" ]]; then
  keytool -genkeypair -keystore "$key" -storetype PKCS12 \
    -storepass:env TVZOA_KEY_PASSWORD -keypass:env TVZOA_KEY_PASSWORD \
    -alias tvzoa -keyalg RSA -keysize 3072 -validity 10950 -dname "CN=TVZOA"
fi
chmod 600 "$key"
keytool -list -keystore "$key" -storetype PKCS12 -storepass:env TVZOA_KEY_PASSWORD -alias tvzoa >/dev/null
export TVZOA_KEYSTORE="$key"
# Recheck before setting; never replace a configured persistent key.
existing="$(gh secret list --repo "$repo" --json name --jq '.[] | select(.name=="TVZOA_SIGNING_BUNDLE") | .name')"
[[ -z "$existing" ]] || { echo "Signing secret already exists; stopped without replacing it."; exit 1; }
python3 - <<'PY' | gh secret set "$secret" --repo "$repo"
import os, json, base64, pathlib
password = os.environ['TVZOA_KEY_PASSWORD']
key = pathlib.Path(os.environ['TVZOA_KEYSTORE']).read_bytes()
print(json.dumps({"keystore":base64.b64encode(key).decode("ascii"),
    "storePassword":password,"keyAlias":"tvzoa","keyPassword":password}))
PY
unset TVZOA_KEY_PASSWORD TVZOA_KEYSTORE
echo "TVZOA signing secret registered successfully."
echo "Store an encrypted backup of $key and its password separately."
if gh workflow run build.yml --repo "$repo" --ref main; then
  echo "Signed build requested. Check https://github.com/$repo/actions"
else
  echo "Key registration succeeded. Run the build manually at https://github.com/$repo/actions"
fi
