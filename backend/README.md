# BizFlow Backend API

*[← Back to Project Root README](../README.md)*

Spring Boot 4 (Java 21) REST API backed by **MySQL 8 / MariaDB**. Database tables are created and seeded automatically by **Liquibase** when the app starts—migrations are written to support both **MySQL** and **MariaDB** (required for the school-provided MariaDB databases).

The endpoints are documented with OpenAPI: once the app is running, open **http://localhost:9090/swagger-ui.html**.

## Table of Contents

- [Running the application](#running-the-application)
- [Running tests](#running-tests)
- [Google sign-in](#google-sign-in)
- [Receiving emails locally with Mailpit](#receiving-emails-locally-with-mailpit)
- [Deploying with Docker Compose](#deploying-with-docker-compose)

---

## Running the application

### 1. Prerequisites & Installation

| Tool | Version | Install Command (macOS / Linux) | Install (Windows) | Verify Command |
| :--- | :--- | :--- | :--- | :--- |
| **JDK** | **21** *(required; Lombok is incompatible with JDK 27+)* | `brew install openjdk@21` (macOS) / `sudo apt install openjdk-21-jdk` (Ubuntu) | Download Temurin 21 from [Adoptium](https://adoptium.net/) | `java -version` |
| **MySQL / MariaDB** | **MySQL 8.x** or **MariaDB** on `localhost:3306` | `brew install mysql && brew services start mysql` (macOS) / `sudo apt install mysql-server` (Ubuntu) | [MySQL Installer](https://dev.mysql.com/downloads/installer/) or [MariaDB](https://mariadb.org/download/) | `mysql --version` |
| **Docker & Compose** | Latest *(for Mailpit & server deployment)* | `brew install --cask docker` (macOS) / [Docker Engine](https://docs.docker.com/engine/install/) | [Docker Desktop](https://www.docker.com/products/docker-desktop/) | `docker --version && docker compose version` |

Maven does not need to be installed separately: use the bundled wrapper (`./mvnw` on macOS/Linux, `.\mvnw.cmd` on Windows).

### 2. Configure the database

The connection settings are at the bottom of `src/main/resources/application.properties`:

```properties
database.url=localhost:3306
database.name=biz_flow
database.username=your_username
database.password=your_password
```

The `biz_flow` database is created automatically if it does not exist, and Liquibase migrations run automatically on startup against either MySQL 8 or MariaDB. If your database password is different, don't edit the file (it is shared through git). Override the setting with an environment variable instead:

```bash
# macOS / Linux
export DATABASE_USERNAME=root
export DATABASE_PASSWORD=your-mysql-password
```

```powershell
# Windows PowerShell
$env:DATABASE_USERNAME = "root"
$env:DATABASE_PASSWORD = "your-mysql-password"
```

Any property can be overridden the same way: upper-case it and replace `.` and `-` with `_` (e.g. `database.username` → `DATABASE_USERNAME`).

### 3. Start the app

From the `backend` folder (ensure `JAVA_HOME` points to JDK 21):

```bash
./mvnw spring-boot:run          # macOS / Linux
.\mvnw.cmd spring-boot:run      # Windows
```

The API runs on **http://localhost:9090**, and Swagger UI on **http://localhost:9090/swagger-ui.html**.

To build an executable JAR instead:
```bash
./mvnw clean package -DskipTests
java -jar target/bizflow-0.0.1-SNAPSHOT.jar
```

### Troubleshooting

| Error at startup | Fix |
| :--- | :--- |
| `Access denied for user 'root'@'localhost'` | Wrong database password; set `DATABASE_PASSWORD` (step 2) |
| `Communications link failure` | MySQL / MariaDB is not running or not on port 3306 |
| `Port 9090 was already in use` | Another instance is running; stop it, or start with `SERVER_PORT=9091` |
| `Validation Failed: ... changesets check sum changed` | A migration you already ran was edited. On a local dev database only, drop it (`DROP DATABASE biz_flow;`) and restart |
| `Fatal error compiling: ... EndPosTable` | Default `java` is JDK 27+; set `JAVA_HOME` to JDK 21 |

---

## Running tests

Ensure MySQL / MariaDB is running locally (integration tests run Liquibase against `biz_flow_test` by default) and `DATABASE_PASSWORD` matches your local root password:

```bash
DATABASE_PASSWORD=your-mysql-password ./mvnw clean verify
```

---

## Google sign-in

The mobile app signs the user in with Google on the device and sends the resulting **ID token** to the backend, which checks it and answers with the usual BizFlow tokens (same body as `/api/v1/auth/login`).

| Endpoint | Roles required | Body | Responses |
| :--- | :--- | :--- | :--- |
| `POST /api/v1/auth/google` | none (public, rate limited like the other `/api/v1/auth/` endpoints) | `{"idToken": "<Google ID token>"}` | 200 tokens, 400 blank token, 401 `Google sign-in failed`, 429 too many requests |

The token must be signed by Google, issued by `accounts.google.com`, not expired, have a verified email, and be issued for one of the configured client IDs. Then:

- if that Google account is already linked, the user is signed in;
- otherwise, if an account with the same email exists (any letter case), it is linked to the Google account and signed in, **but only if Google hosts that mailbox**: the email ends with `@gmail.com` (any letter case) or the token has an `hd` (Google Workspace hosted domain) claim. Google only vouches for `email_verified` on mailboxes it hosts, so for any other address (e.g. a personal domain added to a Google account) the sign-in is refused with the usual 401 and the existing account is left unchanged; that user keeps logging in with their password. Linking **removes the account's old password and signs out all existing sessions** (every access and refresh token issued before stops working), because whoever set that password may not own the email. To log in with a password again, set a new one through forgot password (`/api/v1/auth/password/forgot`, then `/reset`). Later Google sign-ins of an already linked account change nothing;
- otherwise a new account is created for any verified email (business, staff record from the Google name, `ROLE_BUSINESS_MANAGER`) **without a password**. Such a user can add one with the forgot/reset password flow; until then `/api/v1/auth/login` rejects them with the usual 401.

Disabled or locked accounts, unverified emails, accounts already linked to a different Google account and non-Gmail, non-Workspace emails matching an unlinked account get the same 401.

Configure the accepted OAuth client IDs (comma-separated) with `GOOGLE_CLIENT_IDS` (property `app.google.client-ids`):

```bash
export GOOGLE_CLIENT_IDS=123-web.apps.googleusercontent.com,123-android.apps.googleusercontent.com
```

It is empty by default: the app starts normally but every Google sign-in is rejected with 401. No client secret is needed. Google's signing keys are downloaded from `https://www.googleapis.com/oauth2/v3/certs` on the first sign-in, so the server needs outbound HTTPS access to Google. That download gives up after `app.google.jwks-connect-timeout-ms` (default 2000) to connect and `app.google.jwks-read-timeout-ms` (default 5000) to read; the sign-in then fails with 401.

---

## Receiving emails locally with Mailpit

The app sends real emails (for example, the password reset code). Locally, [Mailpit](https://mailpit.axllent.org) catches every email the app sends and shows it in your browser, so you don't need a real mail account and nothing is delivered to a real inbox.

### 1. Start Mailpit with Docker or Homebrew

```bash
docker run -d --name mailpit --restart unless-stopped -p 1025:1025 -p 8025:8025 axllent/mailpit
```
or (macOS):
```bash
brew install mailpit
brew services start mailpit
```

- Port **1025** is where the app sends emails (SMTP).
- Port **8025** is the inbox in your browser: open **http://localhost:8025**. It should be empty.

Useful Docker commands:
```bash
docker stop mailpit     # stop it
docker start mailpit    # start it again
docker rm -f mailpit    # remove it completely
```

### 2. Point the app at Mailpit

Start the app with these environment variables:

```bash
# macOS / Linux
SPRING_MAIL_HOST=localhost SPRING_MAIL_PORT=1025 ./mvnw spring-boot:run
```

```powershell
# Windows PowerShell
$env:SPRING_MAIL_HOST = "localhost"; $env:SPRING_MAIL_PORT = "1025"
.\mvnw.cmd spring-boot:run
```

Or, to make it permanent on your machine, add these lines to `application.properties` without committing them:

```properties
spring.mail.host=localhost
spring.mail.port=1025
```

Mailpit needs no username or password. Emails are sent from `no-reply@bizflow.com` unless `app.mail.from` is set. If `spring.mail.host` is not set, the app still works but logs `Mail is not configured (spring.mail.host); password reset email was not sent`.

### 3. Check it works

Trigger anything that sends an email, for example the forgotten-password request in Swagger UI, using the email of an account you signed up with. The email shows up at **http://localhost:8025** within a few seconds.

---

## Deploying with Docker Compose

On the Dalhousie VM (`~/bizflow`), create `.env.dev` and `.env.prod` from `.env.example` with the corresponding MariaDB/MySQL credentials, a Base64-encoded `JWT_SECRET`, and `GOOGLE_CLIENT_IDS` (see [Google sign-in](#google-sign-in)):

```bash
cp .env.example .env.dev
cp .env.example .env.prod
chmod 600 .env.dev .env.prod
```

From the **project root** on your machine (connected to the Dalhousie VPN), build the `.jar` and deploy to `dev` (`:9091`, default) or `prod` (`:9090`):

```bash
./deploy.sh        # deploys to dev (:9091) by default
./deploy.sh prod   # deploys to prod (:9090)
```

Check container status and logs on the VM:

```bash
docker compose ps
docker compose logs -f
```
