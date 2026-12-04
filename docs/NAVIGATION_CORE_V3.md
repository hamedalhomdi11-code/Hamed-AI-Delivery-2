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
