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
- Project stages: date allotted, survey, soft copy submitted, hard copy submitted. A submitted step cannot be edited or reverted by the user.
- TS order can be uploaded by admin only after the hard copy is submitted.
- An officer always has at least one area (division, sub division or taluka), when added and when edited. An area covers everything under it. Step 8 must filter every officer request on the server by these areas (`PersonService.findAreas`).
- Engineers and officers get a temporary password made by the server. It is shown to the admin once, never logged, and must be changed at the first login. Setting someone inactive or resetting their password ends their logins.
- Someone who has ever tried to sign in cannot be deleted, only set inactive.
- Audit log for important operations. Validate all input. Use DTOs, not entities, in the API.
- `AdminAccountService` (first admin, password reset) is for the command line only. Never make it reachable through the API.
- BOQ screen is admin only. Project data entry is done separately.
- Files go to the agency's Google Drive through the backend and stay Restricted. Temporary links only for PDFs uploaded through the portal; store only the SHA-256 hash of the token.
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
- Tests use only the local MySQL database `kalyan_portal_test`, never `kalyan_portal`. No H2. Keep `TestDatabaseGuard`.
- Run from `backend/`: `.\mvnw.cmd test` (JDK 25, `JAVA_HOME` set).

## Layout
- Backend package `com.kalyancomputers.portal`: `common/{config,security,exception,audit,logging,storage}`, `auth`, `user`, `location`, `project`, `document`, `sharing`, `boq`, `dashboard`
- Places: division > sub division > taluka; each taluka belongs to one sub division. An entry in use cannot be deleted.
- Frontend `src/app`: `core`, `layout`, `shared`, `features`
- Screens are in English only, navy and orange theme (`src/styles.scss`). The owner's PDF design decides the look, the rules in this file decide what each role can do. New screens are children of `MainLayout` in `app.routes.ts`.
- Error messages name the actual fault (`errorMessage` in `core/errors/api-error.ts`), except that a refused login never says whether the username or the password was wrong.
- Login is by username only.
- The access token stays in memory (`AuthService`), never in browser storage. Only one tab may refresh at a time (`navigator.locks`): using a refresh token twice ends the login.
- DB user is `kc`, database `kalyan_portal`.

## Plan and status
Done: project setup; step 1 (Flyway V1 `users`, `refresh_tokens`); step 2 (backend login, V2 `audit_log`, V3 login expiry, logging); step 3 (`--create-admin` and `--reset-admin-password` commands, run by the owner); step 4 (login screen, change password, home placeholder, browser error reports); step 5 (navy look, side menu, Divisions & Talukas, V4 locations); step 6 (Engineers & Staff, Government Officers with areas, temporary passwords, V5).
Next (each needs the owner's approval): 7 Projects, progress, stage timelines; 8 Documents in Google Drive, TS order, officers' page; 9 Temporary links; 10 BOQ; 11 Dashboard and calendar. Before 7, ask about the stages "sent by courier" and "received", which are only in the design.

Work in small steps and show the plan before large changes.
