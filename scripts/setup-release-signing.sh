#!/usr/bin/env bash
# Creates a release keystore and stores it in the repository's Actions secrets.
# Run this once, from a machine that is authenticated with `gh auth login`.
set -euo pipefail

REPO="${REPO:-Gautier7799/NothingOS5-Lawnchair-16.7}"
ALIAS="${ALIAS:-lawnchair}"
DAYS="${DAYS:-10950}"
OUT="${OUT:-lawnchair-release.p12}"

if [ -e "$OUT" ]; then
    echo "Refusing to overwrite $OUT" >&2
    exit 1
fi

if ! command -v gh >/dev/null 2>&1; then
    echo "gh is required (https://cli.github.com/)" >&2
    exit 1
fi

PASS="${KEYSTORE_PASSWORD:-$(openssl rand -base64 24)}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

openssl req -x509 -newkey rsa:2048 -sha256 -days "$DAYS" -nodes \
    -keyout "$TMP/key.pem" -out "$TMP/cert.pem" \
    -subj "/CN=Lawnchair Release/O=Lawnchair/C=FR"

openssl pkcs12 -export -inkey "$TMP/key.pem" -in "$TMP/cert.pem" \
    -name "$ALIAS" -out "$OUT" -passout "pass:$PASS"

B64="$(base64 < "$OUT" | tr -d '\n')"

gh secret set ANDROID_KEYSTORE_BASE64 --repo "$REPO" --body "$B64"
gh secret set ANDROID_KEYSTORE_PASSWORD --repo "$REPO" --body "$PASS"
gh secret set ANDROID_KEY_ALIAS --repo "$REPO" --body "$ALIAS"
gh secret set ANDROID_KEY_PASSWORD --repo "$REPO" --body "$PASS"

echo "Added ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD,"
echo "ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD to $REPO."
echo "The keystore is $OUT. Keep it: it is the only copy of the private key."
