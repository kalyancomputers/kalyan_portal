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

### First admin
In a PowerShell window (not Git Bash or IntelliJ), from `backend/`:

    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'
    .\mvnw.cmd package -DskipTests
    & "$env:JAVA_HOME\bin\java.exe" -jar target\portal-0.0.1-SNAPSHOT.jar --create-admin

It asks for your name and a password for the portal user `kc`. This is not the MySQL user `kc`: use a
different password. If you forget it, run the last line with `--reset-admin-password` instead.

### Tests
In PowerShell, from `backend/`:

    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'
    .\mvnw.cmd test

They use only the database `kalyan_portal_test`, create it if missing, and delete its contents.

## 3. Frontend
    cd frontend
    npm install
    npm start

Done when http://localhost:4200 shows the login page and you can log in as `kc`. The backend must be running: calls to
`/api` are forwarded to port 8080.

Tests: `npm test -- --watch=false`

## Going live
Hosting is not decided yet. It needs:
- a server where you can open a terminal (remote desktop or SSH), with Java 25 and MySQL. Basic shared
  hosting usually does not allow this.
- HTTPS. Without it, browsers do not keep the login active.

On the server, once:
1. Set new values for `DB_PASSWORD` and `JWT_SECRET`. Do not copy the ones from your computer, or
   `application-local.yml`.
2. Create the first admin before giving anyone the address. The `kc` from your computer does not exist there.
   In the portal's folder, run:

        java -jar portal-0.0.1-SNAPSHOT.jar --create-admin

3. Start the portal without `--create-admin` and log in as `kc`.

If the password is forgotten, run the command from step 2 with `--reset-admin-password` instead.
