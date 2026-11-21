#!/usr/bin/env python3
"""
Run AFTER tools/fetch-boundaries.sh.

The registration screen now offers LGA names taken from the boundary file, while voter-service resolves a
voter's senatorial district / federal constituency from its own `lga_mapping` table (V4__seed_lga_mapping.sql).
If a name differs in spelling, that voter gets no Senate / House of Reps contests.

This lists every seeded LGA whose name has NO match in the boundary file, using the same normalisation as the
server (case, accents, punctuation and "LGA" words ignored).

    tools/check-lga-names.py ballot2/src/main/resources/geo/nga-adm2.geojson \
        voter/src/main/resources/db/migration/V4__seed_lga_mapping.sql
Exit code 1 if anything is unmatched.
"""
import json, re, sys, unicodedata


def norm(s: str) -> str:
    s = unicodedata.normalize("NFD", s)
    s = "".join(c for c in s if not unicodedata.combining(c)).lower()
    s = re.sub(r"\blocal government area\b|\blocal government\b|\blga\b", "", s)
    return re.sub(r"[^a-z0-9]+", "", s)


def main() -> int:
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    boundary = json.load(open(sys.argv[1], encoding="utf-8"))
    names = {}
    for f in boundary["features"]:
        n = (f.get("properties") or {}).get("shapeName", "")
        if n:
            names.setdefault(norm(n), n)
    seeds = re.findall(r"'([A-Z_]+)'\s*,\s*'([^']+)'", open(sys.argv[2], encoding="utf-8").read())
    seeds = [(st, lga) for st, lga in seeds if st in ("LAGOS", "KANO")]
    print(f"{len(names)} LGA names in the boundary file, {len(seeds)} seeded LGAs (Lagos / Kano) to check")
    missing = [(st, lga) for st, lga in seeds if norm(lga) not in names]
    for st, lga in missing:
        close = [v for k, v in names.items() if k.startswith(norm(lga)[:5])][:3]
        print(f"  NO MATCH: {st} / {lga}" + (f"   (similar in boundary file: {', '.join(close)})" if close else ""))
    if missing:
        print(f"{len(missing)} seeded LGA(s) unmatched: rename them in lga_mapping (or the boundary spelling will not resolve a district).")
        return 1
    print("All seeded LGAs match.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
