# Work Reports: backend (Java 21, Spring Boot 3.3, PostgreSQL)

The server. It stores employees and reports, enforces the report deadlines, creates "missed" reports, serves the live tracking data,
and sends the consolidated WhatsApp message automatically at each lock time. The website is the separate `work-report-frontend` project.

**Honest status:** this backend has been written and reviewed but has **not been compiled or run** by its author (no Maven access in the build
environment). Run `mvn verify` first; expect to fix a few small errors, and send them to me if you want help.

## Run in IntelliJ (Java 21)

1. Install **JDK 21** (IntelliJ: File, Project Structure, SDK, Add SDK, Download JDK, version 21) and Docker Desktop.
2. File, Open, choose this folder (the one with `pom.xml`). Let IntelliJ import it as a Maven project.
3. Start the database. In IntelliJ's Terminal: `docker compose up -d db`
4. Create a Run Configuration: Run, Edit Configurations, +, Spring Boot (or Application).
   - Main class: `com.acme.workreport.WorkReportApplication`
   - Active profiles / VM options: `-Dspring.profiles.active=local`
   - Environment variables: `ADMIN_PASSWORD=your-admin-password` (10+ characters, letter and number)
   - Optional: `ADMIN_EMAIL=hourlybackend1147@gmail.com`, `JWT_SECRET=<48 random characters>`
5. Run it. Check http://localhost:8080/actuator/health shows `UP`. API docs: http://localhost:8080/swagger-ui/index.html
6. Run the website (`work-report-frontend`) with `npm run dev`; it forwards `/api` to this server.

The first admin is created automatically on the first start (only if no admin exists yet).

### Tests
`mvn verify` (Docker must be running; tests start their own PostgreSQL). In IntelliJ: right-click `src/test`, Run All Tests.

## Run everything with Docker instead
`.env` is pre-filled. Then:
```
docker compose up --build
```
Backend at http://localhost:8080.

## Upload to GitHub
IntelliJ: VCS, Create Git Repository, commit (Ctrl+K), Git, GitHub, Share Project on GitHub. `.env` is git-ignored: your passwords are not uploaded.

## Deploy the backend (an always-on host; Vercel cannot run this)
Render, Railway, Fly.io or a VPS all work. Example on Render:
1. Create a PostgreSQL database (Render, Neon or Supabase). JDBC URL looks like `jdbc:postgresql://HOST:5432/DBNAME?sslmode=require`.
2. New, Web Service, connect the GitHub repository, Runtime **Docker** (it uses the `Dockerfile`), an **always-on** instance type.
   A sleeping free instance cannot lock reports or send WhatsApp messages on time.
3. Environment variables:

| Name | Value |
|---|---|
| DB_URL (or DB_HOST, DB_PORT, DB_NAME), DB_USERNAME, DB_PASSWORD | your database. `DB_URL` is the full link `jdbc:postgresql://HOST:5432/NAME`; alternatively give the host, port and name separately and skip `DB_URL` |
| JWT_SECRET | 48+ random characters |
| ADMIN_EMAIL, ADMIN_PASSWORD | first admin |
| CORS_ALLOWED_ORIGINS | your Vercel address (not needed when the frontend uses the vercel.json rewrite) |
| SWAGGER_ENABLED | false |
| TZ | Asia/Kolkata |
| DEFAULT_EMPLOYEE_PASSWORD, FORCE_PASSWORD_CHANGE | `12345678`, `true` |
| WHATSAPP_PROVIDER, WHATSAPP_PHONE_NUMBER_ID, WHATSAPP_ACCESS_TOKEN | when going live (below) |
| APP_SCHEDULE_HOLIDAYS | e.g. `2026-12-25,2027-01-26` |

4. Set the health check path to `/actuator/health`. The app listens on the `PORT` the host provides (default 8080).
5. Deploy and open `https://YOUR-BACKEND-URL/actuator/health` (should say UP). Put that address into the frontend's `vercel.json`.

## What it does
- Four reports a day (default 9:30 to 11:30 locks 11:45, 11:30 to 1:00 locks 1:30, 2:00 to 4:00 locks 4:15, 4:00 to 6:00 locks 6:10), India time, Monday to Friday. Admin can edit all timings.
- A report can be submitted and edited only until its lock time, then it is locked for good. Employees who did not submit are recorded as MISSED.
  Database triggers also stop missed reports being changed and any report being deleted.
- Each report locks and is sent automatically (a scheduler checks every 15 seconds and catches up after any downtime). Retries with backoff, delivery log, never marks "sent" without WhatsApp confirming, never sends twice.
- Message format: `Hi good morning ma'am / @Anagha Ma'am Ma'am / Java back-End Team Report | Thursday | 3/09/2026 | / Report Time: 9:30 to 11:30`, then each employee's work and who did not submit.
- Employees see only their own reports; admin sees all. History shows the **last 7 days** (older rows stay in the database but are not shown).
- Admin adds employees (name and email). New employees get password `12345678` and must choose their own at first sign-in. Separate admin and employee sign-in doors.
- Live tracking board, live server clock (`GET /api/time`), timings table with countdowns, copy of the exact message.

## WhatsApp (read this before going live)
Default is `WHATSAPP_PROVIDER=DRY_RUN`: messages are built and logged, nothing is sent, and they are never recorded as sent.
For real sending set `WHATSAPP_PROVIDER=CLOUD_API` with the phone number id and access token of a WhatsApp Business Platform (Cloud API) number.
The destination (default 7411379828) is edited in the admin Settings page.
- To a **phone number**, WhatsApp only accepts normal messages if that person messaged your business number in the last 24 hours; otherwise the send fails (it is retried and shown in WhatsApp deliveries). The sturdier fix is an approved message template.
- To a **group**, the Cloud API only supports groups your business number created through the Groups API (up to 8 participants).
- Unofficial WhatsApp Web automation is deliberately not used because it can get the number banned.

## Main endpoints
`POST /api/auth/login` (with `role`: ADMIN or EMPLOYEE), `GET /api/time`, `GET /api/reports/workspace`, `POST /api/reports`, `GET /api/reports/history`,
`GET /api/admin/dashboard`, `GET /api/admin/live`, `GET /api/admin/reports`, `/api/admin/employees`, `PUT /api/admin/periods`,
`/api/admin/settings/whatsapp`, `/api/admin/whatsapp/submissions` (list, attempts, message, retry). Full list in Swagger and `docs/work-report-system.postman_collection.json`.

## Layout
`src/main/java/com/acme/workreport`: config, domain, repository, dto, mapper, service (+ impl), web, scheduler, whatsapp, security, exception.
Database migrations: `src/main/resources/db/migration` (Flyway).
