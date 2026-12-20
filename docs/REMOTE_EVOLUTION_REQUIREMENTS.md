# Hamed AI Delivery 2 — Remote Evolution & Full Experience Replacement Requirement

**Status:** Mandatory product requirement; not yet implemented or verified in Build 58.  
**Target repository:** hamedalhomdi11-code/Hamed-AI-Delivery-2  
**Target branch:** main

## User's full requirement

The user wants Hamed AI Delivery 2 to behave as a remotely evolvable application platform, not merely an app with a few remote settings or fixed commands. After the app is installed once and securely paired with its backend, the goal is to make changes remotely with no repeated manual APK reinstall for ordinary product evolution.

This requirement explicitly includes:

1. **Add new features remotely:** introduce capabilities that were not present as visible features in the current UI, where they can be implemented safely within the host's extension/runtime architecture.
2. **Replace the entire UI remotely:** replace the current screen design with a different design; change navigation, screen structure, icons, menus, cards, colors, layouts, and interaction flows.
3. **Change application behavior remotely:** update workflows, business rules, feature behavior, ranking logic, and configurable algorithms.
4. **Replace the app experience remotely:** the user may ask to replace the whole current app experience with a newly designed app experience, without manually reinstalling for every such product-level replacement. The intended experience is that the installed host can load and run a substantially different remotely delivered app experience.
5. **Operate as a continuous product:** version every remotely delivered package/configuration, preview changes, test compatibility, record an audit trail, support rollback, and keep the currently working experience available if an update fails.
6. **Safe autonomy:** automatically perform safe and reversible work; require explicit user approval for sensitive/high-impact actions, permission changes, security boundary changes, or actions with external consequences.

## Required architecture direction

Build a stable Android host/container with a versioned remote experience runtime. Prefer declarative UI definitions and sandboxed/allowlisted feature modules or workflows that the host can download, validate, and activate. Separate:
- remotely replaceable UI and navigation definitions;
- remotely delivered feature/workflow modules supported by the runtime;
- remotely configurable business rules and algorithm parameters;
- local native platform capabilities exposed through narrow, permission-checked interfaces;
- signed native application updates for changes that genuinely require Android code or platform integration.

The remote runtime must validate signatures/integrity, schema and compatibility, permissions/capabilities, resource limits, and module provenance before activation. It must support staged rollout, health checks, version pinning, atomic activation where feasible, rollback, and a persistent local recovery path.

## Critical platform boundary — do not misrepresent

A normal Android application cannot silently replace its installed package with a different Android application/package or arbitrarily replace native executable code without platform/security controls. Therefore:
- The product-level goal is to replace the **in-app experience** remotely through the installed host/container, including a radically different UI and supported feature set.
- Changes requiring new native Android code, new privileged permissions, or a different installed package must use a properly signed, OS-managed update/install flow and any required user approval.
- Do not promise literal replacement of the Android package without installation, and do not bypass Android security using arbitrary remote code execution.

## Acceptance tests required before calling this complete

1. From the paired backend, publish a new screen layout and verify the installed app displays it without reinstalling.
2. Publish a completely different navigation/UI experience and verify it replaces the previous experience remotely.
3. Publish and activate a new supported feature module not previously exposed in the UI; verify it works without reinstalling.
4. Change a business rule/ranking parameter remotely and verify deterministic behavior changes with an audit record.
5. Simulate an invalid, incompatible, tampered, or crashing update; verify rejection or automatic rollback and recovery to the last known-good experience.
6. Verify permission boundaries and user approval for sensitive capabilities.
7. Verify the app can recover after network loss, backend outage, or interrupted download.
8. Demonstrate clearly which changes are remote-runtime updates and which require a signed native APK update.

## Current implementation truth

Build 58 has a limited bridge, signed remote configuration, and allowlisted workflows. It does **not** yet implement the full remote UI/feature runtime described here. Do not describe this requirement as complete until the acceptance tests above pass on a physical Android device paired with the live backend.

## Bidirectional remote operation and visual screen feedback (new mandatory requirement)

The remote architecture must provide a documented, authenticated, bidirectional operational loop:

1. ChatGPT/operator tools can inspect the GitHub repository and the Render service configuration, deployment state, health, logs, and approved diagnostics.
2. The installed Android app maintains an authenticated connection to Render and sends structured device/app state and command acknowledgements.
3. Authorized commands travel from the backend to the paired phone over the authenticated device channel; the phone validates each command against an explicit allowlist, executes only supported actions, and returns a result/acknowledgement.
4. **Visual feedback:** the app must be able to capture screenshots of its own visible app UI and securely upload them to the backend. The backend must make an authorized, retrievable review artifact available through the GitHub-connected workflow so the operator/ChatGPT can inspect the actual screen, compare it with the requested state, and diagnose UI problems.
5. Each screenshot/diagnostic artifact must include timestamp, app/build version, screen identifier, capture reason, and correlation/request ID. Keep retention bounded, provide deletion/retention controls, encrypt transport and storage, and avoid collecting unrelated personal content.
6. Screen capture must respect Android platform rules. Capturing the app's own rendered UI should be preferred. Capturing other apps/system-wide content requires Android MediaProjection consent and the required foreground-service behavior; never bypass OS consent or capture secretly.
7. GitHub must not become a public dumping ground for private screenshots or device data. Use private, access-controlled artifacts or encrypted object storage with short-lived authorized links; expose only the minimum metadata/pointer in GitHub when appropriate. Verify repository visibility and access controls before storing any image there.
8. The operator must be able to request a screenshot/diagnostic capture as a command, receive a correlated completion status, and inspect the resulting image. Add an explicit user-visible privacy indicator/consent control for visual capture and a safe pause/disable option.

## Current implementation audit — visual feedback

The current `HamedBridgeClient.kt` supports a persistent authenticated WebSocket, receiving allowlisted command messages, sending structured state, and acknowledging commands. The current gateway `main.py` exposes authenticated command submission/status and device-state endpoints. However, the inspected Android source and repository tree do not show an implemented screenshot-capture/upload pipeline or a screenshot retrieval/review workflow. Therefore this visual feedback requirement is **not implemented or verified** in the current Build 58; it is a required next engineering milestone, not a current capability.


## Universal assistant-accessible capabilities and real-world context (new mandatory requirement — 2026-12-20)

The user requires that, when they ask the assistant to retrieve or act on information such as the phone's current location, current local time, an image/screenshot, or another device/app datum, the system provide a real, authorized, inspectable path to that information rather than merely reporting that the phone is connected.

### Required capability gateway

1. Implement a documented capability registry/API exposed through the authenticated Render bridge and the approved ChatGPT/operator integration. It must list each capability, its input schema, permission level, freshness guarantees, result schema, and whether it is currently supported on this device/build.
2. **Precise device location:** provide a user-authorized location request that returns latitude/longitude, accuracy radius, timestamp, provider/source, permission state, and freshness. Handle Android location permissions and background-location restrictions transparently. If permission is missing, location is stale, or GPS is unavailable, return a structured failure reason; never substitute a guessed neighborhood or cached point without clearly labelling it.
3. **Local time and clock context:** expose the device's offset-aware local timestamp, time zone, and clock synchronization/status. Distinguish device time from server time and report both when relevant. The assistant may use an approved time utility independently, but must label the source and must not claim it came from the phone unless it did.
4. **Images and screen evidence:** support a request/response flow for an app screenshot or a user-selected image, with secure upload and retrieval, correlation ID, capture timestamp, build/screen metadata, and privacy controls. For system-wide capture, obey MediaProjection consent and foreground-service requirements. Do not capture secretly.
5. **Other device/app information:** define extensible, typed capabilities for approved data such as GPS diagnostics, network status, battery, app version, map state, route state, and user-approved files/images. Each capability must be least-privilege, allowlisted, auditable, and independently permission-gated where required.
6. **Assistant-readable results:** results must be retrievable through a connected, authenticated tool path in a format the assistant can actually inspect (structured JSON for measurements/state; image artifact for images). A healthy heartbeat or device_connected=true is not proof that data retrieval or command execution works.
7. **Truthful failure behavior:** every response must distinguish success, partial, unsupported, permission_required, stale_data, device_offline, backend_unavailable, and authorization_failed (or equivalent stable error codes). Include actionable diagnostics without leaking credentials or secrets. Never fabricate a location, timestamp, image, command result, or successful action.
8. **End-to-end acceptance tests:** from a real paired physical phone, request current GPS, device local time, app screenshot, and at least one other approved diagnostic; retrieve each through the assistant/operator integration; verify timestamp, permissions, accuracy/freshness, image readability, correlation IDs, and error handling. Test denied permission, disabled GPS, stale data, expired auth, offline phone, and backend outage.

## Automatic failure capture and requirements backlog (new mandatory operating rule — 2026-12-20)

During user-directed testing and operation, whenever the assistant cannot complete a requested task, a tool/API fails, a capability is missing, or the result is incomplete or unreliable, the failure must be captured as a new item in this requirements document/backlog without waiting for the user to ask again.

For every such item, record:
- date/time (with timezone when known);
- the user's requested outcome, summarized without unnecessary personal or sensitive data;
- expected behavior versus actual result;
- exact safe error/status and affected component (app, Android permission, bridge, Render, GitHub integration, assistant tool, or external service);
- whether the task was partially completed and what was not done;
- likely cause only when supported by evidence; otherwise mark it unknown;
- a concrete engineering requirement/fix;
- a reproducible acceptance test and verification status.

Keep this ledger append-only: do not silently overwrite or erase earlier failures. Group duplicate failures where appropriate but preserve each occurrence/date. Never record passwords, API tokens, pairing secrets, private keys, or unnecessary personal data. Do not claim a failure has been logged until the document commit is confirmed. If GitHub/document access itself fails, disclose that and retain the failure in the current conversation so it can be appended when access is restored.

### Initial failure entry — 2026-12-20

- **Requested outcome:** read the phone's exact current GPS location through the Hamed AI Delivery 2 / Render connection so the assistant could choose a nearby repositioning point and draw/start a route on the phone.
- **Expected:** authenticated device-state/location retrieval and, after user-directed confirmation as appropriate, a route command with a verifiable acknowledgement.
- **Actual:** the public Render health check had indicated a connected device, but the protected /v1/device request returned HTTP 401. No authorized assistant-side bridge command/API action or credential was available in the connected tool surface. The separate precise-location lookup also returned no result in that turn. Therefore exact GPS was not read, and no route was drawn or navigation started.
- **Evidence-based cause:** authorization/access path unavailable to the assistant in that session; the underlying phone GPS permission/state was not established. Do not conclude that the phone GPS hardware is faulty.
- **Required fix:** implement and expose a narrowly scoped, authenticated assistant/operator capability for requesting current device location and approved device actions, with secure delegated authorization, typed results, correlation IDs, permission/freshness metadata, and acknowledgements. Do not require the user to paste secrets into chat.
- **Acceptance test:** while the phone is paired, request its current location from the assistant integration; receive coordinates plus accuracy and timestamp; verify they match the device diagnostics; then issue a safe route-preview command and receive a correlated acknowledgement. Repeat with revoked permission and expired authorization and verify explicit structured failures.
- **Status:** requirement recorded; implementation not yet done or verified.

### Second failure entry — 2026-12-20 (request to select a repositioning destination and start phone navigation)

- **Requested outcome:** choose a nearby area with a strong likelihood of delivery requests, send a command to Hamed AI Delivery 2, draw the route on the phone map, and start navigation.
- **Context available:** local business search placed the phone's last known map reference essentially beside Bayt Al Shawarma in Al Hazm (search result distance 36 m). At 05:15 Riyadh time on Sunday, nearby listed businesses included 24-hour Falafel Time (about 790 m from that reference), 24-hour Shawarmer (about 941 m), and 24-hour McDonald's (about 271 m). Public listings and opening hours do not provide live HungerStation order volume, courier density, or guaranteed order probability.
- **Expected:** assistant chooses a sensible nearby cluster using verified current position and relevant demand signals, submits a route-preview/navigation command through the authenticated phone bridge, and confirms execution from the phone acknowledgement.
- **Actual:** Render service metadata was readable and showed the bridge web service exists and is not suspended. However, the connected tool surface exposes no authenticated device-command/location action. The previously tested protected device endpoint had returned HTTP 401. Therefore no route command was sent, no route was drawn, and navigation was not started. The assistant must not imply otherwise.
- **Evidence-based cause:** missing authorized assistant-to-bridge command interface in the available tool integration; live order-demand feed is also unavailable. Exact current GPS freshness was not independently verified in this turn.
- **Recommendation used for fallback only:** stay within the Al Hazm / Al Mashtal cluster rather than making a long speculative trip; Falafel Time is a nearby breakfast-oriented 24-hour candidate, but its demand is not verified as high.
- **Required fix:** expose a scoped authenticated tool/action for candidate selection, route preview, route drawing, and navigation start; return phone-side acknowledgements and current GPS/demand timestamps. Integrate legitimate live demand signals if available, and clearly label heuristic estimates when not.
- **Acceptance test:** ask the assistant to reposition; verify the assistant receives current phone GPS and freshness, selects a destination with explainable evidence, sends route preview, renders it on the actual phone map, starts navigation only after the user-authorized action, and receives a correlated success acknowledgement. Confirm that a lack of live order data is surfaced rather than invented.
- **Status:** failure and requirement recorded; no route execution in this session.


### Third failure entry — 2026-12-20 (known start point; route command requested without GPS read)

- **Requested outcome:** use the user-confirmed current start reference at Bayt Al Shawarma, Al Hazm, select a nearby next destination, and send a `draw_route` command to Hamed AI Delivery 2 so the app draws the route.
- **Expected:** because the user supplied the starting place, GPS retrieval is not required for this route request; the assistant submits a destination payload through the bridge and verifies the phone's correlated acknowledgement.
- **Actual:** inspected the live bridge source on branch `hamed-ai-delivery2-chatgpt-bridge`. It defines `POST /v1/commands`, allows `draw_route`, and requires the `X-API-Key` value matching the server-side `CHATGPT_API_TOKEN`. Render confirms that the environment-variable key exists, but its secret value is not exposed (correctly). The available connected tools provide Render service/configuration inspection but no authorized arbitrary HTTP action against this bridge endpoint. The public health URL could not be fetched by the web tool in this turn. Therefore no command was submitted, no route was drawn, and no navigation started.
- **Evidence-based cause:** the bridge has a server-side authenticated command endpoint, but the assistant session lacks a connected, scoped invocation tool/delegated credential for it. This is an integration gap, not evidence that the phone is offline or that GPS is faulty.
- **Partial work:** selected Falafel Time, Al Mashtal, as a nearby 24-hour breakfast-oriented candidate (business search result about 790 m from the user-confirmed Bayt Al Shawarma reference; public rating 4.7). HungerStation's Al Hazm breakfast listing also shows several nearby breakfast merchants, but neither source proves live demand or courier density.
- **Required fix:** expose a dedicated assistant action backed by secure server-side credential handling (never disclose or paste the token into chat). It should accept a typed `draw_route` payload, validate the destination and command schema, submit to `/v1/commands`, poll `/v1/commands/{command_id}`, and return the phone acknowledgement/result. Include a distinct preview-versus-start-navigation control and report exact statuses such as accepted, delivered, completed, failed, offline, or authorization_failed.
- **Acceptance test:** with a paired phone and valid server-side credentials, request a route from the user-supplied Bayt Al Shawarma start reference to a chosen destination without requesting GPS. Verify the bridge accepts the command, the phone draws the route, the app returns a matching command ID and successful acknowledgement, and the assistant reports success only after that acknowledgement. Repeat with an invalid destination, disconnected phone, expired authorization, and rejected command; verify no false success.
- **Status:** source inspection confirms the endpoint and allowlisted action exist; assistant-side authenticated invocation is unavailable in this session. No route command executed.


### 2026-12-20 — GitHub relay commit did not produce a new workflow run
- **Request:** send a `draw_route` command to Hamed AI Delivery 2 from the user-confirmed Bayt Al Shawarma, Al Hazm starting reference to Falafel Time, Al Mashtal.
- **Expected:** updating `hamed-maps-gateway/chatgpt-relay/bridge-command.json` triggers `.github/workflows/hamed-device-relay.yml`, which posts to Render, waits for the Android acknowledgement, and reports completion.
- **Actual:** the destination payload was committed successfully (commit `82ed3c58c09095aec510f3293bcbbb8466699149`; destination coordinates 24.5444848, 46.6538075). A subsequent Actions run-list check did not show a workflow run for that commit. Therefore no Render acceptance or device acknowledgement is verified, and route drawing/navigation must not be reported as completed.
- **Cause:** unknown. The observed evidence only establishes that the commit exists and no matching workflow run was visible in the queried Actions run list.
- **Required fix:** provide a reliable authenticated relay trigger from the assistant workflow, or an explicit server-side command action; ensure commit-based trigger works for assistant-authored commits. Return workflow run ID, Render command ID, device acknowledgement, and terminal result to the assistant.
- **Acceptance test:** assistant writes a valid route payload; exactly one relay run starts for that commit; Render accepts it; the paired Android app draws the requested route; the relay receives `status=completed` and returns the matching device acknowledgement. Verify failure cases do not report success.


### 2026-12-20 — Doctor / GPS black-box telemetry is local-only; remote live diagnosis unavailable
- **User report:** while navigating to the selected destination, the map appears visually unclear and some UI elements may be too large. User requested inspection of Doctor diagnostics for GPS quality, arrow movement, location readings, and anomalies.
- **Code inspection:** `GpsBlackBox.kt` records raw GPS fixes, filter decisions, filtered fixes, and navigation events into an encrypted bounded file named `gps_flight_recorder.enc` under the Android app's private files directory. Encryption uses an Android Keystore AES-GCM key. `MainActivity.kt` reads events locally through `GpsBlackBox.readEvents(...)` for the in-app diagnostics screen.
- **Observed limitation:** the inspected black-box implementation contains local write/read/reset operations only; no remote upload/export/diagnostic ingestion path was found in the inspected code. Render logs currently show successful bridge health/config HTTP requests, not raw GPS fixes, arrow coordinates, route-match residuals, or Doctor events.
- **What can be concluded now:** bridge health/config requests are responding successfully; this does not establish GPS accuracy, arrow stability, route matching, or map rendering correctness. Those device-side facts cannot be verified from current remote logs.
- **Required fix:** add an explicit, privacy-preserving, authenticated diagnostic export/sync path for user-approved, redacted Doctor events and GPS quality metrics. Include event sequence, timestamps, accuracy, speed, bearing, filter decision/reason, accepted/filtered coordinates with configurable precision, route-match distance/progress, arrow bearing, camera state, dropped-event count, and map frame/render metrics. Provide pause/consent controls, retention limits, encryption in transit/at rest, and a visible sync status.
- **Acceptance test:** during a real paired-device navigation session, Doctor events sync to the authorized backend; assistant can retrieve the latest session and report GPS accuracy distribution, rejected outliers, progress monotonicity, arrow bearing stability, dropped events, and map/render issues. Verify pause/offline/authorization failure and that no sensitive unrelated app data is collected.
- **Map readability follow-up:** collect a navigation screenshot or on-device UI metrics before changing dimensions. Then reduce only obstructive overlays/cards/buttons while preserving map canvas, route visibility, arrow size, and touch targets; verify portrait and RTL layouts.
- **Status:** diagnosis code and encrypted local recorder were confirmed in source; live phone recorder contents were not accessible from Render/GitHub. No claim of GPS/arrow health is made.


### Fourth failure entry — 2026-12-20 (Doctor diagnostics could not be delivered to Render)

- **User request:** inspect the live Doctor diagnostic records during navigation, specifically GPS readings/accuracy, arrow movement and bearing, location jumps/outliers, and related navigation errors, by retrieving those records through Render.
- **Expected:** when the user asks again, the assistant should be able to request the relevant navigation-session Doctor logs from the paired phone, have the app securely transmit them to Render, and retrieve/read the actual records through an authorized assistant integration. This must work as a real end-to-end capability, not merely show that Render is healthy or that the phone has a heartbeat.
- **Actual:** the assistant inspected the Android source and Render service logs. The Doctor/GPS black-box recorder writes encrypted records locally to the app's private storage; no implemented upload/export/sync endpoint or Render ingestion path was found in the inspected code. Render logs therefore did not contain the phone's Doctor records. The assistant could not read the live/local encrypted recorder contents remotely and could not verify GPS or arrow health.
- **Evidence-based cause:** the required device-to-Render Doctor telemetry pipeline is absent from the inspected implementation. This is a product capability gap, not evidence that GPS itself is faulty.
- **Required fix:** implement a complete, authenticated, user-authorized Doctor diagnostics pipeline:
  1. Add an Android export/sync component that reads the bounded encrypted local recorder through the app, decrypts only within the app's trusted boundary, redacts configurable sensitive fields, and uploads a structured diagnostic session to Render over authenticated TLS.
  2. Add backend ingestion, storage, indexing, and retrieval APIs. Support incremental/batched upload, sequence numbers, retry after connectivity loss, idempotency, integrity checks, and explicit upload acknowledgements.
  3. Expose a scoped assistant/operator tool to request a session sync, query sync status, and retrieve the uploaded records/summary. Do not require the user to copy logs manually or paste credentials into chat.
  4. Include GPS raw/filtered fixes, accuracy, speed, bearing, provider/mock status, filter acceptance/rejection reason, anomaly events, route-match distance/progress, arrow position/bearing, camera state, navigation lifecycle, map/render metrics, event loss counters, app/build version, and session timestamps, subject to user-approved minimization.
  5. Provide clear user consent, visible recording/sync status, pause/disable and deletion controls, bounded retention, encryption in transit/at rest, access audit, and least-privilege authorization. Never expose the Android Keystore key or bridge/API secrets to the assistant.
  6. Return truthful structured states such as synced, pending, offline, permission_required, consent_required, unsupported, partial, corrupt, expired, and authorization_failed. A healthy Render health/config response is not proof that Doctor records were uploaded.
- **Acceptance test:** on a physical paired Android phone, generate a navigation session containing known GPS fixes and at least one controlled diagnostic event; request Doctor sync from the assistant; verify Render receives the session and returns a correlated upload/session ID; retrieve the exact records and summary through the assistant tool; compare timestamps, event counts, and selected values with the local Doctor screen/export. Repeat with network interruption, sync pause, revoked consent, expired authorization, corrupted batch, and backend outage. The assistant must report each outcome accurately and must never claim to have inspected logs that were not retrieved.
- **Status:** failure and requirement recorded; remote Doctor log upload/retrieval is not implemented or verified yet.


## Courier field-research operating model and assistant-led dispatch (new mandatory requirement — 2026-12-20)

### User's operating instruction
Until the final Hamed AI Delivery 2 version is complete, the user wants the assistant—not the app's restaurant-search feature—to lead field research and destination recommendations. The user will ask questions such as "Where is the best place to go now?" and expects the assistant to research, compare, recommend a practical repositioning point, and (when explicitly requested/authorized) arrange route drawing/navigation through the paired app. The app remains a navigation/display/telemetry tool during this interim period; its current restaurant discovery/ranking must not be treated as the primary decision-maker.

### Required research and recommendation method
For every recommendation, evaluate and record the available evidence for:
- current local time, day of week, and relevant meal/daypart;
- current user-confirmed position and its freshness (do not silently substitute a stale device location);
- restaurant category fit for that daypart (e.g. falafel/breakfast in the morning);
- brand popularity and branch-level reputation/review volume, where available;
- density and variety of delivery-capable restaurants within a compact, practical area;
- current opening status and operating hours, while never treating "open" as proof of order demand;
- proximity, legal road access, expected travel time/distance when actually available, parking/waiting practicality, and cost of repositioning;
- known platform/market patterns and their publication period/source;
- live HungerStation order volume, courier supply, incentives, or merchant availability only if an authorized live source is actually available.
Give each candidate an evidence-based qualitative confidence and clearly separate observed facts, historical patterns, and estimates. Never invent live order counts, demand heatmaps, courier density, branch sales, or guaranteed order probability. Prefer a compact multi-merchant cluster over a single famous restaurant when live demand is unknown. Avoid unnecessary long trips based only on brand fame.

### Mandatory research ledger
Every assistant-led search/recommendation must be logged in this repository, not just the final destination. Record timestamp and timezone, user-confirmed/current location reference and freshness, time/daypart, query/research area, candidate businesses and available evidence (names, categories, opening status, review/rating indicators, approximate distance only when returned), source URLs/refs, selection rationale, confidence/unknowns, chosen/rejected alternatives, and outcome when the user later reports whether an order arrived. Do not record sensitive personal details or secrets. Append entries; do not overwrite earlier field observations. Clearly label third-party listing data as a snapshot, not live HungerStation demand. If a search or tool fails, log the failure and its effect on the recommendation.

### Route-authoring requirement — do not trust a server-supplied route as the route to draw
When the user asks for a route that passes alongside selected restaurants or a chosen cluster, do not blindly display or accept route geometry generated by an external routing server as the final route. The assistant must select the destination and define the intended path/corridor, and the installed app must draw and navigate the assistant-authorized route. The target implementation must support locally generated/validated route geometry from an on-device road graph/routing engine (or an explicitly assistant-authored sequence of road-constrained waypoints validated on-device), with legal turns, directionality, access restrictions, U-turn handling, off-road endpoint connectors, and rerouting. A server may provide map/road data or optional suggestions, but its route response must not silently override the assistant-authored route. Never draw a straight line across buildings or imply a waypoint route is road-legal without validation. If local road graph data is unavailable or a legal route cannot be validated, report that limitation and request/offer a safe alternative rather than fabricating a route.
The route command/API must carry route provenance (assistant-authored intent), destination, ordered waypoints/polyline or route plan, constraints, version, and correlation ID. The phone must validate and render it, acknowledge the exact route version, and report whether navigation actually started.

### Success objective and ethical operating guidance
Help the user improve completed deliveries per working hour through better positioning, reduced idle time and dead mileage, safe/legal driving, reliable app connectivity, and careful order acceptance. Do not promise a top ranking or a specific order count. Track user-reported outcomes (wait duration, order received/not received, pickup/drop-off completion, idle/travel time, cancellations if user chooses to share) to improve future recommendations. Never encourage speeding, unsafe parking, phone interaction while driving, or accepting orders the courier cannot complete reliably.

### Acceptance tests
1. Ask "where should I wait now?" and verify the assistant uses current Riyadh local time, user-confirmed position/freshness, daypart, relevant open merchants, cluster density, popularity signals, and explicit uncertainty about unavailable live order data.
2. Verify every research session and candidate shortlist is appended to this GitHub ledger with source references and timestamp.
3. Verify the app is not treated as the primary restaurant-demand search authority during this interim phase.
4. Request a route alongside a chosen restaurant cluster; verify the assistant-authored route intent is sent, the phone validates road legality locally, draws that route (not an unverified server route), and acknowledges the matching route/correlation ID.
5. Test one-way roads, prohibited turns, U-turns, off-road endpoints, missing offline road data, and reroute; ensure no illegal/straight-line route is falsely presented as drivable.
6. Track actual order/no-order outcomes and compare recommendations over time without fabricating demand signals.

### Field research log — 2026-12-20 05:28 Asia/Riyadh (Sunday morning)

- **User-confirmed situation:** user reports being physically at Falafel Time, Al Mashtal, Al Hazm, Riyadh, and plans to wait about five minutes before reporting the outcome. The user's stated location is used as the current field reference; the business-search distance results below were returned relative to the search location context and must not be interpreted as a fresh phone GPS measurement.
- **Time/daypart:** 05:28 local time, Sunday; early breakfast period.
- **Relevant market evidence:** Jahez Group's 2023 food-and-beverage insights report says falafel is widely popular in the Saudi morning period (05:00–11:00), and its Riyadh neighborhood chart describes a 09:00 peak for Al Murabba and notable lunchtime rises in Al Malaz and Umm Al Hamam. This is historical/category-level evidence, not current HungerStation branch demand and not evidence that Al Hazm itself peaks at this time. Source: https://jahezgroup.com/wp-content/uploads/2024/05/Jahez-2023-Food-Beverage-Insights-Arabic.pdf (page 11).
- **Local candidate snapshot from business search:** Falafel Time – Al Hazm, Al Mashtal (listed open 24 hours, rating 4.7, 3,834 reviews); Shawarma House – Al Hazm/Dirab Rd (listed open, rating 4.3, 16,148 reviews); McDonald's – Al Hazm/Dirab Branch Rd (listed open 24 hours, rating 3.8, 3,440 reviews); Shawarmer – Al Hazm/Dirab Rd (listed open 24 hours, rating 4.1, 2,684 reviews); Falafel Themar – Al Hazm/Dirab Rd (listed open, rating 4.2, 833 reviews); Ta'miyat Al Sultan – Al Hazm (listed open 24 hours, rating 4.3, 602 reviews); Dawar Al Saada – Hamzah Ibn Abdul Mutalib, Al Hazm (listed open 03:30–18:00, rating 3.9, 491 reviews); Kabdat Safeer Najd – Al Mashtal (listed open 04:00–14:00, rating 4.0, 238 reviews). Listing status, ratings, and review counts are third-party snapshot data and do not establish merchant availability on HungerStation or live orders.
- **Initial assessment:** staying briefly at the user's current Falafel Time position is a low-dead-mileage test within a compact breakfast/fast-food cluster. The breakfast category/time fit is supported; actual current order probability is unknown because no live HungerStation demand/courier feed was available. Do not recommend a long repositioning move based only on these signals.
- **Outcome:** pending user report after the planned five-minute wait.
- **Sources:** Jahez report above; live business search snapshot from the assistant's local business search for Al Hazm, Riyadh (2026-12-20). No live HungerStation order-volume source was accessed.


### Fifth failure entry — 2026-12-20 (Render inspection: Doctor records still unavailable)

- **User request:** independently enter the connected Render workspace, inspect the Hamed AI Delivery 2 bridge, and retrieve the Doctor/GPS diagnostic records from the phone without asking the user to open or export them manually.
- **Expected:** use the live Render service and authenticated device connection to retrieve actual Doctor events (GPS fixes, accuracy, filter decisions, anomalies, route/arrow diagnostics), then present evidence from the phone rather than relying on service health or assumptions.
- **What was inspected:** Render workspace service inventory; the `hamed-ai-delivery2-chatgpt-bridge` service metadata; recent deployments; recent service logs and filtered error/HTTP status logs; and the deployed gateway source file `main.py` on branch `hamed-ai-delivery2-chatgpt-bridge` in `hamed-maps-gateway`.
- **Observed facts:** the bridge service is live and not suspended. Its latest listed live deployment is commit `e4103ac5afb4bf1d6a702685a3d69fa00eb4c701` ("Publish version 3 config with safe diagnostic self-check workflow"). The gateway source accepts authenticated WebSocket device state and command acknowledgements, exposes `/v1/device`, `/v1/commands`, `/v1/commands/{command_id}`, `/v1/poll`, and `/v1/config`, and includes `diagnostic_self_check` in its command allowlist. However, the inspected source has no Doctor diagnostic-session upload/ingestion endpoint, no API for listing or retrieving Doctor event batches, and no durable diagnostic storage/retrieval implementation. The device WebSocket handler stores the latest state payload in process memory and records command acknowledgements in an in-memory command dictionary; it does not ingest the encrypted local `gps_flight_recorder.enc` contents. Render log inspection did not reveal uploaded Doctor/GPS event records. Filtered error-log queries returned no matching error entries in the queried window; that does not prove the diagnostics pipeline works.
- **Partial completion:** Render was successfully inspected and the deployed bridge implementation was reviewed. No Doctor records were retrieved; no GPS accuracy, arrow stability, route matching, or navigation health conclusion can be made. No command was sent to alter the phone or its data.
- **Evidence-based cause:** the live bridge implementation inspected does not provide the required Doctor upload and retrieval APIs/storage path. A healthy service, active WebSocket, or allowed `diagnostic_self_check` command is not equivalent to transmitting and retrieving the actual encrypted Doctor event history.
- **Required fix / standing commitment:** implement an end-to-end, authenticated, user-consented Doctor telemetry pipeline. The phone must securely export selected diagnostic events from its local recorder, upload them in bounded batches to Render, and receive an upload acknowledgement/session ID. Render must validate, store, index, and expose those records through a narrowly scoped assistant-readable retrieval action. Include correlation IDs, sequence numbers, timestamps, build/session metadata, integrity checks, retry/idempotency, encryption in transit and at rest, retention/deletion controls, consent/pause controls, and explicit truthful error states. Never expose Android Keystore material, API tokens, pairing secrets, or other credentials in chat or logs.
- **Acceptance test:** while the physical phone is paired, generate a known Doctor session, request sync from the assistant, verify a correlated upload acknowledgement from Render, retrieve the actual event records through the assistant tool, and compare event counts/timestamps/sample values against the phone's Doctor view. Repeat with sync paused, consent revoked, network interrupted, invalid/expired authorization, malformed/corrupt batch, and backend outage. The assistant must not claim to have inspected Doctor records unless the records themselves were successfully retrieved.
- **Status:** requirement and failure recorded; live Render inspection completed; Doctor telemetry upload/retrieval remains unimplemented and unverified.


### Sixth failure entry — 2026-12-20 (Courier positioning: wrong ranking criterion and route not sent)

- **User request:** from the user's stated current area on Prince Saud Al Kabeer Street in Al Quds, independently assess a nearby HungerStation waiting position using likely order opportunity, especially proximity of customers/order catchment and time/category fit, then send the selected destination directly to Hamed AI Delivery 2. The user explicitly rejected a recommendation based merely on the highest restaurant rating or restaurant density.
- **Expected:** distinguish restaurant popularity/reviews from actual courier order probability; use available HungerStation listing signals, neighborhood/customer catchment proxies, time-of-day fit, delivery ETAs/category mix, safe access and dead-mileage/fuel cost; label missing live demand/courier data honestly; send a verified destination through the existing device relay and confirm the Android acknowledgement.
- **What went wrong in the preceding assistant response:** the assistant proposed a venue on the basis of an unsupported/incorrectly localized assumption, then said it could not send the route despite the known GitHub-to-Render relay path. It did not perform the agreed opportunity-based comparison or use the route relay.
- **Evidence available during correction:** precise-location lookup was unavailable in this turn; the platform's available neighborhood context identified Al Quds, Riyadh, and the user's explicit street reference was Prince Saud Al Kabeer Road. HungerStation's current Al Quds pages exposed nearby breakfast/fast-food/shawarma options with listed delivery-time ranges and distance-from-area values. These are listing snapshots, not courier demand or customer-density measurements. Business search placed Shawarma House, Eastern Ring Branch Road, about 130 m from the user-location search reference and marked it open; HungerStation's Al Quds fast-food page lists Shawarma House at about 1.1 km with a 25–40 minute delivery estimate. No live HungerStation order-volume or courier-supply feed was available.
- **Corrective selection logic:** do not equate ratings/review counts with demand probability. Combine current HungerStation category/listing coverage and delivery ETA/distance as imperfect service-activity proxies with time/category fit and customer catchment context; favor short repositioning distances and a mixed nearby order catchment. State that customer density and live order probability remain unverified unless directly sourced.
- **Standing corrective action:** immediately correct the failed response by selecting a close, open, relevant waiting point, sending it through the existing bridge-command.json → GitHub Actions → Render /v1/commands → Android device relay, and checking the workflow/device acknowledgement before saying it was sent. For future work, persist a structured field-outcome log (candidate, reasons, source timestamps, confidence, travel cost, wait interval, actual order outcome) so recommendations can be evaluated against completed orders per hour rather than ratings alone.
- **Status at entry creation:** failure documented. A live relay attempt is a separate action and must be reported only from its actual GitHub Actions/device acknowledgement result.



### Seventh failure entry — 2026-12-20 (remote five-minute wait timer not startable)

- **User request:** start a five-minute waiting timer remotely inside Hamed AI Delivery 2 at the previously selected waiting location, then have the assistant choose and send the next repositioning route immediately when the timer expires.
- **Expected:** submit a supported timer-start command to the paired phone; the app acknowledges that the timer is running; on expiry, a defined callback/event triggers a fresh field assessment and a new route command, with correlated status and phone acknowledgement.
- **Actual:** no timer command was sent and no timer was started. Inspection of the deployed gateway source `main.py` on branch `hamed-ai-delivery2-chatgpt-bridge` showed the `ALLOWED_ACTIONS` set contains only `draw_route`, `route_preview`, `fuel_estimate`, `show_dashboard`, `recenter_map`, `fit_route`, and `diagnostic_self_check`; it contains no `start_wait_timer` action or timer scheduling/expiry callback endpoint. The command relay forwards allowlisted commands and tracks acknowledgements, but the inspected implementation does not provide a delayed timer workflow. Therefore the assistant correctly did not disguise a ChatGPT reminder or a route command as an in-app timer.
- **Evidence-based cause:** the deployed bridge's inspected action allowlist and API implementation lack remote timer-start and expiry-trigger capabilities. Whether the Android app has an independent local timer UI was not established by this gateway inspection.
- **Partial completion:** the deployed gateway source was inspected and the missing capability identified. No timer was started, no five-minute countdown is active, and no next route is queued or scheduled.
- **Required fix:** implement an authenticated, typed `start_wait_timer` command with a validated duration and location/session context; add Android-side timer lifecycle and persistent expiry handling; return correlated acknowledgements for started, running, cancelled, expired, and failed states; on expiry emit a signed/authorized event to the backend and expose a scoped assistant action to request a fresh recommendation and submit the next route. Prevent duplicate expiry events and stale-location dispatch. Require explicit user authorization for any route/navigation action that has external real-world consequences, and never claim a next route was sent without phone acknowledgement.
- **Acceptance test:** while a physical phone is paired, ask the assistant to start a five-minute timer at the current selected waiting point; verify the phone UI shows the countdown and returns a correlated started acknowledgement; keep the app backgrounded/restart it to test persistence; verify exactly one expiry event after five minutes; then verify the assistant can reassess current conditions, send a new route command, and receive the phone's matching acknowledgement. Test cancellation, offline/backend outage, app process death, duplicate events, stale location, and authorization failure.
- **Status:** failure recorded in this commit; timer implementation and end-to-end test remain not implemented/not verified. This entry documents the failure; it does not start the timer.



### Eighth engineering audit — 2026-12-20 (remote timer versus actual remote-evolution architecture)

- **User request:** verify from the actual source whether the installed Build 58 can be reprogrammed remotely to add and start a five-minute timer without rebuilding/reinstalling the Android app; inspect the files and attempt to find a viable existing extension path.
- **Inspected Android source:** `android/app/src/main/java/com/hamed/delivery2/MainActivity.kt`, `HamedBridgeClient.kt`, and `RemoteConfigClient.kt`; Android build configuration and manifest; CI workflow `.github/workflows/android.yml`; gateway `main.py` and `app_config.json` on `hamed-ai-delivery2-chatgpt-bridge`.
- **Verified existing capability:** Build 58 already has a local five-minute wait clock in `MainActivity.kt` (around lines 826–856). It starts only when `workActive && !orderActive && autoMode && !externalNavigationActive` and the driver is detected inside the selected hotspot's arrival radius. At expiry it excludes the hotspot for 15 minutes and calls local `recalculate()`. This is not an independently remotely startable timer.
- **Verified remote bridge limits:** gateway `main.py` defines `ALLOWED_ACTIONS` as `draw_route`, `route_preview`, `fuel_estimate`, `show_dashboard`, `recenter_map`, `fit_route`, and `diagnostic_self_check`. There is no timer action, delayed scheduler, or expiry event API. Android's `latestBridgeHandler` has no timer case and acknowledges unknown actions as unsupported.
- **Verified remote-config limits:** `RemoteConfigClient.kt` explicitly says it fetches declarative configuration only and cannot download or execute native code. `RemoteWorkflowPolicy` permits only `fit_route`, `recenter_map`, `show_dashboard`, and `diagnostic_self_check`; configuration supports feature flags/ranking parameters and these precompiled actions, not new executable workflows. Polling occurs at a 15-minute interval (or 60 minutes in economy mode). The current `app_config.json` contains only those four workflows.
- **Expected versus actual:** the user's intended platform should be able to add supported app behavior remotely. The actual Build 58 host does not yet contain a general sandboxed extension runtime or timer capability that can be activated by remote configuration. Therefore it cannot be made to start a new independent timer by changing Render configuration alone. Sending an existing command as a substitute would not start a timer and is prohibited.
- **Can be achieved without a new APK only if:** an already-installed, compatible timer module/API exists and can be enabled through a documented signed remote capability. The inspected source contains no such module/API. This condition is not met.
- **Concrete path forward:** one signed Android host update is required to add the timer capability and its safe command handler; update the bridge allowlist/API; add persistent timer state and lifecycle handling on Android; send correlated started/running/expired/cancelled acknowledgements; and expose an authenticated assistant command. After that compatible host is installed, future timer starts, duration changes within policy, and supported timer workflows can be controlled remotely without another APK. The broader promise of adding arbitrary new UI/features still requires the separately specified sandboxed remote runtime and must not be represented as already implemented.
- **Status:** source audit completed. No source code or deployed service was changed in this audit; no timer was started; no APK was built or installed. A one-time compatible Android update is required for this timer capability under the current architecture.

## Ninth mandatory requirement — unrestricted product evolution and complete remote extensibility (2026-12-20)

**This section clarifies and expands the original promise. It is not limited to the examples listed below. The scope is intentionally open-ended.**

The user's requirement is that Hamed AI Delivery 2 must become a remotely evolvable application platform: after installing a compatible host once, the product team/authorized assistant must be able to add, extend, modify, reorganize, replace, enable, disable, and roll back the app's supported product experience remotely, without requiring a new APK for every ordinary feature, UI, workflow, or business-logic change.

### Open-ended scope — examples, not a closed list

The remote evolution system must be designed to support, as far as the installed host's secure runtime and Android platform boundaries permit:

- **New features and capabilities:** introduce entirely new user-facing and background product capabilities that did not previously exist in the installed experience.
- **New functions and behaviors:** add new operations, actions, processing steps, validations, automation, calculations, and decision-making behavior.
- **New properties and enhancements:** extend existing features with additional options, fields, modes, states, and capabilities.
- **New buttons, controls, icons, menus, cards, widgets, and interactive components:** create them remotely, configure their behavior, connect them to new supported actions, move or remove them, and change their appearance.
- **New screens, pages, sections, tabs, navigation branches, sub-branches, routes, flows, and modules:** add, remove, rename, reorder, nest, and connect them remotely.
- **Complete UI redesign or replacement:** replace the app's current visual design and interaction model with a substantially different design, including layout, typography, colors, themes, map overlays, screen composition, navigation, menus, and responsive behavior.
- **Complete in-app experience replacement:** deliver a substantially new product experience inside the installed host, not merely rearrange the existing screens.
- **Workflow and process evolution:** create new workflows; add, remove, reorder, branch, merge, pause, resume, and conditionally execute workflow steps.
- **Business rules and algorithms:** remotely add or change selection/ranking logic, routing policies, timers, eligibility rules, prioritization, learning behavior, calculations, and other supported decision logic.
- **Background and scheduled capabilities:** add supported timers, schedulers, triggers, event handlers, notifications, periodic jobs, and expiry actions.
- **Data and integration extensions:** add supported data models, fields, sources, APIs, connectors, import/export flows, and integrations through permissioned adapters.
- **Administration and configuration:** add new settings, configuration pages, feature flags, roles, policies, and operational controls.
- **Localization and accessibility:** add languages, translations, accessibility behavior, and region-specific presentation/flows.
- **Diagnostics and observability:** add new health checks, logs, telemetry types, reports, and user-consented diagnostics.
- **Future capabilities not yet imagined:** the architecture must not be hard-coded to the examples above or to today's four remote workflow actions. It must provide a versioned extension mechanism and capability registry through which new compatible modules and UI/workflow definitions can be introduced over time.

These are examples of the intended breadth, not an exhaustive checklist or a limitation on future requests. The governing requirement is that ordinary supported product evolution must be remotely deliverable through the host platform.

### Required platform architecture

1. Establish a stable, secure Android host/container with a versioned remote application-experience runtime.
2. Support remotely delivered declarative UI/screen/navigation definitions and a component registry that can grow with compatible components.
3. Support sandboxed, signed, versioned feature/logic modules with explicit APIs, capability declarations, resource limits, and strict isolation. Do not use arbitrary unrestricted remote code execution.
4. Provide typed extension points for workflows, event triggers, background tasks, timers, scheduled actions, data models, integrations, and business rules.
5. Provide a capability registry/API describing what the installed host can execute, the schema, permissions, risk level, compatibility, and current support status for every capability.
6. Keep native Android capabilities behind narrow, permission-checked host APIs. A remote module may use only capabilities explicitly exposed to it.
7. Support dependency/version resolution, compatibility checks, signed manifests, integrity verification, staged rollout, preview/test mode, atomic activation where feasible, health checks, audit history, version pinning, rollback, and last-known-good recovery.
8. Allow remote UI and feature packages to be independently versioned and released. A UI redesign must not require an unrelated native rebuild if it uses existing host capabilities.
9. Provide safe extension lifecycle management: install/download, validate, preview, activate, pause, disable, update, uninstall, and roll back modules remotely.
10. Support offline continuity: retain the last-known-good experience and required assets locally, and recover safely after interrupted downloads, network loss, backend outage, or a failing extension.
11. Provide clear user-visible change summaries and approval gates. Safe, reversible, low-impact changes may be applied automatically under the user's autonomy policy; sensitive actions, new permissions, security-boundary changes, external side effects, and high-impact changes require explicit approval.
12. Preserve auditability: who/what requested a change, package/version/hash, validation results, approvals, activation time, affected capabilities, and rollback history.

### Important Android security boundary

The promise means remote evolution of the **application experience and supported functionality inside the installed host**. It does not authorize bypassing Android security. A change requiring new native executable code outside the approved sandbox, new privileged permissions, package identity/signing changes, or OS-level capabilities unavailable to the installed host may require a signed Android update and any required user/OS approval. The engineering goal is to minimize such cases by designing a sufficiently extensible host, not to claim that every conceivable native/platform change can be installed silently.

### Acceptance tests — prove the open-ended requirement

Do not mark this requirement complete based on a config flag, a mock screen, a backend-only change, or a successful download. Demonstrate on a physical paired device, without reinstalling the APK between each test:

1. Add a brand-new screen and navigation branch; verify it appears and works.
2. Add a new button and interactive component connected to a newly introduced supported feature module; verify end-to-end behavior.
3. Add a new feature/capability that was not exposed in the previous UI; verify activation and operation.
4. Add a new workflow with conditional branches, an event trigger, and a scheduled/timer action; verify lifecycle and acknowledgements.
5. Replace the complete app UI/interaction experience with a substantially different remotely delivered experience; verify the installed app loads it.
6. Change a business rule/algorithm remotely and verify deterministic, auditable behavior changes.
7. Add a supported data field/integration or module dependency and verify schema compatibility and access controls.
8. Roll back each changed experience/module to a known-good version without reinstalling the APK.
9. Inject invalid signatures, incompatible schemas, missing dependencies, resource-limit violations, crashes, interrupted downloads, and backend outages; verify rejection or automatic recovery.
10. Verify that sensitive capabilities and new Android permissions cannot be silently granted by a remote package.
11. Verify the capability registry accurately distinguishes supported, unsupported, permission-required, and native-update-required capabilities.
12. Repeat with future extension types to prove the architecture is extensible rather than hard-coded to the initial examples.

### Current status and no false claims

This is a **mandatory target requirement, not a statement of current capability**. The inspected Build 58 implementation has a limited declarative Remote Config and a small precompiled action allowlist; it does not yet provide the general sandboxed feature/module runtime or complete remote UI replacement described above. Recording this requirement does not implement it. Do not claim the target has been achieved until the acceptance tests pass on the physical device.

**User's explicit clarification:** all additions and changes are intended to be remote — new additions, features, functions, properties, capabilities, buttons, icons, screens, pages, branches, modules, workflows, algorithms, integrations, and complete interface/experience replacement. The examples are deliberately non-exhaustive. The requirement is open-ended: future additions must also be supported by the extensible architecture, within the Android security boundary described above.


### Tenth failure entry — 2026-12-20 (fit_route reaches Android but does not expand map bounds)

- **User-observed result:** after the `fit_route` request, the map visibly reacted: map movement stopped and the navigation arrow returned to its map-state presentation. However, the map did **not** zoom out or expand its visible bounds to show the complete active route. The requested full-route fit therefore did not occur.
- **Expected:** execute `fit_route` and adjust the map viewport/zoom so the complete active route, including its start and destination, is visible at once.
- **Actual:** a visible UI/map state change occurred, confirming that the request reached and affected the app, but the viewport did not expand to fit the route. Do not mark this command successful merely because the map reacted.
- **Related technical evidence:** the first recorded `fit_route` attempt returned the Android error `Map interactions should happen on the UI thread. Method invoked from wrong thread is getBearing.` A retry was queued. The user's subsequent on-device observation confirms partial execution but not successful route fitting. The exact cause of the observed partial state remains to be verified; the UI-thread violation is a concrete lead, not yet proof that it explains every part of the behavior.
- **Required fix:** inspect the Android `fit_route` handler and ensure every MapView/map-controller read and write used by the operation (including bearing/zoom/center reads and camera/bounds updates) is executed on the Android main/UI thread. Compute route bounds from the active route, apply suitable padding, and fit the entire route. Keep this action distinct from ordinary rerouting: do not recenter or resize the camera on every reroute, and preserve the currently acceptable navigation-arrow behavior. Return a correlated acknowledgement that distinguishes accepted, executed, and failed-to-fit states.
- **Acceptance test:** with an active route whose start and destination are both outside the current viewport, issue `fit_route`. Verify on the physical phone that the viewport zooms out/reframes to include the full route; verify the arrow remains correctly positioned/oriented; verify no wrong-thread exception occurs; and verify subsequent ordinary reroutes do not unexpectedly reframe the camera. Capture a screenshot or other inspectable device-side evidence and a correlated execution result.
- **Status:** partial map reaction observed by the user; full-route expansion **not achieved**. Defect recorded; no fix or successful fit is claimed.


### Eleventh capability gap — remote map zoom and automatic route-overview preview before navigation (2026-12-20)

#### A. Map zoom control

- **User request:** allow the assistant/operator to zoom the app map in and out on demand, independently of route fitting or recentering.
- **Current source inspection:** the Android bridge command handler contains `fit_route` and `recenter_map`, but no dedicated `zoom_in`, `zoom_out`, or `set_map_zoom` action. The inspected UI source also does not expose dedicated plus/minus map zoom buttons. MapLibre's map surface may still support its normal direct touch gestures (such as pinch zoom); this is distinct from a verified assistant-controlled zoom capability.
- **Current support status:** assistant-controlled remote zoom is **not implemented/verified**. Manual pinch gestures may be available through the map SDK, but were not physically tested in this inspection.
- **Required fix:** add safe, bounded map-camera zoom controls (zoom in, zoom out, and optionally an explicit zoom level) through the authenticated bridge, validate limits, and execute all MapLibre camera operations on the Android main/UI thread. Zoom-only actions must not alter route geometry, navigation progress, destination, arrow position, or silently enable/disable follow mode.
- **Acceptance test:** while a route is active, request one zoom-in and one zoom-out from the assistant; verify the map scale changes in the expected direction, the route and arrow remain correct, no UI-thread exception occurs, and zoom limits are enforced.

#### B. Automatic full-route overview before navigation starts

- **User's requested behavior:** when the user says “send the route”, the assistant sends the destination/route request. As soon as the route has been calculated and received by the app, the app first displays the **entire route** in an overview (both start and destination visible), holds that overview briefly for a few seconds, and only then automatically transitions into active turn-by-turn navigation/follow mode. The user should not need to send a separate `fit_route` command.
- **Current source inspection:** the Android command handler groups `draw_route` and `route_preview` into the same branch. That branch sets `externalNavigationActive=true`, sets `followMe=true`, calls `requestRoute(destination, force=true)`, and immediately acknowledges “Route request accepted”. The inspected implementation does not establish a separate preview state, does not wait for a configurable short overview interval, and does not then transition from overview to navigation. The existing `fit_route` action is a separate manual camera operation, not an automatic pre-navigation stage.
- **Current support status:** the requested automatic sequence — route calculation → full-route overview → brief pause → automatic navigation start — is **not implemented/verified**. The action named `route_preview` currently does not provide that distinct staged behavior in the inspected handler.
- **Required fix:** implement an explicit route lifecycle/state machine, for example `route_calculating` → `route_overview` → `navigation_active`. After valid route geometry is received, fit the complete route into the viewport on the UI thread, pause for a short configurable interval (default approximately 3–5 seconds), then enable follow mode and start active navigation automatically. Show a clear preview state during the pause. Prevent duplicate timers/transitions; cancel or replace the pending transition if a new destination arrives, the route fails, the user stops navigation, or the app loses the required active session. Do not start the overview timer before route geometry is ready. Preserve the current navigation arrow quality and ensure normal reroutes do not repeatedly trigger the initial overview.
- **Acknowledgement and safety requirements:** distinguish command accepted, route calculated, overview displayed, and navigation started; do not report navigation started until the phone actually enters the active-navigation state. Keep the existing user-directed route request semantics and do not silently start a different destination.
- **Acceptance test:** send a destination while the map is zoomed in. Verify the phone calculates the route, automatically zooms out to show the entire route, holds that overview for the configured few seconds, and then smoothly switches into navigation-follow mode with the arrow correctly aligned. Verify no manual `fit_route` command is needed; test route-calculation failure, rapid second destination, stop/cancel during preview, app backgrounding, and ordinary off-route rerouting.
- **Status:** capability gap documented from source inspection; no code change, APK build, or on-device implementation has been performed as part of this entry.


## Implementation progress — 2026-12-20 (promise-runtime phase 1)

This is an implementation record, not a completion claim.

### Android host changes committed on `feature/promise-runtime-phase1`

- Added a versioned declarative remote-experience model with bounded screen/component counts, depth and text limits, unique identifiers, navigation-target validation, and a strict host-capability allowlist. Arbitrary downloaded code, reflection, arbitrary URLs, and remote permission grants are not supported.
- Added a signed remote package client using the paired device token and the existing HMAC-SHA256 verification primitive. It validates host compatibility and rejects version rollback; it keeps the prior known-good package for local recovery.
- Added a Compose renderer for remote screens, rows, columns, cards, text, buttons, navigation, and back navigation. The installed host can render a remote experience without replacing its Android package.
- Integrated remote package polling and an entry point in the installed app.
- Added structured device command results for precise location (requires fine-location permission and a fresh fix), device local time/time zone, and basic diagnostics (app version, network type, battery percentage, GPS/bridge state).
- Added remote zoom-in/zoom-out command handlers, with bounded zoom and no route geometry changes.
- Updated `draw_route` to request a full-route overview, hold it briefly, then enter navigation-follow mode; `route_preview` remains preview-only. Route payload parsing now prefers `name` and retains `label` as a compatibility fallback.
- Added deterministic unit tests for remote package model validation and capability allowlisting.

### Android verification evidence

- GitHub Actions run `50654932279`, commit `1c62fdb6cd14156f5cc396364ab521b22ba9def9`: **success**. Kotlin unit tests passed; Android debug APKs were built; package/signature checks and the embedded Riyadh database checks passed.
- That successful run predates the final two small commits `15861814` and `0ba175e1`; their CI runs were still in progress when this record was written. Do not treat the earlier successful run as verification of those later commits.
- No APK from this phase has been installed or tested on the user's physical phone. No production release or merge to `main` is claimed.

### Backend changes committed on `hamed-maps-gateway:feature/remote-experience-api`

- Added `GET /v1/experience`, authenticated with the paired device token and returning an HMAC-SHA256-signed declarative package.
- Added `GET /v1/capability-registry` and expanded the command allowlist for device location, local time, diagnostics, and map zoom.
- Added a sample versioned `experience.json` and API documentation.
- Added backend CI. Run `50655042404` completed successfully, including Python compilation and four API unit tests.
- These backend changes are on a feature branch only; the Render production service is still configured to deploy from `hamed-ai-delivery2-chatgpt-bridge`. The new endpoint has **not** been deployed to Render or verified against a physical paired phone.

### Still required by the promise file — not implemented or not verified

- Secure screenshot capture/upload/retrieval with explicit consent, privacy indicator, retention/deletion controls, and an assistant-inspectable private artifact path.
- A connected assistant tool path that can invoke the bridge API and retrieve structured command results without exposing secrets. The API implementation alone is not proof that ChatGPT can call it.
- A general extensible workflow/event/timer engine; current remote actions still invoke precompiled host capabilities.
- A true sandboxed signed feature-module runtime with dependency/resource enforcement and module lifecycle management. The declarative UI renderer is not arbitrary feature-code delivery.
- Staged preview/approval for high-impact experience replacements, atomic activation, health checks, audit trail, rollback tests, offline recovery tests, and module compatibility tests.
- Physical-device end-to-end tests for GPS, time, diagnostics, screenshot consent, route overview timing, automatic navigation transition, remote zoom, command acknowledgements, network loss, and permission denial.
- Complete failure-ledger coverage and evidence-based field testing for courier hotspot recommendations.

### Engineering failure ledger — 2026-12-20

#### Failure 1 — JVM unit tests used Android JSON stubs

- **Requested outcome:** validate remote experience package safety through JVM unit tests.
- **Expected:** malformed/unsupported package data is rejected by the policy tests.
- **Actual:** the first test implementation constructed Android `org.json.JSONObject` values in local JVM tests; Android stub methods threw `RuntimeException`, causing four new tests to fail in run `50654531603`.
- **Affected component:** Android unit tests / remote-experience policy.
- **Cause:** Android framework JSON stubs are not a suitable pure-JVM test implementation.
- **Fix:** moved the policy invariants into a pure data-model validator shared by the JSON parser and JVM tests; tests now construct Kotlin model objects.
- **Verification:** a subsequent Android CI run `50654932279` passed. Later commits still require their own CI verification.

#### Failure 2 — unnecessary JSON test dependency hit Maven Central rate limiting

- **Requested outcome:** provide a real JSON implementation to the JVM tests.
- **Expected:** Gradle resolves the additional test dependency.
- **Actual:** Maven Central returned HTTP 429 while resolving `org.json:json:20240303` in run `50654565704`.
- **Affected component:** Android CI dependency resolution.
- **Cause:** external Maven Central rate limiting; not an Android source compilation error.
- **Fix:** removed the additional dependency and replaced those tests with pure Kotlin model tests.
- **Verification:** run `50654932279` passed after removal; later commits still require their own CI verification.


## Implementation progress update — 2026-12-20 (phase 1 continuation)

### Additional Android work

- New remote packages are now staged for preview rather than immediately replacing the home experience. A full-home replacement exposes an explicit in-app activation control; previously activated experiences remain active across restart.
- Added a bounded local audit history for package staging, activation, and rollback, recording version, timestamp, and SHA-256 package digest.
- Added remote start/stop controls for the existing five-minute hotspot wait timer. Start is rejected unless work mode is active, automatic hotspot mode is on, a target exists, and no delivery order is active. The existing five-minute expiry and 15-minute exclusion behavior remains the source of truth.
- Added a map-ready wait (up to five seconds) before route overview fitting, and explicit route-preview completion after the full overview is requested. A failed overview now returns a failed result rather than claiming the route is ready.
- Added multi-phase acknowledgement support in the Android bridge client: accepted, overview, completed, or failed. The app now reports the route overview separately from actual navigation start.

### Additional backend deployment

- Backend PR #1 was merged into the Render service branch as commit `2bac7447fbf4f91b25b7300e463befbce3839871`.
- Render deployment `dep-dck0r3nf3r2c7395rsag` for service `hamed-ai-delivery2-chatgpt-bridge` reached status **live**.
- The deployed service now contains the signed `/v1/experience` endpoint, capability registry, and command allowlist for the first remote actions.
- This deployment does not prove that a physical Android device has fetched or rendered the package. That still requires the matching Android build and a paired-phone test.

### Current acknowledgement backend follow-up

- A second isolated backend branch, `feature/command-ack-phases`, now records `queued → accepted → overview → completed` (or `failed`) and retains bounded acknowledgement history.
- This backend follow-up is not merged or deployed yet. Until it is deployed, the live backend may still interpret an initial accepted acknowledgement as completed; do not rely on the new phase distinction in production yet.

### Android CI failures found and corrected

#### Failure 3 — remote preview call site and composable signature were temporarily out of sync

- **Actual:** run `50655225628` failed Kotlin compilation because MainActivity passed `isStaged` and `onActivate` before the updated Compose host signature had reached the branch head.
- **Cause:** sequential file commits exposed an intermediate inconsistent branch snapshot to CI.
- **Fix:** updated the Compose host signature and activation control in `RemoteExperienceUi.kt`.
- **Verification:** a later build at commit `72913023` completed successfully; later commits still need their own CI verification.

#### Failure 4 — staged activation function omitted an explicit return

- **Actual:** run `50655229025` failed Kotlin compilation with `RemoteExperienceClient.kt:99 Missing return statement`.
- **Cause:** a block-bodied Kotlin function returned a value expression without the required explicit `return`.
- **Fix:** added the explicit return and then added audit recording for stage/activate/rollback.
- **Verification:** run `50655412901` for commit `72913023` succeeded. The later audit and acknowledgement commits are still being verified.

#### Failure 5 — repeated CI runs continued to hit the staged activation return error

- **Actual:** runs `50655307061`, `50655311592`, and `50655371235` all failed Kotlin compilation at `RemoteExperienceClient.kt:99` with the same `Missing return statement` error. These were repeated manifestations of Failure 4, not timer-specific defects.
- **Cause:** the explicit-return fix had not yet reached the source snapshot used by those runs.
- **Fix:** commit `72913023` added the explicit return. The timer action code was subsequently compiled and its policy tests passed in run `50655567321`.
- **Verification:** run `50655412901` passed after the return fix; run `50655567321` passed the timer policy changes. Later acknowledgement/route changes still require CI.

### Remaining limitations

- The remote renderer supports a bounded set of declarative components and precompiled host capabilities. It is **not** a general sandboxed native feature-module runtime and cannot deliver arbitrary executable feature code.
- The local audit log is bounded and device-local; it is not yet uploaded to a central tamper-evident audit store.
- The current timer command reuses the existing five-minute hotspot timer and its existing exclusion behavior. A general event-driven workflow scheduler with arbitrary branches/triggers is still not implemented.
- Screenshot capture/upload/retrieval and the assistant-readable private artifact path remain unimplemented.
- The capability registry and existing GitHub Actions relay are deployed. The relay provides an assistant-readable command/result path, but it still requires physical Build 59 end-to-end verification.
- No physical phone end-to-end acceptance test has yet been run for the new remote package, timer, precise location, diagnostics, zoom, route overview, or phased acknowledgements.


## Implementation progress update — assistant relay, rollback health, and route cancellation

### Assistant-readable device command path verified in repository

- The existing `hamed-maps-gateway` branch `chatgpt-relay` contains `.github/workflows/hamed-device-relay.yml`.
- That workflow uses the repository secret `CHATGPT_API_TOKEN` (the secret value is not read or exposed), posts `bridge-command.json` to the Render `/v1/commands` endpoint, polls `/v1/commands/{id}`, and prints the final structured result as `DEVICE_ACK` in GitHub Actions logs.
- This is an assistant-readable command/result path through the connected GitHub workflow tools; a separate direct Render HTTP connector is not required for the existing relay workflow.
- The relay polls until `completed` or `failed`, so the newly deployed accepted/overview/completed phases remain pending until a terminal acknowledgement.
- The relay path has not yet been exercised against the new Build 59 Android code on the physical phone. It can be used for location, time, diagnostics, timer, zoom, rollback, and route commands after the matching APK is installed and paired.

### Additional safety and lifecycle work on the Android branch

- Full-home remote UI activation now has a health gate. The host waits for a successful initial render before marking activation healthy; if the app restarts while activation is still unconfirmed, it restores the previous known-good package, or falls back to the built-in app if no prior package exists.
- The user can restore the previous known-good package from the active remote UI, and the paired bridge can request the same safe rollback.
- Remote UI now supports additional safe layout components: badges, metrics, progress bars, dividers, and bounded spacing/padding controls.
- A pending automatic route transition is cancelled when the user cancels the preview, a newer route request supersedes it, or the app leaves the foreground. Manual start is correlated to the same command ID and reports actual navigation start.
- The Android candidate version was advanced to `versionCode 59`, `versionName 2.0.0-build59`.

### Engineering failure 6 — metric test used the navigation target field

- **Actual:** run `50656344744` failed one test (`acceptsSafeProgressAndMetricComponents`) while validating the new metric component.
- **Cause:** the first test placed the metric display string in `target`, but the policy correctly reserves `target` for navigation and rejects non-button navigation targets.
- **Fix:** introduced a separate bounded `value_text` field for metric display values and updated the renderer and test.
- **Verification:** run `50656371572` at commit `af1e8829` passed. The later health-check and foreground-cancellation commits still require their own final CI run.

### Updated remaining gaps

- Screenshot capture/upload/retrieval with explicit consent, privacy indicator, retention/deletion controls, and an assistant-readable private artifact is still not implemented.
- The remote host remains a declarative UI renderer plus precompiled capabilities, not a sandboxed native feature-module runtime. It cannot safely download and execute arbitrary new Android code.
- The assistant relay exists, but it still needs a physical Build 59 end-to-end test for each new device action and structured result.
- The local audit log is bounded and device-local; central tamper-evident audit storage is not implemented.


## Phase 2 engineering failure ledger — 2026-12-20

### Failure 7 — remote ranking policy unit tests invoked Android JSON stubs

- **Requested outcome:** verify that a signed remote ranking update changes the hotspot score deterministically and rejects out-of-range values without corrupting the active policy.
- **Expected:** JVM unit tests exercise the policy validator without Android runtime dependencies.
- **Actual:** Android CI run `50657705043` compiled production Kotlin but two `DriverCoreTest` cases failed with `RuntimeException` at test lines 106 and 117. The tests constructed `org.json.JSONObject`, whose Android local-test stub methods are not implemented.
- **Evidence-based cause:** Android JSON stubs were invoked from a plain JVM unit test; not a failure of the production ranking algorithm.
- **Fix:** split the policy API into a JSON adapter for production and a pure `Map<String, Double>` validator for deterministic JVM tests. Also applied the remote compactness scale consistently to both hotspot score calculations.
- **Acceptance test:** run the complete Android unit-test/build workflow; verify valid bounded weights alter ETA/brand score and invalid weights leave the active policy unchanged.
- **Status:** code fix committed; latest CI run `50658010521` is in progress and must pass before accepting this item.

### Failure 8 — remote workflow policy tests omitted an assertion import

- **Requested outcome:** test that remote multi-step workflows accept only short, allowlisted, reversible UI/map action sequences.
- **Expected:** compile and run tests for valid sequences and rejection of unsafe/oversized sequences.
- **Actual:** Android CI runs `50657759428` and `50657872300` failed test compilation because `RemoteConfigClientTest.kt` referenced `assertTrue` without importing it.
- **Evidence-based cause:** missing JUnit static assertion import in the new test file.
- **Fix:** added `org.junit.Assert.assertTrue` import in commit `6642d08f`.
- **Acceptance test:** rerun Android CI at the latest phase-2 commit and verify both valid and rejected workflow-sequence tests pass.
- **Status:** source fix committed; verification pending run `50658010521`.

### Phase 2 implementation added

- Remote ranking policy is now delivered through the existing signed remote configuration. Bounds are enforced for road-distance factor, assumed urban speed, time weighting, compactness, brand-tier weights, and distinct-brand bonus. Defaults preserve the previous ranking values. These are mapped-directory heuristics, not live HungerStation demand predictions.
- Remote config version application now records a bounded local audit entry with version, timestamp, package SHA-256, ranking-policy application status, and workflow count.
- Remote configuration now supports short, bounded multi-step action workflows. Sequences are limited to five actions; multi-step workflows may use only safe map/UI actions. Sensitive actions remain single-step and use their existing explicit controls.
- Backend config branch `feature/promise-runtime-phase2-config` publishes config version 4 with the new bounded ranking fields and a sample safe map workflow. Backend CI run `50657788029` passed.
- Android phase-2 branch: `feature/promise-runtime-phase2`. Its latest tests/build must pass before these changes are accepted into the main candidate.


### Failure 9 — JUnit workflow tests were appended outside the test class

- **Requested outcome:** validate bounded remote multi-step workflow sequences.
- **Expected:** both positive and negative workflow tests are discovered as methods on `RemoteConfigClientTest`.
- **Actual:** CI run `50658010521` compiled the source but JUnit reported `RemoteConfigClientTestKt > initializationError` with `InvalidTestClassError`.
- **Evidence-based cause:** the two new test functions were placed after the class-closing brace.
- **Fix:** moved both tests inside `RemoteConfigClientTest` in commit `662d757b`.
- **Acceptance test:** rerun the complete Android CI workflow and verify JUnit discovers and passes the full test class.
- **Status:** source fix committed; verification pending run `50658184351`.


## Scope decision and verification update — 2026-12-20 (user-confirmed)

The user explicitly confirmed the following cost/privacy constraints for completion of the current delivery:
- Do not create a paid service, private object store, new hosted database, or other billable resource.
- Screenshot capture/upload/storage is not required for this delivery and is excluded from the active acceptance scope. Keep the gateway capability explicitly marked `not_implemented`; do not capture or upload screenshots.
- Keep diagnostics local and bounded on-device, and keep only non-sensitive configuration/code in the public Android repository. Do not commit coordinates, pairing credentials, device identifiers, personal data, or screenshots.
- Do not treat a debug/test APK as the final deliverable. The user will perform physical-phone field testing after a verified final APK is prepared.

This is a user-approved scope change for screenshots and central artifact storage; it does not mean those features were implemented. The original requirement remains documented above for traceability.

### Confirmed phase-2 source and CI state

- Android phase-2 branch: `feature/promise-runtime-phase2`.
- Android head commit: `662d757bda5e36d7d6301d350c1b75395a9113e5`.
- Android CI run `50658184351`: completed successfully on 2026-12-20. The workflow includes the Android unit-test/build and APK/package/signature/database verification steps configured by the repository workflow. This is CI evidence only; it is not a physical-device acceptance test and does not establish that the final signed release APK has been built or delivered.
- The phase-2 implementation includes bounded remote ranking parameters, a bounded safe multi-step UI/map workflow, and a local 20-entry configuration audit history.
- The Android command handler has typed responses for precise location (permission/freshness/accuracy/timestamp/provider), device-local time, and approved diagnostics. These code paths still require end-to-end verification through the paired phone and assistant relay.
- Gateway phase-2 PR #4 remains a draft/open change. Its capability registry explicitly reports screenshot capture as `not_implemented` and native feature-module installation as `limited`. Do not claim either capability is fully supported or deployed merely because CI passed.

### Remaining completion gates — not yet verified

1. Review and integrate the Android and gateway phase-2 changes only after their full diffs and CI/deployment state are checked; do not merge a draft solely because one CI run passed.
2. Verify the gateway phase-2 config and capability registry are actually present in the Render production deployment before describing remote config v4 as live.
3. Verify the assistant relay end-to-end with a paired physical phone for fresh GPS, device-local time, diagnostics, route preview, route acknowledgement, remote timer, safe map controls, and rollback. Include permission-denied, stale-GPS, offline-phone, and backend-unavailable cases.
4. Add/execute host-side tests for remote package schema/signature rejection, compatibility bounds, staged activation, health-gate rollback, and offline recovery; retain a last-known-good experience on every failed update.
5. Validate that remote UI packages can replace the in-app navigation/screen composition and expose only precompiled, allowlisted host actions. New arbitrary native Android code, privileged APIs, or a different application package must use a properly signed OS-managed APK update and any required user approval.
6. Produce a release-signed APK only after the above repository/CI gates are satisfied, then verify its package name, signing certificate, version, and embedded Riyadh database. Physical field acceptance remains for the user after delivery.

### Truthful capability boundary

The current remote experience is a signed declarative UI package rendered by the installed Android host, combined with precompiled allowlisted actions and remotely configurable ranking/workflow data. It can evolve the in-app experience within those supported components. It is not an unrestricted plugin runtime and cannot safely download and execute arbitrary native code. The Android platform boundary in this document remains mandatory.

### Current status

Phase-2 source changes and the cited Android CI run are confirmed. The screenshot work is intentionally excluded by the user's instruction. Production gateway deployment, paired-phone end-to-end acceptance, final release signing, and final APK delivery remain open; therefore the promise file is not yet complete.


### Release packaging gap found during final-gate inspection — 2026-12-20

- **Expected:** a release APK can be built and verified as the final user deliverable.
- **Actual:** the current `android/app/build.gradle.kts` defines a release build type but no release signing configuration. The Android Actions workflow runs only `testDebugUnitTest assembleDebug`, verifies debug APKs, and uploads an artifact named `hamed-ai-delivery-2-debug-apk`. The latest successful artifact is therefore a debug/test APK, not a release-signed APK.
- **Affected component:** Android Gradle release configuration / GitHub Actions packaging.
- **Evidence-based cause:** no release signing configuration or release-build step is present in the inspected source/workflow. Whether a suitable signing key is configured elsewhere is not established; do not inspect or expose secret values.
- **Required fix:** establish an authorized release-signing method without committing keystore material or passwords; add a release build and verification workflow that fails closed when signing inputs are absent; verify package ID, version, signing certificate fingerprint, APK signature, and embedded Riyadh DB; upload only the final APK artifact.
- **Acceptance test:** CI produces the release APK from the reviewed candidate, verifies its signature and database, and publishes the APK artifact. No debug APK may be presented as final.
- **Status:** gap documented; no release-signed APK produced or delivered.


### Signed release build preparation — 2026-12-20

- Android phase 2 PR #11 was reviewed for changed-file scope, source patches, CI, and mergeability, then merged into `main`. The older phase-1 draft PR #10 was closed as superseded to avoid duplicate merge paths.
- Gateway phase 2 PR #4 was reviewed for config/capability schema changes and tests, then merged into the Render service's configured deployment branch. Render deployment `dep-dck1hh0m7kps73a7uskg` reached `live` for commit `eed3f57d3d8dcbd45c45055be4ce2c9346e27851`.
- Android application version is advanced to `versionCode 60`, `versionName 2.0.0`.
- Added `.github/workflows/signed-release.yml`, a manual release pipeline that restores a signing keystore only from GitHub Actions secrets, builds release APKs, checks package/version/signature and the embedded Riyadh DB, then uploads only the signed APKs and checksums.
- Added the Gradle release signing configuration. The release workflow intentionally fails closed if any of these four repository Actions secrets are absent: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Secret values must never be committed to source control.
- The Android CI run for the merged source and the new release configuration is still being verified. The manual signed-release workflow has not yet been run; no signed release APK has been produced.
- A persistent app-signing key is an app identity asset: it must be retained securely for all future updates. Do not generate a disposable key per build or substitute the debug key. If no existing release keystore is available, obtain the user's explicit choice to create a new long-lived signing identity and securely preserve it before release signing.


### Release signing credential gate — verified failure

- One-time signed-release workflow run `50660882860` executed from `release/verify-signed-apk` and validated the workflow/job setup.
- It stopped at the intentional fail-closed credential check before keystore restore, build, or artifact upload. GitHub Actions exposed empty values for the four required secret environment variables; the first missing key reported was `ANDROID_KEYSTORE_BASE64`.
- No signing key or signed APK exists in the repository workflow environment yet. This is not a Gradle/build failure.
- Next required input: use the user's existing release keystore (preferred) or obtain explicit authorization to create a new permanent app-signing key. Then place the keystore Base64 and its passwords/alias in repository Actions secrets and rerun the signed-release workflow.
- Never paste the keystore or its passwords into source files, commit history, or public issue/PR comments.


### Execution status re-check — 2026-12-20 21:52 Asia/Riyadh

- Android phase-2 PR #11 is merged into `main` (merge commit `1af6f4d5d906fef124d5b50e78c29927b4110e14`). Its scope includes the signed declarative remote-experience host/runtime, bounded remote ranking policy, safe multi-step workflow, and local configuration audit history.
- Latest observed Android CI run `50661727456` for commit `8151958958827aa666b82ebfd04bc171b9c1d065` completed successfully. This is repository CI evidence, not a physical-phone end-to-end acceptance test.
- Render service `hamed-ai-delivery2-chatgpt-bridge` is configured on the free plan and is not suspended. Its current live deploy is `dep-dck1hh0m7kps73a7uskg`, commit `eed3f57d3d8dcbd45c45055be4ce2c9346e27851`. The latest queried application error-log window returned no error entries. This confirms deployment state only; it does not prove paired-device command execution.
- The user reports that all four required GitHub Actions signing secrets have now been added. The available GitHub connector can read workflow runs and logs but exposes no workflow-dispatch/write action; therefore the new secret values and their presence cannot be independently verified through this connector, and no post-secret signed-release run is visible yet.
- The previous run `50660882860` remains a historical failure from before the user's latest report; it failed at the missing-secret guard and must not be treated as a test of the newly added secrets.
- **Current release gate:** no successful signed Release APK artifact has been observed. Do not mark release signing complete until a new manual run succeeds and the APK's package ID, version, signing certificate fingerprint, signature, and embedded Riyadh database are verified.
- **Remaining promise gates:** physical paired-phone verification of fresh GPS, device-local time, diagnostics, route preview/ACK, timer, remote UI activation and rollback, network loss, permission denial, and recovery; verify all assistant relay operations against the actual paired Build 60 phone. These tests cannot be truthfully marked passed from source inspection or CI alone.
- **Scope boundary retained:** screenshot capture/upload/storage remains excluded from this delivery by the user's recorded no-cost scope decision; the gateway must continue to report it as `not_implemented`. A general arbitrary native feature-module runtime is also not delivered; the host supports bounded declarative UI and precompiled allowlisted actions only. Native code changes require a signed OS-managed APK update.
- **Execution limitation / backlog entry:** the requested action was to start the manual `workflow_dispatch` signed-release workflow after the user added the four secrets. The available GitHub integration in this session provides read-only workflow inspection and retry of existing failed jobs, but no create/dispatch workflow-run operation. Actual result: the new release workflow was not started by the assistant. Cause: missing dispatch capability in the connected tool surface, not a confirmed GitHub permission denial. Required fix: expose an authorized workflow-dispatch action or have the repository owner start the manual workflow from the Actions page. Acceptance test: observe a new run with event `workflow_dispatch`, confirm all signing inputs pass the fail-closed guard without logging values, then verify and retain the signed APK artifact and checksums.


### Fourth execution audit — 2026-12-20 (source-level and live-service recheck)

This entry records additional gaps found by inspecting the actual Android source, the deployed gateway source/configuration, the current Render service/deploy metadata, and the latest GitHub Actions runs. These are not treated as completed merely because an API or requirement is documented.

- **Remote full-experience replacement is not currently enabled:** the deployed `experience.json` is package version 3 and explicitly sets `replace_home: false`. Its content is a demonstration/diagnostic screen, not a production replacement of the delivery app experience. The Android host can stage and preview signed declarative packages, and has activation/rollback code, but the currently deployed package does not replace the home experience. Do not flip this demo package to `replace_home: true`; that would replace the working app with a diagnostic demo and is not an acceptable implementation.
- **Remote feature expansion remains bounded:** the Android runtime accepts only its fixed declarative node types and hard-coded allowlisted actions. It does not install new executable feature modules. This is an intentional Android security boundary, but it means the broad “add new features remotely” requirement is only met for compositions of capabilities already compiled into the host.
- **Assistant-accessible phone actions are implemented in source but not end-to-end verified:** Android source contains handlers for location, device time, diagnostics, wait timer, route preview/draw, and remote rollback, with structured acknowledgements. The gateway exposes authenticated command submission/status and a capability registry. No real paired-device command/acknowledgement test was performed during this audit, so these remain source-present, physical-device-unverified.
- **Visual screenshot feedback remains not implemented:** gateway capability registry marks `app_screenshot_capture` as `not_implemented`. Earlier scope decision excluded screenshot capture/storage to avoid added cost. The requirement remains explicitly incomplete unless the user later authorizes a no-cost/approved implementation.
- **Current deployed gateway:** Render service `srv-dcjh2h61egvs73bkf5dg` is not suspended, auto-deploys from `hamed-ai-delivery2-chatgpt-bridge`, and its latest listed deployment `dep-dck1hh0m7kps73a7uskg` is `live` at commit `eed3f57d3d8dcbd45c45055be4ce2c9346e27851`.
- **Operational observability failure:** a request to retrieve current Render error logs failed with HTTP 503 from the log retrieval backend (`failed to query loki: log retrieval is currently unavailable`). No log conclusion can be drawn from this failed query. Required fix: restore log-query availability and rerun post-deploy error-log verification.
- **Release gate recheck:** latest repository run `50666355814` is Android CI for the documentation commit and succeeded. It is not the signed-release workflow. No signed-release run is evidenced by this check. The signed release remains unbuilt/unverified; do not substitute Android CI success for a signed APK.
- **Required next implementation/test gates:** (1) implement a production-quality remote experience package that actually represents the app's intended delivery workflow before enabling `replace_home`; (2) expand supported remote feature compositions only through reviewed host capabilities and schema versioning; (3) expose a secure assistant-side invocation path for the authenticated gateway without sharing API tokens in chat; (4) run paired-phone end-to-end tests for GPS/time/diagnostics/route-preview/route-start/acknowledgement, permission denial, offline recovery, and remote UI activation/rollback; (5) resolve Render log retrieval 503; (6) execute and verify the signed Release APK workflow and then perform the user's physical-phone acceptance tests.
- **Status:** additional gaps verified at source/configuration/service-metadata level. No APK was built in this audit, no phone was commanded, no physical-device acceptance test was performed, and no screenshot was captured. This entry is append-only and must remain part of the release checklist.


### Signed-release automation update — 2026-12-20

- The signed-release workflow was changed to run automatically on pushes to `main` that modify `android/**` or the signed-release workflow itself, while retaining manual dispatch. This avoids depending on a separate manual launch for the current app-source release gate.
- The change was committed as `52d913b9226b38adbcf0c10cee193e310db56ba7`.
- GitHub Actions created signed-release run `50666756619` for that commit. At the time of this entry, the run existed and its `release` job was still queued. This is evidence that the build was triggered, **not** evidence that it succeeded or produced an APK.
- Next gate: inspect the completed run, validate all release checks and artifact checksums/signature, and only then mark the signed APK build complete.


### Release failure diagnosis and correction — 2026-12-20

- Run `50666756619` did **not** fail during compilation or APK assembly. The signed APK build and unit-test step completed successfully; keystore restoration and Riyadh database download/validation also passed.
- The release gate failed in metadata verification because the runner did not have the standalone `apkanalyzer` command on PATH (`apkanalyzer: command not found`). Artifact upload was consequently skipped. No release artifact is accepted from this run.
- Corrective change committed as `c193ced6ee2d5514e9c7930be03478eda3eeb454`: replace the unavailable `apkanalyzer` invocation with the Android SDK Build Tools `aapt dump badging` metadata parser, while retaining package/version assertions, apksigner verification, embedded database hash/integrity/count checks, and artifact upload.
- This correction triggers a fresh signed-release run. Its result must be inspected before reporting the APK as delivered. This is a build-pipeline fix only; it does not complete the outstanding remote-experience implementation or physical-device acceptance tests.
