# Hamed AI Delivery 2

**Next-generation intelligent delivery navigation for Android.**

An independent second-generation project focused on reliable driver navigation, intelligent restaurant-cluster discovery, a clean Arabic/English experience, and resilient offline operation.

## Project status
The repository foundation and execution plan are being established. No APK is claimed to exist yet.

## Principles
- Build independently; keep the previous Hamed AI Delivery repository unchanged.
- Treat the Riyadh SQLite source as immutable and access it read-only.
- Discover restaurant clusters rather than ranking only isolated restaurants.
- Use one trusted location pipeline for map matching, arrow movement, route progress, and camera follow.
- Label estimates and cached/stale data honestly; never invent traffic or order demand.
- Require automated CI and physical-device acceptance before release claims.

## Engineering references
- [Execution plan](docs/EXECUTION_PLAN.md)
- Previous implementation reference: https://github.com/hamedalhomdi11-code/Hamed-AI-delivery

## Current status
- [x] New repository located and write access confirmed.
- [x] Existing project and prior implementation inspected at repository/documentation level.
- [ ] Database snapshot retrieved and independently verified.
- [ ] Android application skeleton and CI created.
- [ ] First debug APK built and verified.
