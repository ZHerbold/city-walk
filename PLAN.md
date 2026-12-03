# City Walk implementation plan

Build an offline, six-stop Brooklyn Heights and DUMBO tour for visitors and
remote learners. The route explains how transit, small shops, public services,
parks, rowhouses, and the waterfront shape the neighborhood.

## Scope

Two native apps share one GLB and one waypoint file. Explore shows the city and
all six stops through a 3D camera, schematic map, and accessible stop list. Walk
uses foreground location to open the next stop within 40 metres. Both modes
provide readable descriptions and on-device narration. Stop six provides the
whole-route view and share sheet. The scope excludes accounts and payments.

## Milestones for December 3, 2026 (Eastern)

| Milestone | Target | Acceptance |
|---|---:|---|
| M1 Setup | 1:00 a.m. | A repo, prompt history, free Polyfork access and native app projects. Launch on both test targets. |
| M2 City | 3:00 a.m. | Seed 7, 4 × 3 NYC city exported once. The same local GLB renders in RealityKit and SceneView. |
| M3 Waypoints | 5:30 a.m. | Six scoped GPS pins and scene views. All six are reachable by map and camera. |
| M4 Walk | 8:15 a.m. | Both native providers replay ordered GPS arrivals. Narration and location-denied Explore work. |
| M5 Hand-in | 10:30 a.m. | Public repo, README, screenshots and demo, a runnable iPhone Simulator build and Android test APK. |

## Asset list

Start with [Polyfork’s free NYC Kit](https://polyfork.dev/kit/nyc-city-kit-fbca88).
The following triangle counts are catalog counts per model instance.

| Stop | Model | Triangles |
|---|---|---:|
| Subway Plaza | `subway-entrance-9ccc8b`, `plaza-tile-23b48e` | 1,900 + 294 |
| Bodega Corner | `corner-shop-5aec8c`, `shop-awning-f47171` | 2,887 + 180 |
| Firehouse | `fire-station-e2b756`, `fire-hydrant-b68b17` | 2,282 + 525 |
| Pocket Park | `park-bench-dc8b62`, `street-tree-0d33f3` | 756 + 272 |
| Brownstone Row | `brownstone-row-house-1b84fd` | 3,050 |
| Rooftop View | `rooftop-water-tower-b38362`, `roof-bulkhead-0f0acc` | 608 + 336 |

## Risks and tests

- GLB import and performance. Test both importers early. Merge static geometry
  by material and verify visual framing on each platform. Target 30 fps on a
  mid-range physical phone and record the actual measurement if available.
- GPS drift. Reject stale and inaccurate fixes and test that only the next stop
  opens. Use simulated positions on both platforms and log field testing separately.
- Battery. Subscribe to location only during an active foreground walk and stop
  when it ends. Keep route content and narration local.
- Review offline launch, all six viewpoints, stop sheets, speech, large text,
  screen reader labels, permission denial, and installation from the README alone.

## Changelog

- **December 3, 2026** — The approved iPhone Simulator build replaces TestFlight
  and physical-iPhone testing. Android retains an installable debug APK.
- **December 3, 2026** — Changed the first two street anchors from Borough Hall
  and Lassen & Hennigs to High Street station and Prestige Market. Pedestrian
  routing measured 1,507 m and about 20 minutes for the revised route. The stop
  themes, order, and remaining anchors are the same.
- **December 3, 2026** — Exported seed 7 with the 4 × 3 grid using Node.
  Added the subway and corner shop to the generated layout. Retained close-up
  landmark detail and simplified the surrounding blocks. Baked the kit's
  colors into an embedded texture for GLTFKit2 and SceneView. The final
  24,503,948-byte GLB has 316,613 triangles and one mesh primitive.
- **December 3, 2026** — Used the installed Java 25 toolchain with Gradle 9.8.1
  and AGP 9.3.3 for Android. Kept SDK 36, SceneView 4.18.0 and Fused Location
  21.4.0.
- **December 3, 2026** — Review caught an iOS arrival race during sheet
  dismissal and an Android dismissal that reset the final viewpoint too early.
  Fixed both and adjusted Android overview framing and the header at large text.
- **December 3, 2026** — Both native apps built from a clean clone. The shared
  GLB and waypoint checks pass, and both packages contain byte-identical copies
  of those files. iPhone 17 Simulator Explore and six-stop GPS tests passed.
  The API 37 Android emulator rendered with networking disabled and opened
  all six stops from injected GPS fixes. Physical field tests, phone frame rate
  and battery measurements are pending access to a test phone and the route.
- **December 3, 2026** — The public iPhone Simulator package uses a Release
  build from a clean checkout. This removes identifying local paths that were
  present in the development binary.
