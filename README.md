# FermApp

Farm management platform: parcels on a map, crop rotation, real-time field work and irrigation, weather, soil, satellite imagery, costs, reports, an on-phone agronomy copilot and an AI assistant.

## Download the app

| | File | Demo account |
|---|---|---|
| 📱 Android | **[Download/FermApp.apk](Download/FermApp.apk)** | `demo@fermapp.local` / `FermApp-demo-2026` |
| 💻 Windows | `Download/FermApp-Windows.msi` (after `gradlew packageMsi`) or `Start-FermApp-Desktop.bat` | the same |

The app connects to the online server at `https://fermapp-api.onrender.com`, so nothing else needs to be installed. The installation steps are in [Download/INSTALL.txt](Download/INSTALL.txt). Every build copies the APK and the Windows installer to this folder.

## For the judges

FermApp is one Kotlin Multiplatform app that runs on **Android** and on the **desktop** (Windows, and also macOS and Linux through the JVM), with a Kotlin server behind it. The 300-word essay is in [ESSAY.md](ESSAY.md).

### Run it

| Platform | Fastest way | From source |
|---|---|---|
| Android 8.0+ | Install [Download/FermApp.apk](Download/FermApp.apk) on a phone (allow installs from unknown sources) | JDK 21 and the Android SDK, then `./gradlew :composeApp:installDebug` with a phone connected over USB |
| Windows | `Download/FermApp-Windows.msi` when it is there, or double-click `Start-FermApp-Desktop.bat` | JDK 21, then `./gradlew :composeApp:run` (on Windows: `gradlew.bat :composeApp:run`) |
| macOS, Linux | | JDK 21, then `./gradlew :composeApp:run` |

Sign in with **`demo@fermapp.local`** and **`FermApp-demo-2026`**. The demo farm has parcels, crop history, machines and a task, so every screen has data.

The server runs on a free plan that sleeps after 15 idle minutes: the first sign-in after a pause can take about a minute.

### Try these

1. **Home**: the farm at a glance, with cultivated and free area, weather alerts, work in progress and crops of the year.
2. **Map**: the parcels on satellite imagery. Tap a parcel for its summary; **long-press** it to open the action wheel, then start field work (for example *Sowing*), schedule it or start irrigation.
3. **Work**: the field work just started, with live progress and the finish time worked out from the machine's width, speed and efficiency.
4. **A parcel's sheet** (*Open parcel* on the map): crops and rotation advice, economic analysis (cost per hectare and profit), tillage systems, soil, weather and work windows, water and satellite.
5. **More > AI assistant > Copilot**: ask *"What should I sow on North 3 next year?"*, *"When should I harvest?"* or *"What is the expected farm profit this season?"*. The copilot works out the answer on the device, from the farm's data, and can add the tasks it suggests to **To Do**.
6. **More > Financial dashboard**, **Calendar**, **Irrigation** and **Reports** (PDF and Excel export).

### Kotlin Multiplatform

| Code | Kotlin lines | Runs on |
|---|---|---|
| `shared/src/commonMain`: agronomic rules, economics, rotation, work maths, the copilot engine | 9,751 | Android, desktop |
| `composeApp/src/commonMain`: every screen (Compose Multiplatform), navigation, data layer, offline store, live updates | 15,888 | Android, desktop |
| `composeApp/src/androidMain`: Google Maps, Keystore, file picker, location | 356 | Android |
| `composeApp/src/desktopMain`: satellite tile map drawn in Compose, DPAPI storage, window | 916 | Desktop |

**95.3% of the app's code is shared** between the platforms; only maps, secure storage and files are written per platform, behind `expect`/`actual` declarations. The domain rules are covered by 138 tests in `shared/src/commonTest` (`./gradlew :shared:jvmTest`). The server in [apps/api](apps/api) is also Kotlin (Spring Boot).

### Notes

- The Android map uses Google Maps. The APK in `Download` includes a key; a build from source needs your own key in `fermapp.mapsKey` (see [Mobile app](#mobile-app)), otherwise the Android map stays empty. The desktop map needs no key.
- The copilot also works without any key. With `fermapp.geminiKey`, it uses Gemini only to word its answers.

| Module | Role |
|---|---|
| [composeApp](composeApp) | The app in Kotlin, Compose Multiplatform for Android and Windows (JVM desktop) |
| [shared](shared) | The domain layer in Kotlin Multiplatform: agronomic rules, economics, rotation, the copilot engine |
| [apps/api](apps/api) | Spring Boot API in Kotlin: JPA, Flyway, PostgreSQL, Redis and Socket.IO |
| [docs](docs) | Architecture, API, flows, plan and deployment |

## Structure of the mobile app

| Layer | Where | Contents |
|---|---|---|
| Domain | `shared/src/commonMain/kotlin/ro/fermapp/domain` | Pure Kotlin rules with no UI or platform code, tested in `shared/src/commonTest` |
| Data | `composeApp/.../app/data` | The REST client (Ktor), the query cache, offline storage and outbox, the session, live updates (Socket.IO) and the copilot's repository |
| Presentation | `composeApp/.../app/presentation` | Screens, components, theme, the loading screen, the copilot (MVVM, `StateFlow`) and the parcel action wheel |
| Navigation | `composeApp/.../app/navigation` | Type-safe routes, the tabs and the `Navigator` |
| Dependency injection | `composeApp/.../app/di` | `AppContainer` wires services and ViewModels by hand, the same way on Android and Windows |
| Platform | `composeApp/src/androidMain`, `desktopMain` | Maps (Google Maps on Android, Google or Esri satellite tiles on Windows), secure storage (Keystore, DPAPI), files, location |

## Quick start on Windows

1. Install Java 21 ([Adoptium](https://adoptium.net)).
2. Double-click `Start-FermApp-Desktop.bat` for the Windows app, or install `Download/FermApp.apk` on a phone. Both use the online server.
3. Sign in with `demo@fermapp.local` and the password `FermApp-demo-2026`.

To work on the server itself, double-click `Start-FermApp.bat`: it starts a local PostgreSQL database and the API with the demo farm, and shows the address phones on your network use. Build the app with `-Pfermapp.apiUrl=http://<that address>` to use it.

## Mobile app

You need JDK 21 and the Android SDK (`local.properties` points to it).

```bash
./gradlew :shared:jvmTest            # domain tests
./gradlew :composeApp:assembleDebug  # Download/FermApp.apk
./gradlew :composeApp:installDebug   # installs on a connected phone or emulator
```

The API address and the optional keys are build properties:

```bash
./gradlew :composeApp:installDebug -Pfermapp.apiUrl=http://192.168.1.20:4000 -Pfermapp.mapsKey=YOUR_KEY
```

| Property | Environment variable | Default |
|---|---|---|
| `fermapp.apiUrl` | `FERMAPP_API_URL` | `https://fermapp-api.onrender.com`, the online server (set in `gradle.properties`) |
| `fermapp.mapsKey` | `GOOGLE_MAPS_API_KEY` | none: the Android map stays empty |
| `fermapp.desktopMapsKey` | `GOOGLE_MAPS_DESKTOP_KEY` | none: the Windows map shows Esri imagery |
| `fermapp.geminiKey` | `GEMINI_API_KEY` | none: the copilot answers from the phone's own computation |
| `fermapp.geminiModel` | `GEMINI_MODEL` | `gemini-3.5-flash-lite` |

### Local server for a phone on another network

The online server already works on any network. To expose a server running on this computer instead, double-click `Start-FermApp-Online.bat`. It starts the server if it is not running, opens a temporary Cloudflare tunnel (`https://….trycloudflare.com`, cloudflared is downloaded into `build/tools` when missing) and builds the APK with that address. When a phone is connected over USB, it installs it too. The address changes at every start, so rebuild and reinstall the APK each time. Keep the window open while the app is used.

Keep keys in `~/.gradle/gradle.properties`, not in the project's `gradle.properties`, which is committed.

## Windows app

The same Compose UI and shared domain code run as a desktop app on Windows (it also runs on macOS and Linux, where the Gradle command works the same way). It needs only JDK 21; no Android SDK.

1. Double-click `Start-FermApp-Desktop.bat`, or run:

```bash
./gradlew :composeApp:run
```

2. Sign in with `demo@fermapp.local` and `FermApp-demo-2026`.

It uses the online server. To try it against another server, pass `-Pfermapp.apiUrl=https://…`, for example `http://localhost:4000` with `Start-FermApp.bat` running. The copilot uses Gemini when `GEMINI_API_KEY` is set in the environment; the key is never written into an installer.

### Windows installer

```bash
./gradlew :composeApp:packageMsi    # composeApp/build/compose/binaries/main/msi/FermApp-1.0.0.msi
```

The installer bundles its own Java runtime, adds a Start menu entry and installs per user. The API address is fixed at build time: build it with `-Pfermapp.apiUrl=…` pointing to the server the app should use.

What differs from the phone:

| Feature | Android | Windows |
|---|---|---|
| Map | Google Maps, hybrid | Google satellite tiles with roads and labels (Map Tiles API) when `fermapp.desktopMapsKey` is set, otherwise Esri World Imagery; drag to pan, mouse wheel, double-click or the + / − buttons to zoom (animated); sharper tiles on scaled displays |
| Parcel action wheel | Long press on a parcel | Right-click a parcel (keep the button down and drag onto an action, or release and click one); Esc closes it |
| Parcel hover | None | Highlight, hand cursor and a tooltip with the parcel's name and area |
| Back | System back gesture | Esc |
| Window | Full screen | Remembers its size, position and maximized state |
| Session storage | Android Keystore | Windows DPAPI (only the same Windows account can read it) |
| Offline cache and outbox | App storage | `%APPDATA%\FermApp` |
| Location | GPS | None: the map frames the farm's parcels |
| Photos and files | System picker and camera | Windows file dialog |

## Server

`Start-FermApp.bat` runs this command; on macOS or Linux run it yourself:

```bash
cd apps/api
./mvnw -q spring-boot:test-run -Dspring-boot.run.main-class=com.fermapp.api.DevLocalKt
```

It keeps the database in `apps/api/.tmp/pgdata` (port 54320) and creates `apps/api/.env` on the first run. To use your own PostgreSQL and Redis instead:

```bash
cp apps/api/.env.example apps/api/.env
cd apps/api
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

The database migrations (Flyway) run when the API starts. Set `SEED_DEMO_DATA=true` in `apps/api/.env` to load the demo farm. The API listens on `http://localhost:4000`, with Swagger at `http://localhost:4000/api/docs`.

## Keys for external services

Open-Meteo, SoilGrids and NASA POWER work without a key. The server's keys are configured in `apps/api/.env`.

| Variable | Enables | Without a key |
|---|---|---|
| `OPENWEATHER_API_KEY` | OpenWeatherMap alerts | Alerts use Open-Meteo |
| `SENTINEL_CLIENT_ID`, `SENTINEL_CLIENT_SECRET` | NDVI, NDRE and Health Index | The Satellite screen explains the missing configuration |
| `ANTHROPIC_API_KEY` | The server's AI assistant | The assistant gives a summary calculated from the parcel data |

## Checks

```bash
./gradlew :shared:jvmTest :composeApp:assembleDebug   # domain tests and the Android build
cd apps/api && ./mvnw test                            # API unit and web-layer tests
cd apps/api && ./scripts/api-contract-check.sh        # API contract against the last commit
```

The OpenAPI document is served live at `/api/docs.json`.

## Documentation

1. [Architecture, structure and roles](docs/01-architecture.md)
2. [API endpoints](docs/02-api-endpoints.md)
3. [Flows and wireframes](docs/03-flows-wireframes.md)
4. [Implementation plan and estimates](docs/04-plan-estimates.md)
5. [Deployment and scaling for 1,000+ farms](docs/05-deployment-scaling.md)
6. [Permanent online server (Render and Neon)](docs/06-online-server.md)
7. [PostgreSQL schema](docs/schema.sql), [Flyway migrations](apps/api/src/main/resources/db/migration) and [JPA entities](apps/api/src/main/kotlin/com/fermapp/api/persistence/entity)

## License

FermApp is released under the [MIT License](LICENSE). The bundled fonts (Inter, Inter Tight, Lora, Nunito Sans) are under the SIL Open Font License; their licenses are in [composeApp/licenses](composeApp/licenses).
