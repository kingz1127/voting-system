# Geo data

| File | Source | License |
|---|---|---|
| `nga-country.geojson` | Natural Earth 1:50m Admin 0 Countries (via npm `world-atlas` 2.0.2), Nigeria only, coordinates rounded to 4 decimals | Public domain (naturalearthdata.com/about/terms-of-use) |
| `nga-adm1.geojson` (not bundled) | geoBoundaries gbOpen NGA ADM1 (simplified) | See the `-metaData.json` printed by `tools/fetch-boundaries.sh`. Attribution is normally required. |
| `nga-adm2.geojson` (not bundled) | geoBoundaries gbOpen NGA ADM2 (simplified) | Same |

geoBoundaries: Runfola, D. et al. (2020) "geoBoundaries: A global database of political administrative
boundaries." PLoS ONE 15(4): e0231866. https://www.geoboundaries.org

The country outline is coarse (about 360 vertices): it is only used with a 5 km tolerance, and a voter
standing inside their own state polygon is accepted as being in Nigeria regardless.
