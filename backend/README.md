# BizFlow Backend API

Spring Boot 4 (Java 21) REST API backed by MySQL. Database tables are created and seeded automatically
by Liquibase when the app starts.

The endpoints are documented with OpenAPI: once the app is running, open
**http://localhost:9090/swagger-ui.html**.

- [Running the application](#running-the-application)
- [Receiving emails locally with Mailpit](#receiving-emails-locally-with-mailpit)
- [Deploying with Docker Compose](#deploying-with-docker-compose)

## Running the application

### 1. Prerequisites

| Tool | Version | Check with |
|------|---------|------------|
| JDK | 21 | `java -version` |
| MySQL | 8.x, running on `localhost:3306` | `mysql --version` |
| Docker (for Mailpit) | any | `docker --version` |

Maven does not need to be installed: use the bundled wrapper (`./mvnw` on macOS/Linux, `.\mvnw.cmd` on Windows).

### 2. Configure the database

The connection settings are at the bottom of `src/main/resources/application.properties`:

```properties
database.url=localhost:3306
database.name=biz_flow
database.username=your_username
database.password=your_password
```

The `biz_flow` database is created automatically if it does not exist. If your MySQL password is
different, don't edit the file (it is shared through git). Override the setting with an environment variable instead:

```bash
# macOS / Linux
export DATABASE_PASSWORD=your-mysql-password
```

```powershell
# Windows PowerShell
$env:DATABASE_PASSWORD = "your-mysql-password"
```

Any property can be overridden the same way: upper-case it and replace `.` and `-` with `_`
(e.g. `database.username` → `DATABASE_USERNAME`).

### 3. Start the app

From the `backend` folder:

```bash
./mvnw spring-boot:run          # macOS / Linux
.\mvnw.cmd spring-boot:run      # Windows
```

The API runs on **http://localhost:9090**, and Swagger UI on **http://localhost:9090/swagger-ui.html**.

To build a jar instead: `./mvnw clean package -DskipTests`, then `java -jar target/bizflow-0.0.1-SNAPSHOT.jar`.

### Troubleshooting

| Error at startup | Fix |
|------------------|-----|
| `Access denied for user 'root'@'localhost'` | Wrong MySQL password; set `DATABASE_PASSWORD` (step 2) |
| `Communications link failure` | MySQL is not running or not on port 3306 |
| `Port 9090 was already in use` | Another instance is running; stop it, or start with `SERVER_PORT=9091` |
| `Validation Failed: ... changesets check sum changed` | A migration you already ran was edited. On a local dev database only, drop it (`DROP DATABASE biz_flow;`) and restart |

## Receiving emails locally with Mailpit

The app sends real emails (for example, the password reset code). Locally,
[Mailpit](https://mailpit.axllent.org) catches every email the app sends and shows it in your browser,
so you don't need a real mail account and nothing is delivered to a real inbox.

### 1. Start Mailpit with Docker

```bash
docker run -d --name mailpit --restart unless-stopped -p 1025:1025 -p 8025:8025 axllent/mailpit
```
or
```bash
brew install mailpit
```

- Port **1025** is where the app sends emails (SMTP).
- Port **8025** is the inbox in your browser: open **http://localhost:8025**. It should be empty.
- `--restart unless-stopped` starts Mailpit again automatically when Docker starts, so you only run this once.

Useful commands:

```bash
docker stop mailpit     # stop it
docker start mailpit    # start it again
docker rm -f mailpit    # remove it completely
```
or
```bash
brew services start mailpit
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

Mailpit needs no username or password. Emails are sent from `no-reply@bizflow.com` unless `app.mail.from` is set.

If `spring.mail.host` is not set, the app still works but sends no email. It logs
`Mail is not configured (spring.mail.host); password reset email was not sent` instead.

### 3. Check it works

Trigger anything that sends an email, for example the forgotten-password request in Swagger UI, using the email
of an account you signed up with. The email shows up at **http://localhost:8025** within a few seconds.

## Deploying with Docker Compose

On the server (`~/bizflow`), create `.env.dev` and `.env.prod` from `.env.example` with the corresponding database credentials and a Base64-encoded `JWT_SECRET`:

```bash
cp .env.example .env.dev
cp .env.example .env.prod
chmod 600 .env.dev .env.prod
```

From your machine (connected to the Dalhousie VPN), build the `.jar` and deploy to `dev` (`:9091`, default) or `prod` (`:9090`):

```bash
./deploy.sh        # deploys to dev (:9091) by default
./deploy.sh prod   # deploys to prod (:9090)
```

Check container status and logs on the VM:

```bash
docker compose ps
docker compose logs -f
```
