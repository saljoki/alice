# Alice

A wellbeing app for the UK: short questionnaires, a daily check-in, SOS breathing exercises and a weekly plan of activities.

| Folder | What it holds |
|---|---|
| [`backend/`](backend/README.md) | Spring Boot application |
| [`web/`](web/README.md) | React web app. The backend serves it, so both run on one address |
| [`config/`](config/README.md) | Thresholds, mappings, safety values, activities and texts |
| [`app/`](app/README.md) | iOS and Android. Not started (M0-5) |
| [`infra/`](infra/README.md) | Google Cloud set-up. Not started (M0-3) |
| [`docs/`](docs/PLAN.md) | [Plan](docs/PLAN.md), [decisions](docs/DECISIONS.md), [open questions](docs/QUESTIONS.md), [known problems](docs/PROBLEMS.md), what the reviewers have to [sign off](docs/sign-off/README.md) and the [original specification](docs/spec) |

## Try it

You need JDK 25, Node 22.22 or newer, and Docker.

```bash
cd web && npm ci && npm run build
```

```bash
cd backend && ./mvnw spring-boot:test-run
```

Open `http://localhost:8080`. No email is really sent: `http://localhost:8080/local/emails` shows the sign-in codes. The [backend README](backend/README.md#try-things-out) explains how to jump to week 4 or switch the programmes on.

[What is built](docs/PLAN.md#what-is-built) and what isn't. Most texts and all sign-offs are still drafts, so a production start is refused.

## Working on it

- Start each branch from `main` and name it after its purpose, for example `feature/daily-check-in` or `fix/late-sync-duplicates`.
- CI runs on every push. It builds and tests the backend on a real MySQL, tests the web app in a browser, also together with the real backend, builds the container, checks every YAML file and scans the whole history for secrets.
- Never commit a secret or a real person's data. If a secret gets in, revoke it first, then remove it.
