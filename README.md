# myhealth: backend

[![Tests](https://github.com/josefo225/myhealth-be/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/josefo225/myhealth-be/actions/workflows/tests.yml)

REST API of **myhealth**, a personal app that compares the calories eaten with the calories burned, to
see each week if a diet needs a change. Its web app is
[myhealth-ui](https://github.com/josefo225/myhealth-ui). Users and login live in
[gatekeeper](https://github.com/josefo225/gatekeeper), a separate identity service.

Java 25, Spring Boot 4, Gradle, PostgreSQL.

**Status:** only the project setup is done. There are no endpoints yet.

- [FEATURES.md](FEATURES.md): what is done and what comes next, by phase.
- [CLAUDE.md](CLAUDE.md): the project's decisions and working rules.

## Run locally

**Needs:** Java 25 and Docker.

**Working on myhealth** (the database in Docker, the app from Gradle):

```bash
docker compose up -d postgres   # PostgreSQL on 127.0.0.1:5434
./gradlew bootRun               # the API with the "local" profile
./gradlew test                  # unit tests (no database needed)
```

**Working on the frontend**, with only Docker (no JDK):

```bash
docker compose up -d --build    # PostgreSQL and myhealth (built from the Dockerfile)
docker compose logs -f myhealth # its logs
docker compose stop myhealth    # before ./gradlew bootRun: both use ports 8083 and 8093
```

Run the first command again after pulling changes: it rebuilds the image. The `Dockerfile` is for
local development only, not a production image.

| What | URL |
|---|---|
| API | http://localhost:8083 |
| Monitoring (actuator) | http://localhost:8093/actuator/health, `/info`, `/prometheus` |

The `local` profile (`application-local.properties`, set by `bootRun` and `compose.yaml`) points to the
Docker database, shows health details and logs SQL with its values. Never use it outside a developer's
machine.

## Deploy

Every step and setting a deployment needs. The server is not chosen yet. Each feature adds its part here.

### 1. Build and run

```bash
./gradlew bootJar                             # build/libs/myhealth-<version>.jar
java -jar build/libs/myhealth-<version>.jar   # Java 25
```

Never activate the `local` profile.

### 2. Settings

Environment variables. A missing required setting stops the application at startup.

| Setting | Environment variable | Required | Example |
|---|---|---|---|
| Database URL | `DB_URL` | yes | `jdbc:postgresql://db:5432/myhealth` |
| Database user | `DB_USERNAME` | yes | `myhealth` |
| Database password | `DB_PASSWORD` | yes | (secret) |
| JSON logs (ECS) | `LOGGING_STRUCTURED_FORMAT_CONSOLE` | recommended | `ecs` |

### 3. Network, monitoring and backups

- The API listens on `8083` (HTTP), behind a reverse proxy that terminates **HTTPS**.
- The **management port `8093` is never public**: only the monitoring system reaches it.
- The database is its own, never shared with another app, and reachable only from myhealth.
- Every response has an `X-Request-Id`, which finds the request in the logs.
- **Back up** the database: it holds private health data.
