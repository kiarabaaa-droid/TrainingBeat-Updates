#!/usr/bin/env bash
# Use the original private application signing key locally; never commit it.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${KEYSTORE:?Set KEYSTORE}"
: "${KEY_ALIAS:?Set KEY_ALIAS}"
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
export KEYSTORE_PASS
python3 scripts/validate-materials.py
f=$(mktemp); trap 'rm -f "$f"' EXIT
java scripts/SignFeed.java "$KEYSTORE" "$KEY_ALIAS" materials/index.json > "$f"
mv "$f" materials/index.sig
