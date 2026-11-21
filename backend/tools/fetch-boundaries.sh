#!/usr/bin/env bash
# Downloads Nigeria's state (ADM1) and LGA (ADM2) boundaries from geoBoundaries, verifies each file against a
# pinned SHA-256, and installs them where ballot-service loads them from.
#
#   tools/fetch-boundaries.sh [destination-dir]
#   default destination: ballot2/src/main/resources/geo
#
# Needs: bash, curl, and sha256sum or shasum. Run it on a machine with normal internet access.
set -euo pipefail

DEST="${1:-ballot2/src/main/resources/geo}"
BASE="https://media.githubusercontent.com/media/wmgeolab/geoBoundaries/main/releaseData/gbOpen/NGA"

# SHA-256 of the Git LFS objects (content-addressed: these cannot change under the same hash).
ADM1_SHA="edd28050c7f1ae40471424605f74e4d2df83502e4f301089761ae18f8ae2fbbf"
ADM2_SHA="daac9ba2c98f0d8984085c8a5b3a5301fca362f3ca37e6ac7dfcc7633719fc1d"
ADM1_META_SHA="e1f9be2f5d5cd210b50950931ab014247822e1ccd3695ba10a31b4add631a545"
ADM2_META_SHA="79b833342a0826e6a142d0b6d4aff40d496800fce9e951018bdf43bff4027967"

sha256() { if command -v sha256sum >/dev/null; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi; }

fetch() { # <ADM level> <remote file> <expected sha> <local name>
  local level="$1" remote="$2" want="$3" out="$4" tmp
  tmp="$(mktemp)"
  echo "Downloading $remote ..."
  curl -fsSL --retry 3 -o "$tmp" "$BASE/$level/$remote"
  local got; got="$(sha256 "$tmp")"
  if [ "$got" != "$want" ]; then
    rm -f "$tmp"
    echo "ERROR: $remote does not match the pinned SHA-256." >&2
    echo "  expected $want" >&2
    echo "  got      $got" >&2
    echo "The upstream file changed (or the download was an LFS pointer / error page)." >&2
    echo "Download ADM1/ADM2 'simplified' GeoJSON for Nigeria manually from geoboundaries.org, review the license," >&2
    echo "save them as nga-adm1.geojson / nga-adm2.geojson in $DEST and update the hashes in this script." >&2
    exit 1
  fi
  mkdir -p "$DEST"
  mv "$tmp" "$DEST/$out"
  echo "  ok -> $DEST/$out"
}

fetch ADM1 geoBoundaries-NGA-ADM1_simplified.geojson "$ADM1_SHA" nga-adm1.geojson
fetch ADM2 geoBoundaries-NGA-ADM2_simplified.geojson "$ADM2_SHA" nga-adm2.geojson
fetch ADM1 geoBoundaries-NGA-ADM1-metaData.json "$ADM1_META_SHA" nga-adm1-metadata.json
fetch ADM2 geoBoundaries-NGA-ADM2-metaData.json "$ADM2_META_SHA" nga-adm2-metadata.json

echo
echo "License / source of the downloaded data (REVIEW before publishing the app):"
grep -E '"(boundaryLicense|licenseDetail|licenseSource|boundarySource|boundaryYearRepresented|admUnitCount)"' \
  "$DEST/nga-adm2-metadata.json" || true
echo
echo "Done. Restart ballot-service: the log line 'Geo: ... states=37 lgas=774' confirms the data loaded."
echo "Keep the attribution in $DEST/ATTRIBUTION.md."
