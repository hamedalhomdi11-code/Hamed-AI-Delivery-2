# Known Issue: Wrong-Carriageway Rerouting

**Project:** Hamed AI Delivery 2  
**Status:** Recorded for investigation and implementation; NOT fixed or verified yet.  
**Priority:** High — incorrect navigation direction can send the driver toward an opposing carriageway.

## Field observation

During a real-world navigation test, the driver was following the route to a destination. A delivery request arrived on a second phone, and the driver changed course by following Google Maps on that second phone. Hamed AI Delivery 2 then began to reroute / rematch the driver's position.

At that point, the app appeared to snap the navigation arrow or route to the nearby carriageway in the opposite direction and instructed the driver to move that way, even though the driver was physically travelling forward on the current carriageway.

The driver expects the app to keep him on the carriageway and direction he is actually travelling, then find a legal way to reach the destination. It must not treat a geographically close opposing carriageway as the correct route merely because it is nearby.

## Required behavior

1. Preserve the driver's current, physically plausible carriageway and direction of travel when recalculating a route.
2. Do not select a nearby opposing carriageway solely because it is the closest road geometry to the GPS point.
3. Use heading/bearing, speed, recent GPS trajectory, road-segment direction, one-way restrictions, and legal connectivity when matching the position to a road.
4. When the destination is on the opposite side or cannot be reached directly from the current carriageway:
   - continue forward when that is the legal and sensible option;
   - calculate the nearest legal U-turn, turnaround, interchange, or connected route;
   - compare legal alternatives and choose a suitable route, not an illegal cross-over or reverse-direction instruction.
5. Respect one-way roads, divided highways, medians, barriers, turn restrictions, and actual graph connectivity. Never route across a median or between disconnected carriageways.
6. Keep the map camera behavior stable during rerouting; do not unexpectedly recenter the viewport if the existing navigation requirement is to keep the camera position stable. Update route and arrow only as appropriate.
7. Keep the existing GPS outlier filtering and stable arrow behavior intact. A fix for wrong-carriageway matching must not reintroduce jitter, random jumps, stale locations, or off-route arrow drift.
8. If GPS heading is unreliable at low speed or while stopped, use a short history of accepted fixes and road topology rather than making a direction decision from one noisy bearing. Avoid abrupt snapping between parallel/opposite road segments.

## Engineering investigation

- Inspect the current road-matching / map-matching implementation and reroute trigger.
- Identify whether candidate road segments are ranked mainly by point-to-line distance.
- Add direction-aware candidate scoring using heading compatibility and recent movement, with sensible confidence thresholds.
- Ensure candidate segments are connected legally to the route graph and obey directionality / turn restrictions.
- Add hysteresis or a confidence window so the matched carriageway does not oscillate between parallel roads.
- On a genuine deviation, compute a legal route from the accepted current segment / direction. Do not force a snap to the opposite carriageway.
- Distinguish a real U-turn from a noisy GPS bearing reversal.
- Log or expose diagnostic details for accepted road segment, rejected opposite-direction candidates, heading confidence, and reroute reason, without exposing secrets or excessive personal location history.

## Acceptance tests

1. **Parallel opposite carriageways:** GPS is closer to the opposite carriageway by a small amount, but trajectory and heading show the driver is travelling forward on the current carriageway. The app must remain on the correct carriageway.
2. **Destination across a divided road:** The app must continue along a legal route and guide to a legal U-turn / interchange / connection; it must not tell the driver to cross the median or drive against traffic.
3. **Driver changes route externally:** After the driver follows a different legal road using another navigation app, Hamed AI Delivery 2 must rematch to the actual direction of travel and calculate a legal route from there.
4. **Actual U-turn:** When the driver really performs a legal U-turn, the app should recognize the changed trajectory after sufficient reliable fixes and then update the route.
5. **Stopped / low-speed GPS noise:** A noisy or unstable bearing must not flip the selected carriageway.
6. **GPS outlier:** A single anomalous point must not cause a jump to a parallel/opposite carriageway or trigger a false reroute.
7. **Camera stability:** Rerouting must preserve the agreed camera/viewport behavior.
8. **Regression:** Existing stable arrow, GPS filtering, fresh-fix handling, route drawing, and ordinary off-route rerouting must continue to work.

## Important distinction

Recent GPS work addressed stale last-known / persisted locations and filtering of anomalous fixes. Those changes are not proof that wrong-carriageway selection is fixed. This issue is separate and requires code inspection, implementation, and real-device road testing.

## Test report template

For each reproduction, record:
- road / intersection and approximate test conditions;
- actual direction of travel;
- displayed arrow direction and selected carriageway;
- route instruction given by the app;
- whether the road is divided / one-way and where the nearest legal turnaround is;
- whether GPS accuracy, speed, and bearing were reliable;
- screenshot or short screen recording if safely captured while stopped.

**Safety:** Never inspect or operate the phone while driving. Perform observations and capture evidence only when safely stopped.


---

## Issue 2 — Missing route-overview / fit-route bridge command

**Status:** Recorded; not implemented or tested yet.

### Confirmed location of the gap
- The Render bridge service and GitHub Actions relay are already functioning for supported commands. A `draw_route` command successfully reached the phone and the route appeared in Hamed AI Delivery 2.
- The missing capability is in the Android application command handler, specifically the bridge command handling in `MainActivity.kt`.
- The inspected handler supports `draw_route` / `route_preview`, `recenter_map`, `show_dashboard`, and `fuel_estimate`; it does not currently support `fit_route` or an equivalent route-bounds camera action.
- Therefore, sending `fit_route` to the current installed build would be rejected as unsupported by the app. This is not currently identified as a Render-service or transport-channel failure.

### Required behavior
Add a new app-side bridge action named `fit_route` that adjusts the camera to show the complete active route from origin/current route start to destination, using route geometry bounds and suitable padding for UI overlays.

It must not behave like `recenter_map`: do not center specifically on the driver's current location. Preserve the route, driver arrow, and navigation state. Prevent the active follow-camera loop from immediately overriding the overview; use an explicit route-overview camera mode or equivalent state. Define how/when normal follow mode resumes (for example, on explicit recenter/follow action).

### Acceptance tests
1. With an active route, `fit_route` displays the full route within the visible map area.
2. It does not move the map center to the driver's current position as a recenter operation.
3. The follow-camera loop does not immediately zoom back in or override the overview.
4. Driver arrow, route geometry, destination marker, and navigation remain intact.
5. Explicit recenter/follow restores normal driver-follow behavior.
6. Existing `draw_route` and `recenter_map` behavior remains unchanged.

**Implementation boundary:** This requires an Android app code change and a new APK build/install. No Render or relay change is indicated by the current inspection unless later testing reveals a separate protocol issue.


---

## Issue 3 — Remote configuration, repair, and feature extensibility

**Status:** Recorded as an architectural requirement; not implemented or validated.

### User's requested outcome
The user wants Hamed AI Delivery 2 to be remotely configurable, repairable, and extensible through the existing Render connection, so routine fixes and new capabilities do not always require downloading and reinstalling a new APK.

### Technical distinction
The current Render bridge is a command/communication channel; it is not currently a mechanism for rewriting the installed Android application.

Remote changes can be supported for capabilities deliberately designed to be server-driven, such as:
- Configuration and feature flags.
- Business rules, thresholds, routing preferences, categories, and content/data.
- Server-side services and APIs.
- Downloadable web-based UI/content where appropriate.
- Carefully designed remote workflows interpreted by a stable app-side runtime.

Changes that normally still require an APK update include:
- New or changed native Android code and screens.
- New Android permissions, manifest declarations, or OS integrations.
- Changes to native GPS/location service behavior, background execution, device sensors, or native map SDK integration.
- New native libraries or capabilities not already included in the installed app.

Do not assume that Render can safely or legally deliver arbitrary executable code into the app. Any dynamic module/plugin mechanism must be explicitly designed, sandboxed, authenticated, signed or integrity-checked as appropriate, versioned, permission-limited, and compatible with Android and applicable app-distribution policies. Avoid an unrestricted remote-code execution design.

### Required architectural direction
Design a hybrid remote-update architecture:
1. Keep a small, reliable native Android core for permissions, GPS, background services, map SDK, device integrations, secure storage, and the update/runtime manager.
2. Move suitable business logic, rules, data, and service behavior to backend APIs controlled through Render.
3. Make suitable screens and workflows server-driven or web-based so they can be updated without replacing the APK, where performance, offline behavior, and platform rules allow.
4. Add versioned remote configuration, feature flags, health checks, compatibility checks, staged rollout, rollback, audit logs, and a safe offline/default mode.
5. Provide a clear capability matrix identifying which changes are remote-only and which require a new APK.
6. Preserve user data and navigation state during configuration refreshes; never let a remote update silently break active navigation.

### Acceptance tests
1. A supported configuration/rule fix can be published on the backend and applied by the installed app without reinstalling.
2. A server-driven screen/workflow change can be delivered remotely within the defined supported scope.
3. Incompatible or invalid remote configuration is rejected and the last known-good configuration remains active.
4. The app works safely when Render/network is unavailable, using cached configuration and native fallback behavior.
5. Remote changes are authenticated, versioned, logged, reversible, and limited to explicitly supported capabilities.
6. The documentation clearly states when a native APK update is still required.

**Implementation boundary:** This is a planned architectural capability, not something the current bridge already provides. It requires deliberate Android app and backend design; some future feature additions can be remote-only, but not every possible Android feature can be added remotely without an APK update.


### User clarification — strict no-reinstall objective (2026-12-20)

The user explicitly rejects an architecture that routinely falls back to asking them to install a new APK for more complex changes. The target requirement is a remotely managed application with the broadest practical ability to repair, modify, and add features through Render, without reinstalling the app.

Treat **no APK reinstall** as a primary design objective, not merely a convenience for configuration changes. Investigate a highly modular, remotely managed architecture before proposing any reinstall-dependent workflow. Maximize remote extensibility for UI, workflows, business logic, rules, data, and backend capabilities; expose a documented remote capability/plugin interface where technically and policy-compliantly possible.

**Important feasibility boundary:** Do not promise literally arbitrary modification of every part of an installed Android app without reinstall. Android does not grant a backend service the ability to replace the installed APK's native code, manifest, permissions, or privileged OS integrations at will. Dynamic code loading and downloadable modules are constrained by Android security and app-distribution policies, and must be assessed against the app's distribution channel and current platform rules. A design can minimize or avoid reinstall for a large, explicitly defined set of changes, but absolute zero-reinstall support for every conceivable change cannot be guaranteed.

Before implementation, produce a concrete architecture and capability matrix that:
- Maximizes remote-only changes and makes them the default path.
- Identifies all app capabilities that must be anticipated and included in the initial native shell/runtime to avoid future APK changes where possible.
- Defines secure module/workflow loading, signing/integrity, permissions, compatibility, staged rollout, rollback, offline behavior, and auditability.
- Lists unavoidable platform limits plainly, without disguising them as Render limitations.
- Does not claim the requirement is fully achieved until tested on the installed app.


### Refined architecture proposal from user — fixed native shell, remotely editable internal program files

The user clarified the intended design: keep the installed Android base application / shell stable and make it a runtime that reads the program's operational components from internal files that can be updated remotely. The user expects the app's workflows, database/content, business logic, and much of the UI to be driven by those editable files, with the fixed shell responsible for loading and running them.

This is the preferred architecture to investigate and design:
- **Stable native shell/runtime:** Android lifecycle, permissions, GPS/location foreground service, map SDK/device integration, secure networking, local file storage, update manager, and a constrained runtime/interpreter.
- **Remote-managed application package:** versioned UI definitions, declarative screens, workflow definitions/state machines, business rules, feature manifests, routing preferences, data schemas/migrations where safe, and content/catalog data.
- **Render control plane:** publish signed/versioned packages, distribute manifests and assets, manage feature flags, rollout cohorts, health/compatibility checks, rollback, and audit history.
- **Local execution:** download to a staging directory, verify authenticity/integrity and compatibility, validate schemas, then atomically activate the package; retain last-known-good package and cached data for offline use.
- **Extensibility:** define explicit capability APIs that remote workflows/modules can call (e.g. map operations, route requests, cluster lookup, notifications) rather than granting modules unrestricted device access.

Important distinction: editable internal files can drive data, declarative UI, rules, and workflows, and a preinstalled interpreter can support a deliberately designed extension language. They cannot automatically turn arbitrary downloaded Kotlin/Java/native binaries into unrestricted new Android capabilities. New native OS permissions, services, libraries, or APIs absent from the fixed shell may still be impossible to add without an app update. Any downloaded executable/script content must be reviewed against Android security and the app's distribution-policy requirements; do not implement arbitrary remote code execution.

**Next design deliverable:** a concrete architecture and file/package format for Hamed AI Delivery 2, including the stable shell's capability API, remotely editable package structure, module limits, signing, staged activation, rollback, offline mode, and a matrix of which changes can be made through Render without reinstalling. No implementation or test has yet been completed.


---

## Issue 4 — Remote diagnostic system / always-on flight recorder

**Working name:** Hamed AI Diagnostic & Flight Recorder  
**Status:** Recorded as a required subsystem; not implemented or tested yet.

### User's requested outcome
Build an independently managed diagnostic/observability subsystem inside Hamed AI Delivery 2, connected to the app and remotely manageable through the existing Render control plane. It should continuously capture enough structured evidence to diagnose faults even when the user can only describe the symptom briefly (for example, “the app took me off route” or “the arrow pointed the wrong way”).

The subsystem should act as the app's health monitor, diagnostic doctor, and black box. It should support remote configuration of diagnostic levels, extraction/query of records, analysis, and controlled remediation workflows.

### Required diagnostic coverage
Capture timestamped, correlated events for:
- Raw location fixes as received from Android location providers: provider, timestamp, latitude/longitude, horizontal accuracy, speed, bearing/heading, altitude where available, mock/stale flags, and permission/provider state. Preserve distinction between raw measurements and app-filtered/accepted position.
- Every location filtering and map-matching decision: accepted/rejected fixes, rejection reason, confidence, snapped road/segment identifier where available, direction match, candidate road alternatives, and why a candidate was selected.
- Navigation state transitions: route requested/received/updated, route geometry/version, route progress, off-route detection, reroute trigger, reroute alternatives and selected route, one-way/legal-connectivity decisions where available, destination/arrival state, and camera/follow-mode changes.
- Driver arrow and camera state: rendered/target coordinates, heading, bearing, zoom, tilt, follow state, route overview state, and timing of updates.
- Bridge and remote-control events: command ID/type, received/validated/executed/rejected status, timestamps, acknowledgement/error, app/backend connectivity, configuration/module version.
- App health/performance: crashes, handled exceptions, ANRs where observable, service restarts, memory pressure, battery state/consumption indicators where available, network loss/latency, queue/backlog, and storage pressure.
- Relevant app actions and state transitions sufficient to reconstruct a timeline, including app version, device/OS metadata at an appropriately minimized level, and diagnostic correlation/session IDs.

### Required remote capabilities
- Remotely enable/disable diagnostic categories and set sampling/verbosity levels.
- Query and export time-bounded diagnostic sessions and timelines through authenticated access.
- Run safe diagnostic reports and compare raw GPS, filtered GPS, map-matched position, route geometry, and rendered arrow/camera state.
- Detect anomalies automatically (GPS jumps, stale fixes, heading reversals, parallel/opposite carriageway snaps, route oscillation, unexpected reroute loops, bridge command failures, and repeated service restarts).
- Generate a probable root-cause report with evidence, confidence, and recommended corrective action.
- Support remotely managed diagnostic rules and alert thresholds.
- Support controlled, reversible remote remediation only through explicitly approved app capabilities; record the before/after state and outcome.

### Proposed additions that increase value
1. **Event timeline / replay:** reconstruct a navigation session on a map from timestamped raw GPS, accepted GPS, matched road, route, reroute, arrow, and camera events.
2. **Automatic incident bundles:** when an anomaly is detected, preserve a bounded pre-event and post-event window so the lead-up and aftermath are not lost.
3. **Diagnostic health dashboard:** show device/app connectivity, GPS quality, route-match confidence, navigation state, app version, service health, log backlog, and last successful upload.
4. **Remote test mode:** execute non-destructive checks of GPS freshness, permissions, providers, route engine, bridge, and configuration compatibility.
5. **Regression signatures:** compare new incidents with known issues and previously fixed failures to detect recurrence.
6. **Safe repair proposals:** prepare a proposed config/rule adjustment, explain its expected effect, request authorization where needed, roll out gradually, and automatically roll back if health checks fail.

### Privacy, safety, and reliability requirements
“Always recording” means continuous structured diagnostics, not indiscriminate capture of every byte or personal activity. Do not record microphone audio, unrelated app contents, passwords, tokens, message contents, or unnecessary personal data. Location history is highly sensitive: encrypt it in transit and at rest, restrict access to authenticated authorized operators, use short configurable retention with user-visible controls, and provide pause/delete/export controls as appropriate. Minimize or pseudonymize device identifiers. Never expose secrets in logs.

Use a bounded local ring buffer with disk quotas, priority levels, upload batching, retry/backoff, and Wi-Fi/mobile-data controls. Preserve high-value anomaly evidence when storage is constrained. Continue safe navigation if diagnostics or Render are unavailable. Clearly indicate when logging is paused, sampled, delayed, or unable to upload.

Because Android restricts background work and location collection, continuous location diagnostics must operate only within the app's legitimate location permission and foreground-service model, with clear user awareness and platform-compliant notification/controls. Do not promise collection when OS permissions are denied or the app/service is forcibly stopped.

### Acceptance tests
1. A navigation test session produces a correlated timeline separating raw GPS, filtered GPS, map-matched road, route, reroute, arrow, and camera events.
2. An induced GPS jump and an opposite-carriageway snap are detected and retained with the relevant decision evidence.
3. A user can report a symptom in plain language and the diagnostic service can retrieve the corresponding session and produce an evidence-based root-cause report.
4. Remote diagnostic settings can be changed securely and the app reports the active policy/version.
5. Logs are bounded, encrypted, privacy-filtered, and continue to respect battery, data, and storage limits.
6. If Render/network is unavailable, local buffering continues within quota and later uploads without blocking navigation.
7. Remote remediation is authenticated, authorized, auditable, reversible, and cannot bypass native Android permission/security boundaries.

**Implementation boundary:** This is a new app + backend subsystem. The existing bridge can carry control commands, but it does not currently provide this diagnostic recorder, telemetry schema, replay, or root-cause analysis.


## 5. Approved diagnostic enhancements and exhaustive GPS/navigation event recording

**User approval:** The user explicitly approved all four proposed diagnostic enhancements:
1. Map-based session replay / event timeline.
2. Automatic anomaly detection.
3. Evidence-based diagnostic report and repair proposal.
4. Smart Black Box / bounded flight recorder.

### Exhaustive recording of position jumps and route recalculations

The user additionally requires that every GPS/position irregularity and every navigation reaction be recorded, including very small events as well as major incidents, so that intermittent defects can be diagnosed from evidence rather than guesswork.

Record each raw location update and each downstream decision as separate, correlated events. Do not silently discard a point from diagnostics merely because the navigation filter rejects it.

For every location event, capture where available:
- Unique event ID, session ID, monotonic and wall-clock timestamps, sequence number, provider/source.
- Raw latitude/longitude, reported accuracy, speed, bearing/heading, altitude, elapsed realtime, age/staleness, mock flag and provider/permission state.
- Previous raw point and delta: elapsed time, distance, calculated speed, bearing change, and accuracy change.
- Filtered/accepted position separately from raw position.
- Map-matched position and candidate road/segment IDs, direction, carriageway, match distance, heading agreement and confidence.
- Decision taken: accepted, smoothed, delayed, rejected, snapped, held, or used for rerouting; include exact reason and thresholds/rule version.
- Arrow target/rendered position and heading, route progress, camera target/bearing/zoom/tilt and follow/overview state when affected.

For every navigation recalculation, record:
- Trigger and cause (off-route, location jump, heading reversal, route deviation, destination change, manual command, network/route-engine response, etc.).
- Position and route version before and after the event.
- Previous route geometry/progress and newly calculated route geometry/progress.
- Candidate roads/routes considered, selected road/segment, direction and carriageway, legal connectivity/one-way checks, and why alternatives were rejected when available.
- Whether the route changed, whether the arrow jumped, whether the camera moved, and whether follow mode changed.
- Request/response timing, result status, errors, retry count and route-engine/provider metadata.

### Event granularity and reliability

- Record every received point and every relevant decision, not only events that cross a major-anomaly threshold. Keep tiny fluctuations and rejected points available for diagnosis.
- Preserve exact event ordering with monotonic timestamps and sequence numbers so a replay can reconstruct what the app knew at each moment.
- Use a bounded, encrypted local ring buffer with configurable retention and upload policy. Prioritize preserving the complete incident window, including pre-event context, when an anomaly is detected.
- Upload in batches with retry/backoff and configurable Wi-Fi/mobile-data policy. Diagnostics must never block navigation or cause route/arrow updates to stall.
- If storage or data limits require sampling or dropping low-priority records, explicitly record a gap/drop counter and reason; never present an incomplete trace as complete.
- Provide filters and zoom levels in the diagnostic viewer, but retain the underlying raw event detail for export and root-cause analysis.
- Correlate all records with app build, diagnostic policy/rules version, route session, bridge command IDs and device/OS metadata needed for reproduction, while minimizing identifying data and never recording secrets.

### Detection and diagnostic outcomes

Automatically flag and correlate even brief events such as:
- Single-point GPS spikes, small coordinate jumps, stale/reordered fixes, sudden accuracy degradation.
- Heading flips/reversals, speed discontinuities, implausible acceleration, oscillation between parallel roads or opposite carriageways.
- Arrow displacement/rotation discontinuities, map-match snaps, route-progress regression, off-route toggles, repeated or unnecessary reroutes.
- Route geometry changes without a clear trigger, camera/follow-mode jumps, and bridge command failures or delayed acknowledgements.

Each incident report should show the raw point(s), filtered point(s), matched road, route before/after, arrow/camera state, decision reason, confidence and supporting timestamps. Distinguish confirmed evidence from hypotheses; suggest a minimal reversible fix and a regression test. No automatic code modification or risky remediation without explicit authorization.

### Acceptance tests

- A deliberately injected tiny GPS fluctuation is present in the event log even if the filter smooths it and no reroute occurs.
- A deliberately injected large GPS jump records the raw point, filter decision, arrow response and any route recalculation with a common timeline.
- A wrong-carriageway snap records both carriageway candidates, heading/direction evidence, selected candidate and reason.
- Every route recalculation has a traceable trigger, before/after route version and outcome.
- Exported session replay can reconstruct the order of raw fixes, filter decisions, map matching, arrow changes, camera changes and reroutes.
- Any missing or sampled event range is explicitly marked; the system never claims a trace is exhaustive when records were lost.
- Diagnostic collection remains bounded, encrypted, privacy-filtered and non-blocking, and navigation continues offline if Render is unavailable.


## 6. Fifth approved feature: full-route map overview (Fit Route)

**User approval:** Add the full-route overview as the fifth feature alongside the four approved diagnostic capabilities.

### Required behavior
- Add a remotely callable bridge command, preferably `fit_route`, that adjusts the map camera bounds to show the complete active route from the driver's current position to the destination.
- This is a camera framing operation only: do not recalculate the route, change the destination, move the driver's GPS position, or recenter/zoom tightly on the current location.
- Include the full route geometry and both endpoints in the visible bounds, with suitable padding for the arrow, destination marker and UI overlays.
- Preserve the active navigation route, route progress, driver arrow, heading and navigation state.
- Temporarily suspend the automatic follow-camera loop while route overview is active, otherwise the camera will immediately zoom back to the driver and defeat the overview.
- Provide a clear way to return to normal follow mode, such as the existing recenter/follow control. When follow mode is explicitly restored, resume the normal camera behavior.
- Handle long routes, routes crossing the viewport, missing route geometry, and route updates while overview is active. If route geometry is unavailable, return a clear failure acknowledgement rather than pretending the overview succeeded.
- Record the command, camera bounds, route version, previous/new camera state, result and acknowledgement in the diagnostic flight recorder.

### Acceptance tests
- Calling `fit_route` displays the entire active route and both endpoints without changing the route or driver position.
- The follow-camera loop does not override the overview immediately.
- The arrow and route remain visible and navigation continues normally while the camera is in overview mode.
- Explicit recenter/follow restores normal navigation camera behavior.
- The feature works through the ChatGPT → GitHub relay → Render → Android bridge and reports an accurate acknowledgement.


## 7. User-approved intelligent product roadmap and operating policy

**User approval:** The user approved all eight proposed product-development areas and the three strategic capabilities below. These are approved requirements for planning and implementation; they are not yet implemented.

### 7.1 Autonomy and safe execution policy

The system must both recommend and execute decisions, not merely display suggestions.

- Automatically execute low-risk, reversible actions within explicitly granted app capabilities, such as refreshing data, changing safe display preferences, adjusting diagnostic sampling within configured limits, selecting a better nearby restaurant cluster, fitting the route overview, or recalculating a route when confidence and legal-road checks pass.
- For consequential or sensitive actions, explain the proposed action, expected effect, risks and rollback path, then request the user's explicit approval before execution.
- Never silently perform financial transactions, accept/cancel delivery orders, contact third parties, expose/share private data, change account/security settings, grant permissions, or install/replace native application code.
- Maintain an auditable decision record: context, evidence, confidence, action, policy/rule version, authorization basis, outcome and rollback status.
- Use confidence thresholds and safe fallback behavior. If evidence is insufficient or risk is elevated, ask the user or take no action.
- Every automatic change to app-managed settings/rules must be reversible, versioned and have a last-known-good rollback path. Native Android/security-sensitive changes remain outside remote autonomous execution.

### 7.2 Continuous learning

The user explicitly wants the app to learn automatically from use without asking for approval for each learning event, while retaining the ability to pause or disable learning.

- Learn from app-local usage and outcomes: selected/rejected cluster recommendations, actual travel time and distance, route choices, repeated GPS/navigation incidents, user corrections and explicit feedback.
- Adapt recommendation weights and app-managed preferences gradually; keep model/rule versions and explain material changes.
- Provide visible controls to pause/resume learning, reset learned preferences, and inspect the types of signals being used.
- Preserve privacy and data minimization. Do not infer or collect data from third-party delivery accounts or other apps without an authorized integration and explicit permission.
- Learning must not directly rewrite native code or silently deploy risky behavior. Candidate behavior changes are evaluated, tested against regression cases and reversible; sensitive/high-impact changes require user approval.
- Detect feedback loops and drift; retain a stable baseline and compare learned behavior against it.

### 7.3 Primary optimization objective: balance opportunity, time and distance

The intelligent cluster/area recommendation engine should optimize a transparent balance among:
- Expected delivery opportunity, using only available and legitimately sourced evidence.
- Travel time to reach the cluster.
- Travel distance and route complexity.
- Road legality, safety and accessibility.
- Cluster size, restaurant variety and relevance.
- Confidence and freshness of the underlying data.

Do not optimize only for nearest distance or make unsupported claims about live order demand. Display a suitability score with a short explanation, confidence/data freshness, and the main trade-offs. Allow the user to tune priorities later.

### 7.4 Approved product-development areas

The user approved the following proposed areas for the product roadmap:
1. Intelligent restaurant-cluster selection and ranking.
2. Learning from the user's actual app usage and corrections.
3. Opportunity forecasting / hotspot estimation, clearly labeled by confidence and limited to legitimate data sources.
4. Proactive navigation intelligence and GPS/map-matching fault prevention.
5. Unified app control and diagnostics dashboard.
6. Hands-free Arabic/English voice assistant with safe command handling.
7. Remote-managed modular architecture for app-managed UI, workflows, rules, data and feature configuration, within Android platform/security boundaries.
8. Smart resource/economy mode for battery, network, storage and offline operation.

### 7.5 Additional core intelligence principles

- Explain important recommendations and actions in plain Arabic, including why a cluster or route was selected.
- Distinguish measured facts, estimates and predictions; show confidence and data age.
- Prefer safe, reversible actions and preserve the user's final authority over sensitive decisions.
- Keep core navigation operational if AI services, Render, network connectivity or diagnostics are unavailable.
- Use staged rollout, health checks, regression tests and automatic rollback for remotely managed packages/configuration.
- Do not claim that the system learns actual delivery demand unless a reliable, authorized source of that demand is integrated.
