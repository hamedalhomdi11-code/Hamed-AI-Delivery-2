# Hamed AI Delivery 2 — Execution Plan

## Status at kickoff
- Repository: hamedalhomdi11-code/Hamed-AI-Delivery-2 (main).
- The repository currently contains only a short README; no Android source tree or build workflow exists yet.
- The previous Hamed-AI-delivery repository is a read-only engineering reference. Its inspected baseline uses Kotlin, Jetpack Compose, MapLibre, a location foreground service, route/hotspot logic, unit tests, and a GitHub Actions Android build.
- The previous repository and the authoritative Riyadh database must not be modified.

## Product direction
Build an independent, native Android delivery-navigation product: minimal, calm driver-facing UI; capable modular engines behind it. Prioritize safe driving interactions, reliable location/map matching, route progress, restaurant-cluster discovery, delivery workflow, bilingual Arabic/English RTL/LTR, and offline resilience.

## Architecture principles
1. Native Android app: Kotlin, Jetpack Compose, coroutines/Flow, lifecycle-aware components.
2. Clear modules/layers: app shell, design system, domain models/use cases, data repositories, map/navigation engine, location platform service, hotspot discovery, delivery workflow, offline cache, and optional AI gateway.
3. One authoritative location state pipeline feeds map matching, route progress, arrow pose, and camera follow. Never let separate UI timers invent independent positions.
4. Keep route geometry immutable; derive completed/remaining geometry by projection along the matched route. Reject implausible GPS jumps and avoid switching to parallel roads without confidence.
5. Restaurant search ranks clusters, not just individual venues. Distinguish mapped density from live demand; never imply orders are guaranteed.
6. Local database access is read-only. Validate schema, integrity, row counts, and SHA-256 before packaging. Keep the source snapshot immutable and document provenance.
7. Privacy and safety: tracking is explicit, visible, stoppable, and uses Android foreground-service requirements. No covert tracking; no fabricated traffic, ETA, or AI facts.
8. External routing, maps, tiles, and AI providers must have explicit licensing, availability, cost, and offline reviews before production reliance.

## Delivery stages
- Stage 0: repository/data audit, dependency decisions, architecture and acceptance criteria.
- Stage 1: reproducible Android project skeleton, CI, first installable debug APK.
- Stage 2: polished bilingual driver shell, accessibility, robust state/error/empty/loading UX.
- Stage 3: location service, map rendering, continuous map-matched movement, camera follow, route progress and reroute tests.
- Stage 4: Riyadh restaurant-cluster database integration and intelligent nearby-cluster ranking.
- Stage 5: delivery state machine, shared destination links, offline cache/sync boundaries.
- Stage 6: optional grounded AI copilot and production backend integration.
- Stage 7: device acceptance, performance/battery/network tests, release signing and APK publication.

## Acceptance gates
- Every stage has automated tests and a reproducible CI result.
- No APK is called ready until the artifact exists and its package/signature are checked.
- Physical-device driving tests are required for GPS smoothing, heading, camera, route matching, off-route recovery, and battery behaviour.
- Production readiness additionally requires provider licensing/SLA, privacy review, secure signing, and operational monitoring.

## Immediate next actions
1. Inventory the old app source, tests, build configuration, and database release metadata.
2. Retrieve and verify the original SQLite snapshot and its report from the user's Library without changing either.
3. Create the independent Android project and CI only after dependency and database acquisition paths are confirmed.
