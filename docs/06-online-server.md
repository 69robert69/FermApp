# Permanent online server

The server runs on Render's free plan and keeps its data in a free Neon PostgreSQL database. The
address does not change, so the APK is built once and works on any phone, on any network.

| Part | Where | Notes |
|---|---|---|
| API | Render, free web service, Frankfurt | Built from `apps/api/Dockerfile` as described in [render.yaml](../render.yaml). Sleeps after 15 idle minutes; the next request wakes it in about a minute |
| Database | Neon, free plan, AWS Frankfurt | 0.5 GB, permanent. The migrations (Flyway) run when the API starts |
| Demo farm | Loaded on the first start | `NODE_ENV=demo` with `SEED_DEMO_DATA=true`. A server with `NODE_ENV=production` never loads it |

## Setting it up once

1. **Neon**: sign in at [neon.tech](https://neon.tech) with GitHub and create a project in the
   *AWS Europe Central 1 (Frankfurt)* region. On the dashboard, choose **Connect**, turn
   **Connection pooling** off and copy the connection string
   (`postgresql://…@ep-….eu-central-1.aws.neon.tech/neondb?sslmode=require…`). The pooled one
   (with `-pooler` in the host) does not suit Flyway.
2. **Render**: sign in at [render.com](https://render.com) with GitHub, then
   **New > Blueprint** and pick this repository (its default branch is used). Render reads
   `render.yaml` and asks for `DATABASE_URL`: paste the Neon string. Leave the optional keys empty
   or fill them in.
3. Wait for the first deploy (about 5 minutes) and open `https://<service>.onrender.com/health`.
   It answers `{"status":"ok"}`.
4. Put the address in the project's `gradle.properties`:
   `fermapp.apiUrl=https://<service>.onrender.com`, then build:
   `./gradlew :composeApp:assembleDebug` (the APK lands in `Aplicatie/FermApp.apk`) and, for
   Windows, `./gradlew :composeApp:packageMsi`.

Each push to the default branch deploys the server again.

## Keeping it awake

On the free plan, the first request after 15 idle minutes waits about a minute. Before a
presentation, open `/health` in a browser a minute ahead. To keep it awake all the time, a free
monitor such as [UptimeRobot](https://uptimerobot.com) can call `/health` every 10 minutes; the
750 free hours a month cover one service running all month.

## Memory

The free plan has 512 MB. `JAVA_TOOL_OPTIONS` in the Dockerfile limits the heap to 200 MB; under
load the whole process stays around 415 MB. When features add a lot of classes or data, watch
the **Metrics** tab on Render: an instance stopped for memory shows there.
