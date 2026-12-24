# Backend

One Spring Boot application on Java 25 and MySQL 8.4. The reasons are in [DECISIONS.md](../docs/DECISIONS.md) (D-13 to D-18, D-27).

## Run it

You need JDK 25 and Docker.

Build and run every test:

```bash
./mvnw verify
```

Start it locally on port 8080 with a throwaway database:

```bash
./mvnw spring-boot:test-run
```

`http://localhost:8080/actuator/health` then answers `UP`. The database is empty again after each restart. Emails aren't sent: read them, with the sign-in codes, at `http://localhost:8080/local/emails`.

Production also needs these settings and doesn't start without them:

| Setting | What it is |
|---|---|
| `SPRING_MAIL_HOST` (and `_PORT`, `_USERNAME`, `_PASSWORD`) | The SMTP server of the email provider (D-25) |
| `ALICE_IDENTITY_MAILFROM` | The sender's address |
| `ALICE_IDENTITY_SECRET` | At least 32 random characters. Changing it only cancels the codes sent in the last 10 minutes and restarts the rate limits |

## Modules

A module is a package directly under `app.alice`.

- Other modules may use the types in that package. Everything below it, such as `identity.internal`, is private.
- Modules may not depend on each other in a circle.
- Only `identity` handles email addresses. Outside its private code, no type, field, method or parameter may even be named after one.
- Only `identity` may ask Spring for a bean by name (`@Qualifier`, `@Resource`), because that is how its database could be reached.

`ModuleBoundaryTest` fails the build when one of these is broken. Reviewers still have to catch two things: `identity` handing out an address under another name, and `getBean("identityJdbcClient")` outside `identity`.

| Module | Owns | Starts with |
|---|---|---|
| `identity` | Email address, sign-in, consent records | Exists |
| `config` | Loading the YAML values and their release ID | M0-6 |
| `safety` | Triggers S1 to S4, safety events, help resources | M0-8 |
| `account` | Account status, time zone, deletion | M1-1 |
| `checkin` | Daily check-ins | M1-5 |
| `analytics` | First-party events | M1-10 |
| `assessment` | Questionnaires and scoring | M2-1 |
| `allocation` | The allocation rules and their decision log | M2-6 |
| `plan` | Catalogue, weekly plan, ratings and SOS uses | M3-1 |

## Databases

There are two schemas, each with its own MySQL user. Neither user can see the other schema, and only the internal `user_id` links them.

| Schema | Used by | Migrations | Settings |
|---|---|---|---|
| `service` | Every module except `identity`. Injected by default | `db/service` | `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` |
| `identity` | `identity` only, through `@IdentityDb` | `db/identity` | `ALICE_IDENTITY_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` |

- Migrations run at start-up. Never edit one that has reached `main`; add a new one.
- `@Transactional` uses the service database. In `identity`, write `@Transactional("identityTransactionManager")`.
- No transaction covers both schemas. Anything that writes to both must be safe to repeat.
- Times are stored in UTC and set by the application, not by the database, so that tests can control the clock.

Tests that need the database use `@BackendTest`. They share one application and one database, so clean up after yourself or roll back.
