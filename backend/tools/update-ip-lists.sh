#!/usr/bin/env bash
# Refreshes the two IP lists ballot-service reads (it reloads them hourly, no restart needed).
#
#   tools/update-ip-lists.sh /var/lib/voting/geo        # run daily from cron
#   then set:  TOR_EXIT_LIST_PATH=/var/lib/voting/geo/tor-exit.txt
#              DATACENTER_CIDRS_PATH=/var/lib/voting/geo/vpn-and-datacenter.txt
#
# Sources: the Tor Project's bulk exit list, and the community lists X4BNet/lists_vpn (VPN + datacenter ranges).
# REVIEW the licence/terms of each source before relying on it. These lists are never complete: they raise the
# cost of using a VPN, they do not make it impossible.
set -euo pipefail

DIR="${1:?usage: update-ip-lists.sh <output-dir>}"
mkdir -p "$DIR"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
RAW="https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output"

curl -fsSL --retry 3 -o "$TMP/tor.txt"  "https://check.torproject.org/torbulkexitlist"
curl -fsSL --retry 3 -o "$TMP/vpn4.txt" "$RAW/vpn/ipv4.txt"
curl -fsSL --retry 3 -o "$TMP/dc4.txt"  "$RAW/datacenter/ipv4.txt"
: > "$TMP/vpn6.txt"; : > "$TMP/dc6.txt"
curl -fsSL --retry 3 -o "$TMP/vpn6.txt" "$RAW/vpn/ipv6.txt"        || true   # optional
curl -fsSL --retry 3 -o "$TMP/dc6.txt"  "$RAW/datacenter/ipv6.txt" || true   # optional

# Refuse to install an empty or suspiciously small download (would silently disable the check).
[ "$(wc -l < "$TMP/tor.txt")"  -gt 500 ]  || { echo "Tor list looks too small, keeping the old files" >&2; exit 1; }
[ "$(wc -l < "$TMP/vpn4.txt")" -gt 1000 ] || { echo "VPN list looks too small, keeping the old files" >&2; exit 1; }
[ "$(wc -l < "$TMP/dc4.txt")"  -gt 5000 ] || { echo "Datacenter list looks too small, keeping the old files" >&2; exit 1; }

cat "$TMP/vpn4.txt" "$TMP/vpn6.txt" "$TMP/dc4.txt" "$TMP/dc6.txt" > "$TMP/vpn-and-datacenter.txt"
# atomic replace: the service never reads a half-written file
mv "$TMP/tor.txt" "$DIR/tor-exit.txt.new" && mv "$DIR/tor-exit.txt.new" "$DIR/tor-exit.txt"
mv "$TMP/vpn-and-datacenter.txt" "$DIR/vpn-and-datacenter.txt.new" && mv "$DIR/vpn-and-datacenter.txt.new" "$DIR/vpn-and-datacenter.txt"
echo "Updated: $(wc -l < "$DIR/tor-exit.txt") Tor exits, $(wc -l < "$DIR/vpn-and-datacenter.txt") VPN/datacenter ranges in $DIR"
