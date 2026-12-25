# Config

The values behind Alice's behaviour, as YAML: thresholds, activities, questionnaires, safety, tone and texts. These files replace the spreadsheet as the source of values (D-16 and D-17 in [DECISIONS.md](../docs/DECISIONS.md)). The backend reads them when it starts, and stops if a field is missing, unknown or out of range.

- **Every change gets its own release ID:** the `version` from `release.yaml` plus a fingerprint of all files here. Each decision, plan and safety event stores it. Raise `version` for a release, not for every change.
- **Some values are in two files**, because two modules need them. `RepeatedValuesTest` fails if only one is changed.

## What has to be approved

The backend refuses to start for real people while anything this release uses is a draft. The list it prints is the list to work through. Parts that `release.yaml` switches off count again as soon as they are switched on (`ReleaseScope`).

The people who approve don't read these files. They get [`docs/sign-off`](../docs/sign-off/README.md), which shows everything in plain words and is generated from here. **After any change in this folder, generate it again** (the commands are there, and a test fails if you forget). It also lists which answers each place is waiting for.

| Found | How to solve it |
|---|---|
| `status is draft` | Once every answer for that place is a yes, change the status to `approved` and note who and when: `status: approved  # Full Name, 2027-01-31` |
| `no status, so nobody has approved it` | Give every value of that file a status, its own or one above it. It starts as `draft` |
| `evidence E01 isn't signed off` | Fill in `signedOffBy` and `signedOffOn` for that entry in `evidence.yaml` |
| `no evidence and no agreed exemption` | Add the evidence, or record under `exemptions` in `evidence.yaml` what can go without, why, who agreed and when |
