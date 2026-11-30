# tools/

Helper scripts for the Nigerian voting system backend. Run every command from the `backend/` folder (the one that contains `ballot2/`, `voter-service/` and `tools/`).

| Script | Purpose | Needs |
| --- | --- | --- |
| `fetch-boundaries.sh` | Download Nigeria state and LGA boundary files | bash, curl, internet |
| `check-lga-names.py` | Check seeded LGA names match the boundary file | Python 3 |
| `update-ip-lists.sh` | Refresh the Tor and VPN/datacenter IP lists | bash, curl, internet |
| `make-test-mmdb.py` | Build a tiny GeoIP database for unit tests | Python 3, `mmdb-writer`, `netaddr` |

On Windows, run the `.sh` scripts from Git Bash or WSL.

---

## 1. `fetch-boundaries.sh`

Downloads the state (ADM1) and LGA (ADM2) boundaries from geoBoundaries, verifies each file against a pinned SHA-256 hash, and installs them where ballot-service loads them.

```bash
tools/fetch-boundaries.sh                 # installs to ballot2/src/main/resources/geo
tools/fetch-boundaries.sh path/to/geo     # custom destination
```

Files written: `nga-adm1.geojson`, `nga-adm2.geojson`, `nga-adm1-metadata.json`, `nga-adm2-metadata.json`.

- The argument is a destination folder, so do not pass the example path from the docs literally.
- If the hash check fails, the upstream file changed. Download the simplified GeoJSON files manually from geoboundaries.org, review the licence, and update the hashes in the script.
- The data is CC BY 4.0 (source: GRID3). Keep the attribution in `ATTRIBUTION.md` next to the files.
- Restart ballot-service afterwards. The log line `Geo: ... states=37 lgas=774` confirms the data loaded.

## 2. `check-lga-names.py`

Run this **after** `fetch-boundaries.sh`. The registration screen offers LGA names taken from the boundary file, while voter-service looks up a voter's senatorial district and federal constituency from its own `lga_mapping` table. If a name is spelled differently, that voter gets no Senate or House of Reps contests.

```bash
python3 tools/check-lga-names.py \
  ballot2/src/main/resources/geo/nga-adm2.geojson \
  voter-service/src/main/resources/db/migration/V4__seed_lga_mapping.sql
```

- Matching ignores case, accents, punctuation and the words "LGA" / "Local Government".
- Only Lagos and Kano rows are checked.
- Exit code `0` means all match, `1` means at least one `NO MATCH` (similar names from the boundary file are suggested), `2` means wrong arguments.
- To fix a mismatch, change the name in the seed migration. If that migration has already run against a database you care about, add a new migration with an `UPDATE` instead, because Flyway rejects edits to applied migrations.
- Use the copy under `src/`, not the one in `target/classes`.

## 3. `update-ip-lists.sh`

Refreshes the two IP lists ballot-service reads: Tor exit nodes and VPN/datacenter ranges. The service reloads them hourly, so no restart is needed after an update.

```bash
tools/update-ip-lists.sh voting-geo          # relative to backend/
tools/update-ip-lists.sh /var/lib/voting/geo # typical Linux server path
```

Output files: `tor-exit.txt` and `vpn-and-datacenter.txt`. Point the service at them with environment variables, using full paths:

```
TOR_EXIT_LIST_PATH=<dir>/tor-exit.txt
DATACENTER_CIDRS_PATH=<dir>/vpn-and-datacenter.txt
```

On Windows, use drive-letter paths with forward slashes, for example `C:/Users/USER/IdeaProjects/nigerian-voting-system/backend/voting-geo/tor-exit.txt`.

- Sources: the Tor Project bulk exit list and the community lists at X4BNet/lists_vpn. Review each source's licence and terms before relying on it.
- The script refuses to install a suspiciously small download and keeps the old files instead. Replacement is atomic, so the service never reads a half-written file.
- These lists are never complete. They make VPN use harder, not impossible.
- Add the output folder to `.gitignore`. The lists are large and change daily.
- Schedule: cron on Linux (`0 3 * * * /path/to/tools/update-ip-lists.sh /var/lib/voting/geo`), Task Scheduler on Windows.

## 4. `make-test-mmdb.py`

Builds a tiny GeoLite2-Country-format database for **unit tests only**.

```bash
pip install mmdb-writer netaddr
python3 tools/make-test-mmdb.py src/test/resources/test-country.mmdb
```

With no argument it writes `test-country.mmdb` in the current folder. The database maps:

| Range | Country |
| --- | --- |
| `41.58.0.0/16` | NG (Nigeria) |
| `8.8.8.0/24` | US (United States) |
| `81.2.69.0/24` | GB (United Kingdom) |

Every other address is treated as unknown. Do not use this file in production.

---

## Typical order

1. `tools/fetch-boundaries.sh`
2. `python3 tools/check-lga-names.py ...` and fix any `NO MATCH` rows
3. `tools/update-ip-lists.sh voting-geo`, then set the two environment variables
4. Rebuild, then restart ballot-service and voter-service