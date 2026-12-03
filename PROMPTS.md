# Prompt history

All dates and times use Eastern time. The first two timestamps are approximate.

## 2026-12-02 23:56 · Codex

**Prompt:** Look at the latest downloaded pdf and move it here in this directory. It should be about making a city

**MCP calls:** None.

**Result:** Verified the City Walk project brief with PDFKit and moved it from Downloads to the project.

**Kept / changed:** Kept the PDF as the local brief.

## 2026-12-03 00:00 · Codex

**Prompt:** Go ahead and read the pdf. Create a plan from that pdf. Be detailed and and complete. Ask me for anything you need confirmed. The plan should follow the PDF as closely as possible

**MCP calls:** Polyfork `get_kit`.

**Result:** Read all 16 pages and proposed the five implementation milestones. Confirmed NYC, a December 3 deadline, and iPhone Simulator in place of TestFlight.

**Kept / changed:** Kept the native app stacks, all six stops, the shared GLB and data, and the Android APK. The iOS deliverable changed to the approved Simulator build and demo.

## 2026-12-03 00:22 · Codex

**Prompt:** Implement the plan.

**MCP calls:** Polyfork `get_kit`, `who_am_i`, `list_kits`, `get_asset`, and
`preview_scene`.

**Result:** Initialized Git, exported the NYC kit's seeded city, verified all six
stop addresses and the 1.5 km routing estimate, and built both native apps.

**Kept / changed:** Added the native apps, export scripts, documentation, shared
assets, and tests. Kept the final merged city and the six-stop route. Replaced
the first two provisional GPS locations to meet the route-length target. See
the plan changelog for implementation and test details.

## 2026-12-03 00:34 · Codex

**Prompt:** keep going

**MCP calls:** None.

**Result:** Continued the simulator and emulator walkthroughs, review fixes, and
release packaging.

**Kept / changed:** Retained the verified shared asset export and continued
testing the native builds.

## 2026-12-03 00:51 · Codex

**Prompt:** go for it. No private info in there right?

**MCP calls:** None.

**Result:** Confirmed authorization for the public GitHub hand-in. Checked the
tracked source and release files for credentials, signed download links, and
identifying local paths.

**Kept / changed:** Kept the PDF, credentials, and private session material local.
Rebuilt the Simulator package as a Release build after the scan found a local
path in the development binary.
