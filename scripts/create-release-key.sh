#!/usr/bin/env bash
# Creates Surf's release signing key and tells Gradle where it is.
# Run once, on the machine that builds releases. Back up the keystore and the password:
# if either is lost, no update can ever be installed over an existing Surf.
set -euo pipefail

KEYSTORE="${1:-$HOME/.android-keys/surf-release.jks}"
ALIAS="surf"
PROPS="$HOME/.gradle/gradle.properties"

if [[ -e "$KEYSTORE" ]]; then
  echo "A keystore already exists at $KEYSTORE. Not overwriting it." >&2
  exit 1
fi

read -rsp "Choose a keystore password (at least 6 characters): " PW; echo
read -rsp "Type it again: " PW2; echo
if [[ "$PW" != "$PW2" ]]; then echo "The passwords don't match." >&2; exit 1; fi
if (( ${#PW} < 6 )); then echo "The password needs at least 6 characters." >&2; exit 1; fi

mkdir -p "$(dirname "$KEYSTORE")"
chmod 700 "$(dirname "$KEYSTORE")"
export SURF_KS_PW="$PW"
keytool -genkeypair -v \
  -keystore "$KEYSTORE" -storetype PKCS12 \
  -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Surf, O=Surf" \
  -storepass:env SURF_KS_PW -keypass:env SURF_KS_PW
unset SURF_KS_PW
chmod 600 "$KEYSTORE"

mkdir -p "$(dirname "$PROPS")"
touch "$PROPS"
chmod 600 "$PROPS"
# Drop any earlier Surf entries, then append the new ones.
sed -i '/^SURF_RELEASE_/d' "$PROPS"
{
  echo "SURF_RELEASE_STORE_FILE=$KEYSTORE"
  echo "SURF_RELEASE_STORE_PASSWORD=$PW"
  echo "SURF_RELEASE_KEY_ALIAS=$ALIAS"
  echo "SURF_RELEASE_KEY_PASSWORD=$PW"
} >> "$PROPS"

echo
echo "Done. Keystore: $KEYSTORE"
echo "Gradle settings written to $PROPS"
echo "Now back up $KEYSTORE and the password somewhere safe (a password manager is ideal)."
