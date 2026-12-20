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
