# Kalyan Computers Portal

## Install once
- JDK 25
- Node.js 24 LTS
- MySQL Server 9.7 and MySQL Workbench
- Git
- IntelliJ IDEA

Maven is not needed: `backend/mvnw.cmd` downloads it.

## 1. Database
Open `database.sql` in Workbench, put your own password in it, run it, then close without saving.

To run the tests, also run this once as root:

    GRANT ALL PRIVILEGES ON kalyan_portal_test.* TO 'kc'@'localhost';

## 2. Backend
1. IntelliJ: File > Open > `backend/pom.xml` > Open as Project.
2. Set the project SDK to Java 25.
3. Provide `DB_PASSWORD` and `JWT_SECRET` (random text, at least 32 characters), either as environment
   variables or in `backend/application-local.yml`. Git ignores that file. Never share it.
4. Run `PortalApplication`.

Done when the log says `Started PortalApplication` and http://localhost:8080/api/auth/me answers with
`"code":"UNAUTHORIZED"`.

Log files are in `logs/`, in the folder the app was started from.

### Tests
In PowerShell, from `backend/`:

    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'
    .\mvnw.cmd test

They use only the database `kalyan_portal_test`, create it if missing, and delete its contents.

## 3. Frontend
    cd frontend
    npm install
    npm start

Done when http://localhost:4200 shows the Angular page. Calls to `/api` are forwarded to port 8080.
