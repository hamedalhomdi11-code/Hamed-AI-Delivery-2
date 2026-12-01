# Riyadh SQLite source audit

## Source artifact
- Library source file: `hamed_smart_delivery_riyadh.sqlite`
- Original byte size: 41,521,152 bytes
- SHA-256: `0b3856d9934f08626e39984b4cca9c52ad529b708411d958f6bfd92a651f0fc1`
- SQLite `PRAGMA integrity_check`: `ok`
- Opened in read-only mode for this audit. No writes were made to the source database.

## Verified contents
- 12 user tables
- 77,388 total rows across those tables
- 54,766 active places
- 7,778 active restaurants
- 3,992 active cafes
- V3 density clusters: 488 restaurant clusters + 174 cafe clusters = 662 total
- V3 restaurant-cluster membership rows: 5,514
- Legacy restaurant-only cluster table: 279 clusters / 6,231 memberships
- V2 density clusters: 695 total (453 restaurant + 242 cafe)
- Brand index: 22 rows
- Brand-place links: 1,755 rows

## Important schema/version discrepancy
The actual Library SQLite file does **not** have `priority_tier` or `priority_note` columns in `brands`; the inspected schema contains `id`, `name_en`, `name_ar`, `category`, and `source_note`. It also does not match the old repository workflow's assumptions in all brand-link validation details. Do not run the old CI database assertions unchanged against this file.

Restaurant priority tiers must be implemented as a separately versioned metadata layer or derived index, with explicit provenance and tests. Do not mutate the source SQLite to add ranking fields.

## Report vs database
The companion report is a pipeline report for the 2026-11-26 sync. Its reported source/cluster counts describe the pipeline snapshot at report generation; the SQLite file is the authoritative artifact for actual runtime integration. Where a report and database differ, inspect exact table contents and schema before relying on the report.

## Integration requirements
1. Keep this original file immutable.
2. Store a verified copy in a versioned release/artifact or another large-file-safe location; do not commit the 41.5 MB binary as an ordinary Git blob.
3. Pin the expected SHA-256 and verify it in CI before packaging.
4. Validate SQLite integrity and exact expected table/schema/count contracts in CI.
5. Preserve per-record licensing and attribution; see the source database and the companion report.
6. Never describe density clusters as live demand or guaranteed order probability.
