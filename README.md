# Alice

A wellbeing app for the UK: short questionnaires, a daily check-in, SOS breathing exercises and a weekly plan of activities.

| Folder | What it holds |
|---|---|
| [`backend/`](backend/README.md) | Spring Boot application |
| [`app/`](app/README.md) | iOS, Android and web client. Starts with M0-4 |
| [`config/`](config/README.md) | Thresholds, mappings, safety values, catalogue and texts. Starts with M0-6 |
| [`infra/`](infra/README.md) | Google Cloud set-up. Starts with M0-3 |
| [`docs/`](docs/PLAN.md) | [Plan](docs/PLAN.md), [decisions](docs/DECISIONS.md), [open questions](docs/QUESTIONS.md), [known problems](docs/PROBLEMS.md) and the [original specification](docs/spec) |

## Working on it

- Start each branch from `main` and name it after its purpose, for example `feature/daily-check-in` or `fix/late-sync-duplicates`.
- CI runs on every push. It builds and tests the backend on a real MySQL, checks every YAML file and scans the whole history for secrets.
- Never commit a secret or a real person's data. If a secret gets in, revoke it first, then remove it.
