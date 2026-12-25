# Config

The values behind Alice's behaviour, as YAML: thresholds, activities, questionnaires, safety, tone and texts. These files replace the spreadsheet as the source of values (D-16 and D-17 in [DECISIONS.md](../docs/DECISIONS.md)). The backend reads them when it starts, and stops if a field is missing, unknown or out of range.

- **Every change gets its own release ID:** the `version` from `release.yaml` plus a fingerprint of all files here. Each decision, plan and safety event stores it. Raise `version` for a release, not for every change.
- **Some values are in two files**, because two modules need them. `RepeatedValuesTest` fails if only one is changed.

## What has to be approved

The backend refuses to start for real people while anything this release uses is a draft. The list it prints is the list to work through. Parts that `release.yaml` switches off count again as soon as they are switched on (`ReleaseScope`).

| Found | How to solve it |
|---|---|
| `status is draft` | The person responsible reads the values and changes the status to `approved` |
| `evidence E01 isn't signed off` | Fill in `signedOffBy` and `signedOffOn` for that entry in `evidence.yaml` |
| `no evidence and no agreed exemption` | Add the evidence, or record under `exemptions` in `evidence.yaml` what can go without, why, who agreed and when |
