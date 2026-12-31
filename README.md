# myhealth: backend

[![Tests](https://github.com/josefo225/myhealth-be/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/josefo225/myhealth-be/actions/workflows/tests.yml)

REST API of **myhealth**, a personal app that compares the calories eaten with the calories burned, to
see each week if a diet needs a change. Its web app is
[myhealth-ui](https://github.com/josefo225/myhealth-ui). Users and login live in
[gatekeeper](https://github.com/josefo225/gatekeeper), a separate identity service.

Java 25, Spring Boot 4, Gradle, PostgreSQL.

**Status:** in development.

- [FEATURES.md](FEATURES.md): what is done and what comes next, by phase.
- [FRONTEND.md](FRONTEND.md): the API's contract, for the web app.
- [CLAUDE.md](CLAUDE.md): the project's decisions and working rules.

## Run locally

**Needs:** Java 25 and Docker.

**Working on myhealth** (the database in Docker, the app from Gradle):

```bash
docker compose up -d postgres   # PostgreSQL on 127.0.0.1:5434, created from sql/script.sql
./gradlew bootRun               # the API with the "local" profile
./gradlew test                  # unit tests (no database needed)
```

**The USDA key** (the search of foods): get a free one at https://fdc.nal.usda.gov/api-key-signup and write it in
a file `.env` in this folder, which git ignores: `USDA_API_KEY=...`. Without it, the app uses the USDA's public
test key, with only a few searches per hour.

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
| API | http://localhost:8083/api/v1 |
| Swagger UI (local only) | http://localhost:8083/swagger-ui.html |
| Monitoring (actuator) | http://localhost:8093/actuator/health, `/info`, `/prometheus` |

The `local` profile (`application-local.properties`, set by `bootRun` and `compose.yaml`) points to the
Docker database, shows health details and logs SQL with its values. Never use it outside a developer's
machine.

### Login (gatekeeper)

Every API call needs an access token from gatekeeper, so run it too (`docker compose up -d` in its
project). Register myhealth there **once**, as its admin (in its admin UI):

1. Create the application: code `myhealth`, name `My Health`.
2. Register its clients, with scopes `openid`, `profile` and `email`:

   | Client id | For | Redirect URI | Post-logout redirect URI |
   |---|---|---|---|
   | `myhealth-web` | the frontend | `http://localhost:5175/callback` | `http://localhost:5175/` |
   | `myhealth-postman` | Postman | `https://oauth.pstmn.io/v1/callback` | — |

3. Grant each user access to `myhealth` with the role `USER`.

**Postman:** import `postman/myhealth.postman_collection.json`. In the collection's Authorization tab,
"Get New Access Token" logs in on gatekeeper's page. Tokens last 10 minutes. The same token
works in Swagger UI ("Authorize" button) and in [postman/curl.md](postman/curl.md).

**Database changes:** the whole schema is `sql/script.sql`, edited in place, and Docker only runs it when
the data volume is empty. Each PR that changes it lists a one-off SQL command to apply to an existing
database: `docker compose exec postgres psql -U myhealth -d myhealth -c "..."`.
To start over instead: `docker compose down -v` (deletes all the local data), then `up -d`.

## Deploy

Every step and setting a deployment needs. The server is not chosen yet. Each feature adds its part here.

gatekeeper must be deployed first, with myhealth registered in it as in [Login](#login-gatekeeper) but
with the production URLs.

### 1. Build and run

```bash
./gradlew bootJar                             # build/libs/myhealth-<version>.jar
java -jar build/libs/myhealth-<version>.jar   # Java 25
```

Never activate the `local` profile.

### 2. Database

1. An **own** PostgreSQL database and user, e.g. `myhealth`.
2. Run `sql/script.sql` **once** on the empty database, as its owner: it creates the `myhealth` schema,
   its tables and the extension `unaccent` (part of PostgreSQL's standard "contrib" package).
3. Later schema changes: the one-off SQL commands listed in each PR, in order, before deploying the new
   version (the startup validates the schema).

### 3. Settings

Environment variables. A missing required setting stops the application at startup.

| Setting | Environment variable | Required | Example |
|---|---|---|---|
| Database URL | `DB_URL` | yes | `jdbc:postgresql://db:5432/myhealth` |
| Database user | `DB_USERNAME` | yes | `myhealth` |
| Database password | `DB_PASSWORD` | yes | (secret) |
| gatekeeper's issuer URL | `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUERURI` | yes | `https://login.example.com` |
| The web app's origins, separated by commas | `CORS_ALLOWED_ORIGINS` | yes | `https://health.example.com` |
| Key of the USDA's FoodData Central ([free](https://fdc.nal.usda.gov/api-key-signup)) | `USDA_API_KEY` | yes | (secret) |
| JSON logs (ECS) | `LOGGING_STRUCTURED_FORMAT_CONSOLE` | recommended | `ecs` |

### 4. Network, monitoring and backups

- The API listens on `8083` (HTTP), behind a reverse proxy that terminates **HTTPS**.
- The **management port `8093` is never public**: only the monitoring system reaches it.
- The database is its own, never shared with another app, and reachable only from myhealth.
- The app calls `https://api.nal.usda.gov` (443): allow it if the outgoing traffic is restricted.
- Every response has an `X-Request-Id`, which finds the request in the logs.
- **Back up** the database: it holds private health data.
