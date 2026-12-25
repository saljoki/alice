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

`http://localhost:8080/actuator/health` then answers `UP`. To see the web app there too, run `npm ci && npm run build` in `web/` first. The database is empty again after each restart.

### Try things out

These only exist in local runs and tests, never in the packaged application.

| What | How |
|---|---|
| Read the emails, with the sign-in codes | `http://localhost:8080/local/emails` |
| Jump ahead, for example to the questions of week 4 | `http://localhost:8080/local/time?forwardDays=28`. The browser keeps its own time, so some dates on screen are then wrong |
| Be someone who is already halfway, waits for a first plan, is three weeks in or is on day 28 | `http://localhost:8080/local/people` lists them. Every press makes a new person through the API and signs the browser in |
| Switch on the Calm Programme and the add-ons | `./mvnw spring-boot:test-run -Dspring-boot.run.arguments=--alice.local.offer-programmes=true` |

### In production

It doesn't start without the [database settings](#databases) and these:

| Setting | What it is |
|---|---|
| `SPRING_MAIL_HOST` (and `_PORT`, `_USERNAME`, `_PASSWORD`) | The SMTP server of the email provider (D-25). It must offer STARTTLS, which is port 587 at most providers. For port 465, also set `SPRING_MAIL_SSL_ENABLED=true` |
| `ALICE_IDENTITY_MAILFROM` | The sender's address |
| `ALICE_IDENTITY_SECRET` | At least 32 random characters. Changing it only cancels the codes sent in the last 10 minutes and restarts the rate limits |
| `ALICE_QUESTIONNAIRETEXTS` | Path of the private file with the licensed questionnaire wording (D-72), see [`config/questionnaires`](../config/questionnaires/README.md) |

It also refuses to start while anything in `config/` that the release uses is a draft or has no sign-off (D-73). Staging sets `ALICE_RELEASE_ALLOWDRAFT=true` to get a warning instead. The [runbook](../docs/RUNBOOK.md) has the settings for every environment and the nightly jobs.

## Modules

A module is a package directly under `app.alice`.

- Other modules may use the types in that package. Everything below it, such as `identity.internal`, is private.
- Modules may not depend on each other in a circle.
- Only `identity` handles email addresses. Outside its private code, no type, field, method or parameter may even be named after one.
- Only `identity` may ask Spring for a bean by name (`@Qualifier`, `@Resource`), because that is how its database could be reached.

`ModuleBoundaryTest` fails the build when one of these is broken. Reviewers still have to catch two things: `identity` handing out an address under another name, and `getBean("identityJdbcClient")` outside `identity`.

| Module | Owns |
|---|---|
| `identity` | Email address, sign-in codes, sessions, consent records |
| `account` | Profile and the answers it replaced, time zone, time commitment, locks |
| `assessment` | Questionnaires, scoring, the reassessment schedule |
| `allocation` | The allocation rules, plan offers, tone and the texts that depend on it |
| `plan` | Activities, the weekly plan, ratings, history and SOS uses |
| `programme` | Calm Programme and add-ons. Switched off |
| `checkin` | Daily check-ins and the 14-day trend |
| `safety` | Triggers S1 to S4, safety events, help resources |
| `analytics` | Usage events and reports |
| `privacy` | Export, deletion, retention jobs |
| `config` | Loading `config/`, its release ID and the release gate |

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
