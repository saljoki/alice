# Alice

A wellbeing app for the UK: short questionnaires, a daily check-in, SOS breathing exercises and a weekly plan of activities.

| Folder | What it holds |
|---|---|
| [`backend/`](backend/README.md) | Spring Boot application |
| [`web/`](web/README.md) | React web app. The backend serves it, so both run on one address |
| [`config/`](config/README.md) | Thresholds, mappings, safety values, activities and texts |
| [`app/`](app/README.md) | iOS and Android. Not started (M0-5) |
| [`infra/`](infra/README.md) | Google Cloud set-up. Not started (M0-3) |
| [`docs/`](docs/PLAN.md) | [Plan](docs/PLAN.md), [decisions](docs/DECISIONS.md), [open questions](docs/QUESTIONS.md), [known problems](docs/PROBLEMS.md), [threat model](docs/THREAT_MODEL.md), what the reviewers have to [sign off](docs/sign-off/README.md) and the [original specification](docs/spec) |

## Try it

You need JDK 25, Node 22.22 or newer, and Docker.

```bash
cd web && npm ci && npm run build
```

```bash
cd backend && ./mvnw spring-boot:test-run
```

Open `http://localhost:8080`. No email is really sent: `http://localhost:8080/local/emails` shows the sign-in codes. The [backend README](backend/README.md#try-things-out) explains how to load sample people, jump to week 4 or switch the programmes on.

[What is built](docs/PLAN.md#what-is-built) and what isn't. Most texts and all sign-offs are still drafts, so a production start is refused.

## Working on it

- Start each branch from `main` and name it after its purpose, for example `feature/daily-check-in` or `fix/late-sync-duplicates`.
- CI runs on every push. It builds and tests the backend on a real MySQL, tests the web app in the engines of Chrome and Safari and together with the real backend, builds the container, checks every YAML file, scans the whole history for secrets and looks up our libraries in the public list of known vulnerabilities. On `main` it also takes Firefox, and Safari's engine with the real backend. Every Monday it looks up the libraries on `main` again.
- If the check of the libraries fails, update the library it names. Spring Boot sets most Java versions. If its newest release doesn't have the fix yet, set the version yourself in `backend/pom.xml`, for example `<tomcat.version>`, and remove that line after the next update of Spring Boot. If there is no way yet, add an exception with a reason and an end date to [`osv-scanner.toml`](osv-scanner.toml).
- Never commit a secret or a real person's data. If a secret gets in, revoke it first, then remove it.
