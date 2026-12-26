# Kalyan Computers R&B Project Management Portal

Private internal app for an agency handling Roads & Buildings work. Not an official government portal.

## Stack (finalised, do not change)
- Frontend: Angular 22, TypeScript, Angular Material, SCSS, Reactive Forms (`frontend/`)
- Backend: Java 25, Spring Boot 4.2, Spring Security, JWT, Spring Data JPA, Bean Validation, Maven (`backend/`)
- Database: MySQL 8.4 LTS, schema changes only through Flyway
- Modular monolith. No Docker, microservices, Redis, Kafka, PostgreSQL, Supabase or Firebase.
- If there is a real technical problem with the stack, explain it before proposing a change.

## Roles
1. Admin / Agency (root admin): full control, manages users, locations, projects, documents, BOQ.
2. Government Officer: view only, limited to documents of assigned division / sub-division / taluka.
3. Engineer / Staff: sees assigned projects and updates their progress.

## Rules
- All permissions are enforced by the backend. Angular route guards are not security.
- JWT access token (15 min, kept in memory) plus rotating HttpOnly refresh cookie. Passwords hashed with BCrypt. A login ends after 1 day without use and after 7 days at most. Passwords have at least 10 characters.
- Seven project stages, strictly in this order: date allotted, survey, soft copy submitted, hard copy submitted, TS order uploaded, DTP submitted, DTP order. Engineers submit survey, soft copy and hard copy of their own projects; the admin can submit all stages. A submitted stage cannot be edited or reverted by the engineer. The admin can correct a date or move the project back to any submitted stage, always with a reason that goes to the audit log. The chosen stage stays submitted and all stages after it are removed. Moving back to pending also removes the engineer.
- Stage dates are never in the future (Indian time) or before the stage before. The allotment date and the engineer are given together; without them a project is pending.
- Only pending projects without documents can be deleted. Others are archived: read-only, and visible only to the admin.
- The TS order (after the hard copy) and the DTP order (after "DTP submitted") are uploaded by the admin only. Number, date, document name and PDF are all required; the date is the stage date. Projects that were "Received" before V10 have a DTP order without a PDF.
- The name box of a document is filled in and can be edited (`shared/document-name.ts`): `TS_` or `DTP_` and the project name for the two orders, the name of the chosen file for all other uploads. The PDF gets this name in Google Drive.
- The allotment PDF is optional and can be exchanged. It needs an allotted project.
- PDFs are never deleted. An exchanged PDF, or one whose stage is removed by moving back, is marked as replaced and visible to the admin only. A project with documents cannot be deleted, only archived.
- Uploads: at most 25 MB, and the content must be a PDF (`PdfCheck`). Only the admin uploads.
- PDFs are shown inside the portal, in the same tab, with `<app-pdf-viewer>` (`shared/pdf-viewer.ts`, PDF.js), without print or right click. The document page has a Download button for every role; the page of a temporary link has one only when the admin allowed it; nowhere else. Who may see a document may download it; access is checked by the server.
- The category decides who sees a document (`DocumentKind`), there is no other setting. Allotment, TS and DTP orders: the admin, the project's engineer and the officers of its area. Bills, Drawings, Reports and Other, added on the Documents screen: the admin only. Replaced, deleted and archived ones: the admin only.
- `DocumentService` decides every access to a document, for lists, details and PDFs alike. What someone may not see answers "not found".
- Delete is only for documents added on the Documents screen. It hides them; the PDF stays in Google Drive. Only PDF uploads, no Drive links as documents.
- An officer always has at least one area (division, sub division or taluka), when added and when edited. An area covers everything under it. Every officer request is filtered on the server by the areas as they are now (`PersonService.findAreas`). Officers never see engineer names, dates or delays.
- Engineers and officers get a temporary password made by the server. It is shown to the admin once, never logged, and must be changed at the first login. Setting someone inactive or resetting their password ends their logins.
- Someone who has ever tried to sign in cannot be deleted, only set inactive.
- Audit log for important operations. Validate all input. Use DTOs, not entities, in the API.
- `AdminAccountService` (first admin, password reset) is for the command line only. Never make it reachable through the API.
- BOQ screen is admin only. Project data entry is done separately.
- Files go to the agency's Google Drive through the backend (`FileStorage`) and stay Restricted. The portal never gives out Drive links. The login comes from `--connect-google-drive`, command line only.
- Temporary links (`sharing`): only the admin creates, lists and revokes them, for any current document of a project that is not archived, never for replaced or deleted ones. Each has a note (who it is for), an end at most 7 days away (Indian time) and "View only" or "View and download". It cannot be extended.
- `LinkService` checks at every opening that the link is not expired or revoked and that its document can still be shared. Restoring an archived project makes its valid links work again. One link opens at most 20 times a minute.
- The link is `/shared#<token>`: the token stays out of request logs because browsers do not send the part after `#`, and the page sends it in the request body. Never put it in a path or query. Only its SHA-256 hash is stored, so the link is shown once. The shared page shows nothing about the project.
- Only `/api/shared-document` and `/api/shared-document/pdf` (POST) work with a link instead of a login.
- Never write passwords, keys or tokens into files. Use environment variables (`DB_PASSWORD`, `JWT_SECRET`, ...).
- `backend/application-local.yml` holds the owner's local secrets and is ignored by Git. Never open, print, copy or commit it.

## Logging (required in every step)
- SLF4J with Spring Boot's Logback, configured in `backend/src/main/resources/logback-spring.xml`.
- Separate files under `logs/`: application, error, security (login, logout, failures, access denied), audit, request (method, path, status, time taken, user), database, and one each for user, location, project, document, sharing, boq and dashboard. Create each module's file when that module is built.
- Every request gets an ID, included in every log line and in error responses.
- Rotate daily and by size, compress old files, keep 90 days (audit and security 1 year), with a total size limit.
- Never log passwords, JWTs, refresh tokens, share-link tokens (also when they are part of a URL path), cookies, Authorization headers, secrets, or request bodies of login and password endpoints. Remove line breaks from user input before logging it (`LogText.clean`).
- Keep the `audit_log` table as well; log files do not replace it.
- When the frontend is built, send its errors to the backend log, with a size and rate limit.
- `logs/` stays in `.gitignore`. Keep a test showing that passwords and tokens never appear in the logs.

## Testing
- This is a small application: test only major and security-related behaviour.
- Tests never reach the real Google Drive: `FakeGoogleDrive` stands in for it.
- Tests use only the local MySQL database `kalyan_portal_test`, never `kalyan_portal`. No H2. Keep `TestDatabaseGuard`.
- Run from `backend/`: `.\mvnw.cmd test` (JDK 25, `JAVA_HOME` set).

## Layout
- Backend package `com.kalyancomputers.portal`: `common/{config,security,exception,audit,logging,storage}`, `auth`, `user`, `location`, `project`, `document`, `sharing`, `boq`, `dashboard`
- Places: division > sub division > taluka; each taluka belongs to one sub division. An entry in use cannot be deleted.
- Frontend `src/app`: `core`, `layout`, `shared`, `features`
- Screens are in English only, navy and orange theme (`src/styles.scss`). The owner's PDF design decides the look, the rules in this file decide what each role can do. New screens are children of `MainLayout` in `app.routes.ts`.
- Error messages name the actual fault (`errorMessage` in `core/errors/api-error.ts`), except that a refused login never says whether the username or the password was wrong.
- Dates use `<app-date-field>` (`shared/date-field.ts`), never `type="date"`; dropdowns use `mat-select`, never a plain `<select>`. The result of an action is shown with `Toast` (`shared/toast.ts`). A problem with one field stays next to the field, and a page that cannot load says so in the page.
- Login is by username only.
- The access token stays in memory (`AuthService`), never in browser storage. Only one tab may refresh at a time (`navigator.locks`): using a refresh token twice ends the login.
- DB user is `kc`, database `kalyan_portal`.

## Plan and status
Done: project setup; step 1 (Flyway V1 `users`, `refresh_tokens`); step 2 (backend login, V2 `audit_log`, V3 login expiry, logging); step 3 (`--create-admin` and `--reset-admin-password` commands, run by the owner); step 4 (login screen, change password, home placeholder, browser error reports); step 5 (navy look, side menu, Divisions & Talukas, V4 locations); step 6 (Engineers & Staff, Government Officers with areas, temporary passwords, V5); step 7 (projects, progress, stage timelines, V6); step 8a (Google Drive, allotment order and TS order PDFs, V7); step 8b (Documents screen, other documents, officers' page, V8); step 9 (temporary links, V9); DTP stages, DTP order PDF and document names (V10).
Next (each needs the owner's approval): 10 BOQ; 11 Dashboard and calendar.

Before real use: buy the domain, publish the Google app and connect again, because a login made in "Testing" ends after 7 days.

Work in small steps and show the plan before large changes.
