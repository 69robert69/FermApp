<div align="center">

<img src="docs/images/logo.svg" width="96" alt="FermApp logo" />

# FermApp

**Farm management in one app: on your phone and on your computer.**

*This is my submission for the Kotlin Student Coding Competition.*

Parcels on a map · crop rotation · live field work and irrigation · weather and soil · satellite imagery · costs and reports · an on-device agronomy copilot

![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Windows](https://img.shields.io/badge/Windows-desktop-0078D4?logo=windows&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-API-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-database-4169E1?logo=postgresql&logoColor=white)
![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-e7f352)

[**▶ Video**](https://youtu.be/ZZT1k-UhbIQ) · [**Download**](#-download) · [**Try it**](#-try-it-in-5-minutes) · [**Architecture**](#%EF%B8%8F-architecture) · [**Development**](#%EF%B8%8F-development) · [**Docs**](#-documentation)

<img src="docs/images/hero.jpg" alt="FermApp on Windows and Android" />

</div>

---

## 🎬 Watch the video

<div align="center">

<a href="https://youtu.be/ZZT1k-UhbIQ"><img src="docs/images/video-thumb.jpg" width="720" alt="Watch the FermApp video on YouTube (1:52)" /></a>

<sub>A 2-minute tour: the map, live field work, the copilot and the shared Kotlin code. <a href="https://youtu.be/ZZT1k-UhbIQ">Open on YouTube</a></sub>

</div>

## ✨ What it does

| | |
|---|---|
| 🗺️ **Farm on a map** | Every parcel on satellite imagery, with area, crop and history. Tap a parcel for its summary. |
| 🎯 **Action wheel** | Long-press a parcel on Android (right-click on Windows) to start sowing, spraying or irrigation, schedule work or add a photo. |
| ⏱️ **Live field work** | Progress and finish time come from the machine's width, speed and efficiency, and are shared live with the whole team. |
| 🌱 **Agronomy** | Crop rotation advice, tillage systems, soil data, weather alerts and work windows for every parcel. |
| 🤖 **Copilot** | Ask *"What should I sow on North 3 next year?"*. It plans the steps and turns each one into a task. It runs on the device, even with no signal. |
| 💶 **Economics** | Cost per hectare, profit, a financial dashboard and PDF and Excel reports. |
| 📴 **Offline first** | Changes wait in an outbox and sync in order when you're back online, with nothing applied twice. |

## 📸 Screenshots

| Home | Map | Parcel sheet |
|:---:|:---:|:---:|
| <img src="docs/images/home.jpg" alt="Home screen" /> | <img src="docs/images/map.jpg" alt="Satellite map with parcels" /> | <img src="docs/images/parcel.jpg" alt="Parcel sheet" /> |
| **Field work** | **Copilot** | **Financial dashboard** |
| <img src="docs/images/work.jpg" alt="Live field work" /> | <img src="docs/images/copilot.jpg" alt="Copilot answer" /> | <img src="docs/images/finance.jpg" alt="Financial dashboard" /> |

<table>
<tr>
<td width="260" align="center"><img src="docs/images/android.jpg" width="230" alt="Action wheel on Android" /><br/><sub><b>Android</b>: the action wheel on the map</sub></td>
<td>

### 🎬 The copilot in action

<img src="docs/images/copilot-demo.gif" alt="The copilot reads the farm data, says what is missing, then plans the season" />

It reads the farm's data first, says what it doesn't know, then plans the season step by step.

</td>
</tr>
</table>

## ⬇ Download

| Platform | File | Demo account |
|---|---|---|
| 💻 **Windows 10/11** | **[FermApp-Windows.msi](https://github.com/69robert69/FermApp/releases/latest/download/FermApp-Windows.msi)** | `demo@fermapp.local` / `FermApp-demo-2026` |
| 📱 **Android 8.0+** | **[FermApp.apk](https://github.com/69robert69/FermApp/releases/latest/download/FermApp.apk)** | the same |

Both files are attached to the [latest release](https://github.com/69robert69/FermApp/releases/latest). On Windows, double-click the installer and FermApp appears in the Start menu. On Android, open the APK and allow installs from unknown sources.

The app connects to the online server at `https://fermapp-api.onrender.com`, so nothing else needs to be installed. The installation steps are also in [Download/INSTALL.txt](Download/INSTALL.txt).

> [!NOTE]
> The server runs on a free plan that sleeps after 15 idle minutes. The first sign-in after a pause can take about a minute.

## 🏆 For the judges

FermApp is one Kotlin Multiplatform app that runs on **Android** and on the **desktop** (Windows, and also macOS and Linux through the JVM), with a Kotlin server behind it. The 300-word essay is in [ESSAY.md](ESSAY.md), and a 2-minute screencast is on [YouTube](https://youtu.be/ZZT1k-UhbIQ).

### Run it

| Platform | Fastest way | From source |
|---|---|---|
| Android 8.0+ | Install [FermApp.apk](https://github.com/69robert69/FermApp/releases/latest/download/FermApp.apk) on a phone (allow installs from unknown sources) | JDK 21 and the Android SDK, then `./gradlew :composeApp:installDebug` with a phone connected over USB |
| Windows | Install [FermApp-Windows.msi](https://github.com/69robert69/FermApp/releases/latest/download/FermApp-Windows.msi) from the latest release | JDK 21, then `./gradlew :composeApp:run` (on Windows: `gradlew.bat :composeApp:run`) |
| macOS, Linux | | JDK 21, then `./gradlew :composeApp:run` |

Sign in with **`demo@fermapp.local`** and **`FermApp-demo-2026`**. The demo farm has parcels, crop history, machines and a task, so every screen has data.

### 🧭 Try it in 5 minutes

1. **Home**: the farm at a glance, with cultivated and free area, weather alerts, work in progress and crops of the year.
2. **Map**: the parcels on satellite imagery. Tap a parcel for its summary. **Long-press** it to open the action wheel, then start field work (for example *Sowing*), schedule it or start irrigation.
3. **Work**: the field work just started, with live progress and the finish time worked out from the machine's width, speed and efficiency.
4. **A parcel's sheet** (*Open parcel* on the map): crops and rotation advice, economic analysis (cost per hectare and profit), tillage systems, soil, weather and work windows, water and satellite.
5. **More > AI assistant > Copilot**: ask *"What should I sow on North 3 next year?"*, *"When should I harvest?"* or *"What is the expected farm profit this season?"*. The copilot works out the answer on the device, from the farm's data, and can add the tasks it suggests to **To Do**.
6. **More > Financial dashboard**, **Calendar**, **Irrigation** and **Reports** (PDF and Excel export).

### Kotlin Multiplatform: 95.3% shared code

| Code | Kotlin lines | Runs on |
|---|---:|---|
| `shared/src/commonMain`: agronomic rules, economics, rotation, work maths, the copilot engine | 9,751 | Android, desktop |
| `composeApp/src/commonMain`: every screen (Compose Multiplatform), navigation, data layer, offline store, live updates | 15,888 | Android, desktop |
| `composeApp/src/androidMain`: Google Maps, Keystore, file picker, location | 356 | Android |
| `composeApp/src/desktopMain`: satellite tile map drawn in Compose, DPAPI storage, window | 916 | Desktop |

Only maps, secure storage and files are written per platform, behind `expect`/`actual` declarations. The domain rules are covered by **138 tests** in `shared/src/commonTest` (`./gradlew :shared:jvmTest`). The server in [apps/api](apps/api) is also Kotlin (Spring Boot).

> [!TIP]
> The Android map uses Google Maps. The APK in `Download` includes a key; a build from source needs your own key in `fermapp.mapsKey` (see [Mobile app](#-mobile-app)), otherwise the Android map stays empty. The desktop map needs no key. The copilot also works without any key; with `fermapp.geminiKey`, it uses Gemini only to word its answers.

## 🏗️ Architecture

```mermaid
flowchart LR
  subgraph Client["composeApp · Compose Multiplatform"]
    UI["Screens · MVVM"] --> Data["Data layer<br/>Ktor · cache · offline outbox"]
    UI --> Domain["shared · domain rules<br/>economics · rotation · copilot"]
  end
  Data -- "REST + Socket.IO" --> API["apps/api · Spring Boot"]
  API --> PG[("PostgreSQL")]
  API --> Redis[("Redis")]
  API --> Ext["Open-Meteo · SoilGrids<br/>NASA POWER · Sentinel"]
```

| Module | Role |
|---|---|
| [composeApp](composeApp) | The app in Kotlin, Compose Multiplatform for Android and Windows (JVM desktop) |
| [shared](shared) | The domain layer in Kotlin Multiplatform: agronomic rules, economics, rotation, the copilot engine |
| [apps/api](apps/api) | Spring Boot API in Kotlin: JPA, Flyway, PostgreSQL, Redis and Socket.IO |
| [docs](docs) | Architecture, API, flows, plan and deployment |

<details>
<summary><b>Layers of the app</b></summary>

| Layer | Where | Contents |
|---|---|---|
| Domain | `shared/src/commonMain/kotlin/ro/fermapp/domain` | Pure Kotlin rules with no UI or platform code, tested in `shared/src/commonTest` |
| Data | `composeApp/.../app/data` | The REST client (Ktor), the query cache, offline storage and outbox, the session, live updates (Socket.IO) and the copilot's repository |
| Presentation | `composeApp/.../app/presentation` | Screens, components, theme, the loading screen, the copilot (MVVM, `StateFlow`) and the parcel action wheel |
| Navigation | `composeApp/.../app/navigation` | Type-safe routes, the tabs and the `Navigator` |
| Dependency injection | `composeApp/.../app/di` | `AppContainer` wires services and ViewModels by hand, the same way on Android and Windows |
| Platform | `composeApp/src/androidMain`, `desktopMain` | Maps (Google Maps on Android, Google or Esri satellite tiles on Windows), secure storage (Keystore, DPAPI), files, location |

</details>

## 🛠️ Development

### Quick start on Windows

To only use the app, install it from the [latest release](https://github.com/69robert69/FermApp/releases/latest). To run it from source:

1. Install Java 21 ([Adoptium](https://adoptium.net)).
2. Double-click `Start-FermApp-Desktop.bat` for the Windows app. It builds and starts the app from source and uses the online server.
3. Sign in with `demo@fermapp.local` and the password `FermApp-demo-2026`.

To work on the server itself, double-click `Start-FermApp.bat`: it starts a local PostgreSQL database and the API with the demo farm, and shows the address phones on your network use. Build the app with `-Pfermapp.apiUrl=http://<that address>` to use it.

<details>
<summary><b>📱 Mobile app</b></summary>

### 📱 Mobile app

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

**Local server for a phone on another network.** The online server already works on any network. To expose a server running on this computer instead, double-click `Start-FermApp-Online.bat`. It starts the server if it is not running, opens a temporary Cloudflare tunnel (`https://….trycloudflare.com`, cloudflared is downloaded into `build/tools` when missing) and builds the APK with that address. When a phone is connected over USB, it installs it too. The address changes at every start, so rebuild and reinstall the APK each time. Keep the window open while the app is used.

Keep keys in `~/.gradle/gradle.properties`, not in the project's `gradle.properties`, which is committed.

</details>

<details>
<summary><b>💻 Windows app</b></summary>

### 💻 Windows app

The same Compose UI and shared domain code run as a desktop app on Windows (it also runs on macOS and Linux, where the Gradle command works the same way). It needs only JDK 21; no Android SDK.

1. Double-click `Start-FermApp-Desktop.bat`, or run:

   ```bash
   ./gradlew :composeApp:run
   ```

2. Sign in with `demo@fermapp.local` and `FermApp-demo-2026`.

It uses the online server. To try it against another server, pass `-Pfermapp.apiUrl=https://…`, for example `http://localhost:4000` with `Start-FermApp.bat` running. The copilot uses Gemini when `GEMINI_API_KEY` is set in the environment; the key is never written into an installer.

**Windows installer**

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

</details>

<details>
<summary><b>🖥️ Server</b></summary>

### 🖥️ Server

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

**Keys for external services.** Open-Meteo, SoilGrids and NASA POWER work without a key. The server's keys are configured in `apps/api/.env`.

| Variable | Enables | Without a key |
|---|---|---|
| `OPENWEATHER_API_KEY` | OpenWeatherMap alerts | Alerts use Open-Meteo |
| `SENTINEL_CLIENT_ID`, `SENTINEL_CLIENT_SECRET` | NDVI, NDRE and Health Index | The Satellite screen explains the missing configuration |
| `ANTHROPIC_API_KEY` | The server's AI assistant | The assistant gives a summary calculated from the parcel data |

</details>

### ✅ Checks

```bash
./gradlew :shared:jvmTest :composeApp:assembleDebug   # domain tests and the Android build
cd apps/api && ./mvnw test                            # API unit and web-layer tests
cd apps/api && ./scripts/api-contract-check.sh        # API contract against the last commit
```

The OpenAPI document is served live at `/api/docs.json`.

## 📚 Documentation

1. [Architecture, structure and roles](docs/01-architecture.md)
2. [API endpoints](docs/02-api-endpoints.md)
3. [Flows and wireframes](docs/03-flows-wireframes.md)
4. [Implementation plan and estimates](docs/04-plan-estimates.md)
5. [Deployment and scaling for 1,000+ farms](docs/05-deployment-scaling.md)
6. [Permanent online server (Render and Neon)](docs/06-online-server.md)
7. [PostgreSQL schema](docs/schema.sql), [Flyway migrations](apps/api/src/main/resources/db/migration) and [JPA entities](apps/api/src/main/kotlin/com/fermapp/api/persistence/entity)

## 📄 License

FermApp is released under the [Apache License 2.0](LICENSE). The bundled fonts (Inter, Inter Tight, Lora, Nunito Sans) are under the SIL Open Font License; their licenses are in [composeApp/licenses](composeApp/licenses).
