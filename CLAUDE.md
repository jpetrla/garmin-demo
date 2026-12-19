# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Keep this file general: commands, conventions and non-obvious pitfalls. Don't describe business logic, endpoints, fields, class internals or version numbers here. Those belong in the code, its comments and tests.

## Project

Spring Boot / Java REST API that imports Garmin `.fit` activity files into PostgreSQL. It is a practice project, so prefer simple solutions. Maven wrapper build; Lombok and MapStruct run as annotation processors. Versions are in `pom.xml`.

## Commands

```bash
./mvnw verify                                   # full build + all tests + coverage report (what CI runs)
./mvnw test -Dtest=SomeTest                     # one test class
./mvnw test -Dtest=SomeTest#someMethod          # one test method
docker compose up -d postgres                   # local DB for ./mvnw spring-boot:run
docker compose up --build                       # DB + the app in a container
```

- Integration tests (`*IntegrationTest`) start PostgreSQL via Testcontainers, so **Docker must be running**. If it isn't, they fail with "Could not find a valid Docker environment" while the other tests still pass.
- There is no separate lint/format step.

## Architecture and conventions

- **Package by feature** under `cz.jpetrla.garmin.demo`. Each feature keeps its own API, persistence and integration code in subpackages; `web` holds only cross-cutting MVC config and exception handling.
- **External formats and services are isolated**: FIT SDK types stay inside the parser and Garmin HTTP calls inside the Garmin client. The rest of the app works with its own types.
- **Errors**: throw a specific exception and map it to an RFC 7807 `ProblemDetail` in the global exception handler, not in controllers. Never return internal details or upstream error messages to the client; log them instead.
- **Schema** is managed only by Flyway (`src/main/resources/db/migration`). Never edit an applied migration; add a new one. Hibernate only validates, so any mismatch between entities and schema fails startup.
- **Adding an activity field** means changing the parser and its output type, the entity, the API response and adding a migration. MapStruct fails the build only for a target field without a source; a field missing from the target is dropped silently.

## Configuration and security

- Secrets come from environment variables or an untracked `.env` file in the working directory (values without quotes). Never commit or log them. The app must be able to start without the Garmin API key.
- The API has no authentication and serves personal health data, so it must be reachable only from the local machine: the app binds to `127.0.0.1` by default, only the container image listens on all interfaces, and Compose publishes ports on `127.0.0.1`. Use `127.0.0.1` instead of `localhost` in HTTP clients that try only IPv6 (`::1`).

## Tests

- The test `application.properties` **replaces** the main one rather than merging with it, so every property a test context needs must have a default in code or be set there.
- Tests must never use a real API key or reach the real Garmin host.
- Shared fixtures and the Testcontainers configuration are in the `testsupport` package. Build FIT files with the fixtures there; don't commit real activity files.
