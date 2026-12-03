# City Walk

City Walk is a six-stop, offline walking tour of Brooklyn Heights and DUMBO.
Explore shows a stylized 3D New York neighborhood and the stories behind each
stop. Walk opens the next stop when you arrive within 40 metres of its real
location. Start at High Street station and finish at the DUMBO waterfront
after about 1.5 km, or 20 minutes before stops.

## Run the tour

Both apps use the checked-in files under `assets/`. An internet connection is
needed for the first dependency download. Once installed, the city, stop text
and route are bundled and work offline.

### iOS Simulator

Open the iOS project in Xcode, select the **CityWalk** scheme and an iPhone
simulator, and choose **Run**. The course submission uses an iPhone Simulator
build with a screen recording. Apple Developer Program enrollment is unnecessary
for this build.

### Android

Open `android/` in Android Studio and let Gradle sync. Use an emulator system
image with Google Play services or a compatible Android phone. Run the **app**
configuration or build and install the debug APK with the SDK platform tools.

```sh
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Take the tour

| Stop | Address |
|---|---|
| Subway Plaza | High Street station, Cadman Plaza West |
| Bodega Corner | Prestige Market, 60 Henry St |
| Firehouse | Engine 205 and Ladder 118, 74 Middagh St |
| Pocket Park | Fruit Street Sitting Area, Columbia Heights and Cranberry St |
| Brownstone Row | Cranberry and Willow, near 19 Cranberry St |
| Rooftop View | Time Out Market street entrance, 55 Water St |

In **Explore**, use the map or stop list to move the camera and read a story.
**Walk** requests foreground location to open the next stop as you approach.
The app checks location only during a foreground walk. If permission is denied
or a usable fix is unavailable, Explore still works. **Read Aloud** uses an
installed offline English voice when a bundled recording is unavailable.

The map is a schematic. At the last stop, **View whole route** frames the model
and **Share route** opens the system share sheet.

## Edit or verify the tour

Edit `assets/waypoints.json` and rebuild both apps. `scene.position` and
`scene.lookAt` are three-dimensional coordinates in metres, with Y up.
`geo.lat` and `geo.lng` are the actual GPS point. Keep `radiusM` at 40.
A recording may be referenced with an `audio` path relative to `assets/`.
Validate the content before rebuilding.

```sh
python3 tests/check_content.py
```

Simulate arrivals by injecting the six coordinates from the JSON in sequence.
For Android Emulator, use `adb emu geo fix LONGITUDE LATITUDE`. For iPhone
Simulator, use `xcrun simctl location booted set LATITUDE,LONGITUDE`. Allow
location and dismiss each arrival sheet before moving to the next stop. Start
outside the first radius and try a later stop first to verify ordered arrival.

## Polyfork and sources

The development asset pipeline uses the free [New York City Kit](https://polyfork.dev/kit/nyc-city-kit-fbca88).
Download the kit using a free Polyfork account. For Codex CLI, connect the
account MCP endpoint and sign in.

```sh
codex mcp add polyfork --url https://polyfork.dev/mcp/account
codex mcp login polyfork
cp .env.example .env
```

Put any development-only key in the local `.env` file. The app bundles use the
generated GLB and contain no Polyfork credentials or runtime service dependency.

The city mesh uses Polyfork’s public low-poly models under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). City Walk composes
the assets into a seeded neighborhood and modifies the geometry for native
mobile loading. [Polyfork licensing terms](https://polyfork.dev/licensing)

Route anchors use [MTA entrance data](https://data.ny.gov/Transportation/MTA-Subway-Entrances-and-Exits-2024/i9wp-a4ja/about_data),
[NYC GeoSearch](https://geosearch.planninglabs.nyc/), and
[OpenStreetMap](https://www.openstreetmap.org/way/1256935439). The firehouse
date comes from [NYC PLUTO](https://data.cityofnewyork.us/resource/64uk-42ks.json?bbl=3002160022)
and its architect from the [NYC Landmarks record](https://www.nyc.gov/assets/dcas/downloads/pdf/cityrecord/2015/cityrecord-05-20-15.pdf#page=27).
Pedestrian distance was estimated with [OSRM pedestrian routing](https://routing.openstreetmap.de/).
