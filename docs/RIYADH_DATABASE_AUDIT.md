# Riyadh database audit and app integration

## Historical source audit (2026-11-26)
- Original Library snapshot size: 41,521,152 bytes.
- Original snapshot SHA-256: 0b3856d9934f08626e39984b4cca9c52ad529b708411d958f6bfd92a651f0fc1.
- SQLite integrity_check: ok; opened read-only.
- 54,766 active places; 7,778 active restaurants; 3,992 active cafes.
- V3 density clusters: 488 restaurant + 174 cafe = 662.
- The 2026-11-26 file did not have brands.priority_tier or priority_note.

## Current application database release
The Android build uses the separately published current database release at:
https://github.com/hamedalhomdi11-code/Hamed-Smart-Delivery/releases/tag/riyadh-db-current

CI pins the compressed SQLite release asset SHA-256 to:
e7d4a9fb8b0dde8f5b7af35810e125c7da6e0933d0022f7f4a8ca433fa93ee89

The current release is the post-migration snapshot published on 2026-11-30. Its build contract requires:
- SQLite integrity_check = ok.
- 54,766 active places.
- 7,778 active restaurants.
- 488 restaurant clusters in food_density_clusters_v3.
- At least 77,388 rows across user tables.
- Valid foreign-key relationships.
- brands.priority_tier and brands.priority_note columns.
- Restaurant brand tiers populated in the expected ranges.
- Bayt Al Shawarma remains Tier 1 and has at least one linked branch.

Do not confuse the historical Library snapshot schema with the later published application release. The app does not modify either source; it downloads the pinned release at build time, verifies the compressed release digest, generates an uncompressed SHA-256 manifest, embeds the database, then verifies the actual file hash on first installation before opening SQLite read-only.

## Runtime contract
- Database file is immutable/read-only to the app.
- Place and cluster rows are source-backed geographic records, not live order events.
- Cluster rankings may use verified brand tiers, mapped density, compactness, and distance; they must never be described as live demand or guaranteed order probability.
- Keep source attribution and per-record license provenance from the upstream release.