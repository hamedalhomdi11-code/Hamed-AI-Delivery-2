# Navigation Core V3 — replacement implementation

## Kickoff
The user authorized implementation on 2026-12-04. This branch is isolated from main and the earlier navigation implementation.

## Non-negotiable boundary
- V3 owns route-follow state, map matching, prediction, heading, route progress, arrival gating, and reroute decisions.
- No dependency on RoutePlan, RouteProgress, ContinuousNavigationMotion, NavigationSession, or UI state.
- Map marker, route progress rendering, camera, maneuver panel, and voice guidance must consume one immutable NavigationFrameV3.
- A route provider must supply actual road-network geometry and turn restrictions. The core must not draw guessed roads or claim legality when the provider cannot establish it.
- Riyadh restaurant/cluster data is not a road graph and must never be used as one.

## Implemented in this stage
- Standalone geographic primitives and road-route contract.
- Local metric projection and candidate scoring using lateral distance, heading agreement, and route continuity.
- One synchronized navigation state with bounded motion prediction and smooth correction.
- Off-route hysteresis with explicit REROUTE_REQUIRED state.
- Arrival requires both route-end progress and proximity to the actual destination.
- Unit tests for road projection, opposite-direction parallel roads, monotonic prediction, off-route detection, and unreliable GPS.

## Remaining integration gates
1. Implement/select a routing provider with documented Riyadh road coverage, one-way restrictions, turn restrictions, and legal turnarounds. Public OSRM demo is not a production-grade guarantee.
2. Replace old route/session state in the app shell with NavigationCoreV3; retain only thin rendering adapters at the UI boundary.
3. Make camera, arrow, route line, distance, and voice consume the same frame.
4. Add provider-driven rerouting from the latest fix and prevent stale requests from replacing newer routes.
5. Run Kotlin unit tests and Android CI; then validate on a physical device across Riyadh local streets and parallel carriageways.
6. Publish APK only after CI artifact and package/signature checks succeed.


## V3 app integration status

The clean V3 branch now connects the Android navigation screen to `NavigationCoreV3` as its single motion/progress owner. The frame-clock camera and user marker read the V3 frame; route requests use `RiyadhRoutingProviderV3`; live GPS updates feed V3; persistent off-route state requests a fresh route from the current GPS fix. The former `ContinuousNavigationMotion` and `RiyadhRouter.route(...)` call paths have been removed from `MainActivity`.

## Routing provider limitation

`RiyadhRoutingProviderV3` currently calls the public OSRM demo endpoint over the network and consumes OpenStreetMap-derived driving routes, geometry, and maneuver steps. This is an integration adapter, not a self-hosted or offline Riyadh road graph. Turn restrictions and one-way rules are only as complete as the upstream OSM data; no claim of legal-route completeness is made. The public demo service has no production SLA. A production-grade release still requires a controlled routing deployment with a pinned Riyadh OSM extract, regular updates, service monitoring, and offline/fallback strategy.

## Validation gates

1. GitHub Actions must compile and run unit tests after this integration commit.
2. Install the resulting APK on the physical Android phone and grant precise location while using the app.
3. Test route planning on known one-way roads, parallel roads, divided roads, roundabouts, and legal U-turn locations in Riyadh.
4. Test off-route recovery by safely stopping and moving to a nearby parallel street; confirm a new route starts from the new GPS fix.
5. Compare maneuver timing, remaining distance, arrow, camera, and arrival state against the physical road and a trusted navigation reference.
6. Do not call the navigation field-tested or production-ready until those device/road tests are completed and recorded.
