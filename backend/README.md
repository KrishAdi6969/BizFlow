# BizFlow Backend API

*[← Back to Project Root README](../README.md)*

Spring Boot 4 (Java 21) REST API backed by **MySQL 8 / MariaDB**. Database tables are created and seeded automatically by **Liquibase** when the app starts—migrations are written to support both **MySQL** and **MariaDB** (required for the school-provided MariaDB databases).

The endpoints are documented with OpenAPI: once the app is running, open **http://localhost:9090/swagger-ui.html**.

## Table of Contents

- [Running the application](#running-the-application)
- [Build an executable JAR](#build-an-executable-jar)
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
| **Docker & Compose** | Compose v2 *(for containerized Mailpit and VM deployment)* | `brew install --cask docker` (macOS) / [Docker Engine](https://docs.docker.com/engine/install/) | [Docker Desktop](https://www.docker.com/products/docker-desktop/) | `docker --version && docker compose version` |

Use the bundled Maven wrapper. It downloads the pinned Maven distribution and project dependencies on the first build. Set `JAVA_HOME` to the JDK 21 directory and verify the Java version with `./mvnw -v` on macOS/Linux or `.\mvnw.cmd -v` in PowerShell. Docker Desktop includes Compose. On a Linux VM with Docker Engine, install the Compose plugin and verify both with `docker version` and `docker compose version`. [Docker Compose installation](https://docs.docker.com/compose/install/)

### 2. Configure the database and JWT signing

Start MySQL or MariaDB. For a local install, copy the repository-root environment template from the repository root.

```bash
cp .env.example .env
```

```powershell
Copy-Item .env.example .env
```

In the root `.env`, set `DATABASE_URL` to `host:port` (local default `localhost:3306`), `DATABASE_NAME` to the schema name (local default `biz_flow`), and `DATABASE_USERNAME` and `DATABASE_PASSWORD` to your database credentials. The database user needs permission to apply Liquibase migrations in that schema. If the schema is provisioned by your school, use the assigned schema and credentials. On a fresh local installation, the JDBC connection can create the schema if the account has permission.

Set `JWT_SECRET` to a Base64-encoded random key. Generate one with either command and paste the result into `.env`.

```bash
openssl rand 64 | openssl base64 -A
```

```powershell
$key = New-Object byte[] 64
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($key)
$rng.Dispose()
[Convert]::ToBase64String($key)
```

Spring Boot loads `.env` from the working directory or its parent. Environment variables can also supply these settings. Keep environment files with credentials out of Git.

### 3. Start the app

Run from `backend/`.

```bash
./mvnw spring-boot:run
```

```powershell
.\mvnw.cmd spring-boot:run
```

Once startup and Liquibase migrations finish, open Swagger UI at **http://localhost:9090/swagger-ui.html** or request the OpenAPI document.

```bash
curl --fail http://localhost:9090/v3/api-docs
```

### Build an executable JAR

Run from `backend/` to package the app. Configure the database and JWT signing before starting the JAR. Use the [test commands](#running-tests) to validate the build against a dedicated test database. The package command creates `target/bizflow-0.0.1-SNAPSHOT.jar`.

```bash
./mvnw clean package -DskipTests
java -jar target/bizflow-0.0.1-SNAPSHOT.jar
```

```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target/bizflow-0.0.1-SNAPSHOT.jar
```

### Troubleshooting

| Error at startup | Fix |
| :--- | :--- |
| `Access denied for user 'root'@'localhost'` | Wrong database password; set `DATABASE_PASSWORD` (step 2) |
| `Communications link failure` | MySQL / MariaDB is not running or not on port 3306 |
| Missing `JWT_SECRET` or an invalid signing key | Set a valid Base64 key in the root `.env` or the launch environment |
| `Port 9090 was already in use` | Another instance is running; stop it, or start with `SERVER_PORT=9091` |
| `Validation Failed: ... changesets check sum changed` | Confirm you are using the expected branch and schema. For disposable local data, point `DATABASE_NAME` at a fresh development schema and restart |
| `Fatal error compiling: ... EndPosTable` | Default `java` is JDK 27+; set `JAVA_HOME` to JDK 21 |

---

## Running tests

Run from `backend/` with MySQL or MariaDB running. Use a dedicated test schema and give the test account permission to apply Liquibase migrations. The test configuration uses environment variables, so export the database credentials and a Base64 test signing key before running Maven. The examples use a local database server.

```bash
export DATABASE_NAME=biz_flow_test
export DATABASE_USERNAME=your_test_user
export DATABASE_PASSWORD=your_test_password
export JWT_SECRET="$(openssl rand 64 | openssl base64 -A)"
./mvnw clean verify
```

```powershell
$env:DATABASE_NAME = "biz_flow_test"
$env:DATABASE_USERNAME = "your_test_user"
$env:DATABASE_PASSWORD = "your_test_password"
# Set JWT_SECRET to a test key generated in the database and JWT setup step.
$env:JWT_SECRET = "your_base64_test_signing_key"
.\mvnw.cmd clean verify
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

Mailpit needs no username or password. Set `APP_MAIL_FROM` if you need to override the sender configured by the application. The local configuration points SMTP at Mailpit on port 1025.

### 3. Check it works

Trigger anything that sends an email, for example the forgotten-password request in Swagger UI, using the email of an account you signed up with. The email shows up at **http://localhost:8025** within a few seconds.

---

## Deploying with Docker Compose

The deployment script builds the backend JAR, copies it and the Docker build files to the Dalhousie VM, and starts only the selected Compose service. Use a Bash environment with JDK 21 and OpenSSH `ssh` and `scp`. Connect to the Dalhousie VPN and confirm that your VM account can run Docker and reach the database. Docker Engine and Compose run on the VM.

### 1. Prepare the VM environment

From the project root on your workstation, substitute your assigned SSH username and transfer the template. The script defaults to `csci5308-vm5.research.cs.dal.ca` and the `bizflow` directory under the SSH user's home directory.

```bash
export VM_USER=your-vm-username
export VM_HOST=csci5308-vm5.research.cs.dal.ca
ssh "$VM_USER@$VM_HOST" 'mkdir -p ~/bizflow'
scp .env.example "$VM_USER@$VM_HOST:bizflow/.env.example"
ssh "$VM_USER@$VM_HOST"
```

On the VM, create only the files that are missing for the environments you use.

```bash
cd ~/bizflow
umask 077
test -f .env.dev || cp .env.example .env.dev
test -f .env.prod || cp .env.example .env.prod
chmod 600 .env.dev .env.prod
```

Edit each environment file with its database host, schema and credentials, and generate a separate `JWT_SECRET` for each environment. Use distinct schemas for dev and prod. Set `GOOGLE_CLIENT_IDS` for Google sign-in and configure `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, and the appropriate SMTP credentials and TLS settings if password reset emails should be delivered. The containers use the VM's network, so `localhost` in database and SMTP settings refers to the VM.

### 2. Build and deploy

Exit the VM shell. From the workstation's project root, deploy the desired environment.

```bash
./deploy.sh dev    # port 9091
# ./deploy.sh prod # port 9090
```

The script uses your SSH identity when available and otherwise allows interactive authentication. It packages with tests skipped during deployment. Use the [backend test instructions](#running-tests) to verify the build before deploying.

### 3. Verify the deployment

On the VM, check the matching service and request its OpenAPI document. These commands verify dev. For prod, use `bizflow-prod` and port `9090`.

```bash
cd ~/bizflow
docker compose ps bizflow-dev
docker compose logs --tail=100 bizflow-dev
curl --fail http://localhost:9091/v3/api-docs
```

Set the mobile client's `BIZ_URL` to the deployed API address and port that the test device can reach. [Frontend environment configuration](../frontend/README.md#2-environment-configuration)
