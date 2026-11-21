#!/usr/bin/env python3
"""
Builds a tiny GeoLite2-Country-format database for UNIT TESTS ONLY.
  41.58.0.0/16  -> NG   (looks like a Nigerian carrier range)
  8.8.8.0/24    -> US
  81.2.69.0/24  -> GB
Everything else is "unknown". Needs: pip install mmdb-writer netaddr
"""
import sys
from netaddr import IPSet
from mmdb_writer import MMDBWriter

def country(iso, name):
    return {"country": {"iso_code": iso, "names": {"en": name}}, "registered_country": {"iso_code": iso, "names": {"en": name}}}

w = MMDBWriter(ip_version=6, ipv4_compatible=True, database_type="GeoLite2-Country",
               languages=["en"], description={"en": "unit-test country database"})
w.insert_network(IPSet(["41.58.0.0/16"]), country("NG", "Nigeria"))
w.insert_network(IPSet(["8.8.8.0/24"]), country("US", "United States"))
w.insert_network(IPSet(["81.2.69.0/24"]), country("GB", "United Kingdom"))
w.to_db_file(sys.argv[1] if len(sys.argv) > 1 else "test-country.mmdb")
print("written")
