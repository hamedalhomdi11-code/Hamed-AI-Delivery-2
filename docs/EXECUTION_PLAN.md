# Hamed AI Delivery 2 — Approved Execution Plan

**Updated:** 2026-12-20  
**Approved scope:** User approved the complete product roadmap and phased implementation.

## 1. Repository audit

- Repository: `hamedalhomdi11-code/Hamed-AI-Delivery-2`.
- Default branch: `main`.
- Isolated implementation branch: `feature/approved-roadmap-phase1`, created from Build 57 candidate commit `dd3bb3ce53317c38c944c8a30d7d671120cbe9f6`.
- The previous statement that the repository had no Android source tree or CI is obsolete. The repository contains a Kotlin Android app, MapLibre UI, foreground location service, local Riyadh database integration, ChatGPT bridge client, unit tests, and Android CI.
- Main branch app metadata is versionCode 3 / `2.0.0-alpha03`; latest navigation candidate Build 57 declares versionCode 57 / `2.0.0-build57`.
- Main CI run `50561767636` completed successfully. It ran `testDebugUnitTest`, built debug APKs, verified package ID/signatures and the embedded Riyadh database, and uploaded artifact `hamed-ai-delivery-2-debug-apk`.
- Build 57 candidate CI run `47549252010` also completed successfully with the same build/database verification workflow.
- These are CI results only. Neither run proves physical-device correctness or production readiness.

## 2. Critical integration finding

The stable `main` branch contains `HamedBridgeClient` and a Compose bridge command handler supporting:
- `draw_route` / `route_preview`
- `recenter_map`
- `show_dashboard`
- `fuel_estimate` (currently explicitly unsupported because settings are not configured)

The app-side `fit_route` command is absent.

The Build 57 candidate contains Navigation Core V3 and frame-clock camera smoothing, but its `MainActivity.kt` does not contain the ChatGPT bridge wiring or command handler found on `main`. Therefore, replacing main with Build 57 as-is would regress the working ChatGPT-to-app command path. The integration branch must restore and test that bridge before it can be considered a candidate baseline.

## 3. Navigation branches and merge safety

- Open PR #1 is a draft Navigation Engine V2 change.
- Open PR #3 describes Build 55 / Navigation Core V3.
- Open PR #4 describes Build 56 GPS jump rejection and camera changes.
- Open PR #5 describes Build 57 continuous frame-smoothed camera.
- PRs #3–#5 overlap in `MainActivity.kt`, `DriverCore.kt`, navigation-core/provider files, tests, and build metadata; GitHub currently reports them as not mergeable cleanly.
- Do not merge these PRs blindly or stack their patches without source-level reconciliation.
- Build 57 is the latest candidate by version/branch history, but it is not accepted as a baseline until the bridge regression is repaired and the integrated build passes.

## 4. Existing implementation inventory

- Android: Kotlin, Jetpack Compose, MapLibre, foreground location service.
- Local data: read-only Riyadh SQLite database copied from a pinned Hamed Smart Delivery release and verified in CI.
- Cluster discovery: local restaurant cluster ranking using mapped density, priority tiers and distance. It must not be described as live order demand.
- Routing: current navigation candidate uses the public OSRM demo endpoint. This has no production SLA and does not guarantee complete Riyadh turn restrictions, U-turns, or legal connectivity.
- Bridge: WebSocket client to the Render service, pairing flow and acknowledgements are present on main.
- Tests: `DriverCoreTest`, `ClusterRankerTest`, `SmokeTest`; V3 candidate adds `NavigationCoreV3Test`.
- CI: unit tests, debug APK build, package/signature validation, database integrity/hash checks and artifact upload.

## 5. Approved product scope

### Navigation and diagnostics
1. Record every raw GPS fix and every downstream filter/map-match/arrow/camera/route decision, including tiny fluctuations and rejected points.
2. Diagnose and fix wrong-carriageway and parallel-road snapping using direction, trajectory, confidence, road topology and legal connectivity.
3. Add `fit_route` camera framing without changing route or driver position; suspend follow camera until explicit resume/recenter.
4. Smart Black Box with bounded encrypted local buffering, upload/retry, privacy controls and offline-safe operation.
5. Automatic anomaly detection and incident bundles with pre/post-event context.
6. Map-based session replay and correlated event timeline.
7. Evidence-based probable root-cause reports, confidence and reversible repair proposals.
8. Diagnostic health dashboard and safe non-destructive remote test mode.

### Remote-managed architecture
- Keep a stable native Android shell for Android lifecycle, permissions, GPS foreground service, MapLibre/device integration, secure storage/networking and a constrained runtime.
- Remotely manage versioned declarative UI, workflows, rules, preferences, data/content and compatible modules through Render.
- Verify signatures/integrity, compatibility and schema; stage updates; activate atomically; preserve last-known-good; support staged rollout, audit and rollback.
- Expose explicit capability APIs rather than unrestricted remote code execution.
- Document platform boundaries: new native code, permissions, services, libraries and OS integrations may still require APK updates. Do not promise arbitrary no-reinstall updates.

### Intelligence and product features
1. Restaurant-cluster selection that transparently balances expected opportunity evidence, travel time, distance, road complexity, cluster size/variety, accessibility and data freshness.
2. Automatic learning from app-local selections, corrections and outcomes; user can pause, resume or reset learning.
3. Opportunity/hotspot estimates only from legitimate, available data; distinguish measured facts from predictions and never invent live order demand.
4. Proactive navigation fault prevention.
5. Unified control/diagnostics dashboard.
6. Hands-free Arabic/English assistant with safe command authorization.
7. Remotely managed modular app configuration/workflows/UI/data.
8. Battery/network/storage/offline economy mode.

### Autonomy and safety policy
- Automatically execute low-risk, reversible actions within explicitly granted app capabilities.
- Explain important recommendations and record evidence, confidence, policy version, action, result and rollback.
- Require explicit user approval for sensitive/high-impact actions.
- Never autonomously perform financial transactions, accept/cancel orders, contact third parties, share private data, change account/security settings, grant Android permissions, or install/replace native application code.
- Learning is automatic by default and can be paused/disabled/reset; it cannot silently rewrite native code or deploy risky behavior.

## 6. Phased delivery and gates

### Phase 0 — Audit and baseline (current)
- Complete repository/branch/PR/CI/source inventory.
- Select an isolated candidate branch and preserve main.
- Reconcile Build 57 navigation with the existing Render/ChatGPT bridge.
- Establish baseline tests and artifact provenance.

### Phase 1 — Navigation and bridge integrity
- Restore bridge connection and existing supported commands on the V3/Build 57 navigation candidate.
- Add `fit_route` as a camera-only action with an explicit route-overview mode and follow-resume behavior.
- Add unit tests for route bounds/padding and camera mode transitions.
- Preserve existing `draw_route`, `route_preview`, `recenter_map`, dashboard and acknowledgement semantics.
- Investigate wrong-carriageway matching; add focused regression tests before modifying ranking or reroute logic.
- Require successful CI and real-device tests before merging to main.

### Phase 2 — Diagnostic event pipeline and Black Box
- Define versioned event schema, sequence numbers and monotonic timestamps.
- Capture every raw point and every downstream decision; mark gaps/drops explicitly.
- Implement bounded encrypted local ring buffer, privacy filtering, batching and offline retry.
- Keep diagnostic writes non-blocking and navigation-independent.

### Phase 3 — Detection, replay and reports
- Add anomaly detectors and pre/post-event incident bundles.
- Build map timeline/replay, health dashboard and safe diagnostic tests.
- Generate evidence-backed probable-cause reports and reversible repair proposals. Build 58 includes conservative allowlisted GPS and route-failure advice plus a non-destructive local self-check; broader route/network root-cause reports remain open.

### Phase 4 — Remote-managed runtime
- Specify package manifest, module schema, capability API, signing, compatibility, staging, atomic activation, rollback and offline behavior.
- Implement remote configuration/workflows first; add declarative UI only within the runtime's tested scope.
- Publish capability matrix separating remote-only changes from APK-required changes.

### Phase 5 — Intelligence and learning
- Build explainable cluster scoring that balances opportunity evidence, time and distance.
- Add local learning with pause/reset controls, baseline comparison and drift protection.
- Add hotspot estimates only after legitimate data-source validation.

### Phase 6 — Voice, dashboard and resource optimization
- Add Arabic/English voice command interface and safe action policy.
- Complete unified operations dashboard and resource economy mode.

### Phase 7 — End-to-end validation and release
- Run regression suite, offline/network-loss, storage/battery, remote rollback and permission tests.
- Perform safe real-device road tests for GPS, parallel/divided carriageways, route overview and rerouting.
- Verify APK package/signature and database contents; retain build artifacts and test evidence.
- Do not label release production-ready until routing provider licensing/SLA, privacy review, secure release signing and field validation are complete.

## 7. Non-negotiable quality rules

- Preserve a known-good branch and work in isolated feature branches.
- Never merge overlapping navigation PRs blindly.
- Every phase requires automated tests and an inspectable CI run.
- Never report a feature as implemented based only on documentation or a successful compile.
- No live demand claims without an authorized, reliable data source.
- Diagnostic collection must be bounded, encrypted, privacy-filtered and non-blocking.
- Core navigation must continue safely when AI, Render, network or diagnostics are unavailable.
- Test on a real device while stationary/safely parked; do not interact with the phone while driving.


## 8. Implementation status — 2026-12-20

This section distinguishes code present on the integration branch from verified release behavior.

| Workstream | Current implementation state | Remaining gate |
|---|---|---|
| Build 57 + ChatGPT bridge | Bridge pairing, WebSocket, heartbeat and app command handler restored; `fit_route` added as camera-only overview. | Merge conflict reconciliation, CI on final integrated head, device/Render command round-trip. |
| GPS Black Box | AES-GCM AndroidKeyStore encryption, user-configurable 1–8 MB local ring buffer, bounded writer queue with drop counter, schema version, monotonic sequence/time, raw fixes, precise filter decisions, filtered fixes, read/decrypt API, pause/reset UI. | Device test for key persistence, retention under sustained logging, storage failure behavior and export policy. |
| Diagnostic events | Route changes with sampled geometry, navigation matches, bridge command names, camera poses, provider/runtime health. | Add missing event correlation and verify replay completeness on real sessions. |
| Map session replay | MapLibre replay line and cursor with a timeline scrubber for raw, filtered and road-matched GPS tracks. | Validate long sessions, gaps, app restarts and route changes; add synchronized raw-vs-filtered comparison. |
| GPS anomaly detection | Deterministic warnings for repeated rejects, impossible jumps, mock/invalid fixes and degraded accuracy; conservative reversible suggestions are surfaced in the diagnostics panel. | Tune thresholds with real Riyadh GPS traces; add navigation-provider and route topology anomaly rules. |
| Wrong-carriageway prevention | V3 route matcher has heading/continuity penalties; OSRM candidate selection now scores reliable origin heading and snapped start; origin bearing tolerance tightened. | Not a guarantee. Requires field tests on divided roads and a routing provider/road graph with reliable turn restrictions. |
| Cluster ranking | Mapped restaurant/brand evidence balanced with a clearly labelled distance-derived urban ETA. No live demand is claimed. | Road-network travel time/complexity and genuine opportunity data remain unavailable; do not present predictions as live orders. |
| Local learning | Bounded per-cluster aggregate counters, small score adjustment, user pause/reset controls, and remote feature disable. | Validate with usage; provide a stronger explanation/consent screen before collecting broader outcomes. |
| Remote configuration | Render serves versioned HMAC-signed JSON; Android verifies integrity/compatibility, caches offline, prevents rollback, and renders safe remote workflow buttons for fit-route, recenter and dashboard from a strict local allowlist. | Test on a paired phone; dynamic declarative UI modules, staged activation and rollback remain. No remote native code execution. |
| Resource economy | User toggle reduces GPS and compass sampling; screen-awake is limited to active work/navigation; offline map download is Wi-Fi-only; diagnostics storage is user-bounded. | Battery/data measurements on target handset and offline route behavior. |
| Voice | Existing Arabic/English TTS navigation guidance remains. | Voice input/command recognition is not implemented; it requires explicit microphone-permission approval. |
| Release | Build 58 is merged into main; Android CI run 274 completed successfully, including unit tests, APK build/signature verification and embedded Riyadh DB verification. | Secure production release signing, paired-device Render config verification and real-device/road tests remain. |

### Current hard limits

- The OSRM public demo remains a best-effort routing source, not a production SLA or complete legal-road guarantee.
- The local Riyadh database describes mapped restaurants and clusters, not live order volume.
- Diagnostics remain local and encrypted; no location trace is uploaded automatically.
- Remote configuration can change only declared, validated settings/feature flags. New native Android capabilities still require an APK update.
- A successful CI build does not substitute for road testing on the user's phone.


## 9. Implementation checkpoint — 2026-12-20

Implementation is underway on isolated branch `feature/promise-runtime-phase1`; `main` has not been modified. The remote experience runtime, declarative Compose renderer, signed package fetch/cache, capability model validation, structured location/time/diagnostic results, remote map zoom, and route-overview-before-navigation flow have been added. The backend feature branch `feature/remote-experience-api` adds the signed package endpoint and capability registry.

Automated evidence:
- Android run `50654932279` succeeded at commit `1c62fdb6cd14156f5cc396364ab521b22ba9def9`, including unit tests, APK build, signature/package checks, and Riyadh database verification.
- Backend run `50655042404` succeeded, including Python compile and API unit tests.
- Android commits after `1c62fdb6` were still undergoing CI at the time of this checkpoint.
- Backend branch has not been merged into the Render service branch or deployed.
- No physical-device test has yet been completed; therefore no feature in this checkpoint is claimed as field-verified or release-complete.

Next gates: finish and pass CI on the latest Android head; deploy the backend API only after its PR is reviewed; then run correlated phone/backend tests. Continue with screenshot capture/retrieval, remote timer/workflow engine, staged activation/rollback, full capability integration, offline recovery, and the remaining physical-device acceptance tests.


## 10. Implementation continuation — 2026-12-20

Remote UI package delivery is now staged and previewable; full-home replacement requires explicit in-app activation. A bounded local lifecycle audit was added. The existing five-minute hotspot timer is exposed through authenticated start/stop commands, preserving the existing 15-minute exclusion behavior. The Android bridge now supports accepted/overview/completed/failed acknowledgement phases, and route requests distinguish the overview stage from navigation start.

Backend PR #1 was merged and its Render deployment `dep-dck0r3nf3r2c7395rsag` reached `live`. A follow-up backend PR for phase-aware acknowledgements is in progress and must be deployed before the new phase lifecycle can be relied upon.

CI found and corrected a Compose signature ordering issue and a missing Kotlin return in staged activation. The current branch head after acknowledgement/route changes remains under CI; do not use the earlier successful builds as proof for the latest commit. Still no physical-device acceptance run, final APK release, or completion claim.


## 11. Assistant relay and safety gates — 2026-12-20

The existing GitHub Actions command relay on the gateway's `chatgpt-relay` branch is the assistant-readable command path: it posts a command to Render, polls its status, and prints the structured device result in the workflow log. The relay is compatible with the newly deployed phase-aware backend. It has not yet been tested with the Build 59 app installed on the physical phone.

Remote home replacement is staged for preview and requires explicit activation. The active package is marked healthy only after its first render; an unconfirmed activation rolls back to the last known-good package or the built-in app. A rollback button and authenticated rollback command are available. Route previews now cancel when superseded, cancelled by the user, or when the app leaves the foreground; the route command completes only after navigation actually starts.

Render deploy `dep-dck0um4s728c73cb8jd0` for backend commit `59588d58aa2d88ee7d0ba73dfe43f1807b323ece` reached `live`. Android build candidate is versionCode 59 / versionName 2.0.0-build59. The last successful Android run `50656371572` passed at commit `af1e8829`; later health-check/foreground-cancellation commits still require a final CI pass.

Still not complete: screenshot consent/capture/private retrieval, a sandboxed native feature-module runtime, central audit storage, and physical-device acceptance testing of every new capability. Do not call the promise file complete until these are either implemented and tested or explicitly scoped out by the user.
