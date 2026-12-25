<!-- Generated from config/. Don't edit it here, README.md says how to change it. -->

# Sign-off for the first release

What the reviewers have to approve before real people can use Alice, in plain words. Each reviewer needs one file:

| Who | Read | About |
|----------------|--------------------------|----------------------------------------|
| **Clinical reviewer** (not named yet) | [clinical.md](clinical.md) | Help for people in distress, breathing exercises, meditation, exercise |
| **Lawyer** (not named yet) | [legal.md](legal.md) | Consent, privacy, deletion, age, public pages, emails, risks |
| **Science** (Eva Feredoes) | [science.md](science.md) | Questionnaires, evidence, the rules for the plan, tone and texts |

Two more files belong to them: [activities.md](activities.md) with all instructions, and [public-pages.md](public-pages.md) with the privacy notice, terms and support pages.

**How to answer.** Write "approved", "change to ..." or a comment under each item, with your name and the date. The items at the top matter most.

**What isn't in here**

- The eight-week Calm Programme and the extra programmes. They are switched off, and get their own sign-off before they are switched on.
- Headings, buttons and error messages of the screens, unless they matter for safety or consent. They wait for the designer.
- The questions to the founder, in [QUESTIONS.md](../QUESTIONS.md).

## For developers

**These files are generated** from `config/`, apart from the prose, which is in `backend/src/test/resources/sign-off/`. Tests fail when they are out of date. To write them again:

```bash
cd backend && ./mvnw test -Dtest=SignOffDocumentTest -Dsign-off.write=true
cd web && npm test -- src/features/public -u
```

The second command writes `public-pages.md`, which comes from the pages of the web app.

**To make the Word copies,** each with the other files that it needs:

```bash
cd docs/sign-off
pandoc -f markdown-smart clinical.md activities.md public-pages.md -o clinical.docx
pandoc -f markdown-smart legal.md public-pages.md -o legal.docx
pandoc -f markdown-smart science.md activities.md -o science.docx
```

Keep filled-in copies out of this repository while it is public. Names and dates do go into `config/`, so tell the reviewers that everyone can read them there.

**How an answer gets into `config/`**

- **"Change to ...":** change the value, generate these files again, and ask the reviewer to look at the item once more. Some values are in two files. `RepeatedValuesTest` says which. Raise the `version` of a consent or questionnaire when its text or scoring changes ([how that works for questionnaires](../../config/questionnaires/README.md)).
- **"Approved" for a place in the table below:** once *all* items next to it are approved, change its status and note who and when: `status: approved  # Full Name, 2027-01-31`. The release gate reads only the word `approved`. It checks neither the comment nor whether something below has changed since (P-110, P-149). So whenever you change an approved value, set its status back to `draft` and ask again. A new value needs a status too, its own or one above it.
- **"Approved" for a study** (Science 4, E27 also Clinical 7): fill in `signedOffBy` and `signedOffOn` in `evidence.yaml`. The release gate needs both.
- **"No evidence needed"** (Science 5, Clinical 1, 4 and 6): add it to `exemptions` in `evidence.yaml`, with `item`, `reason`, `agreedBy` and `agreedOn`. `item` is the name that the release gate prints, for example `evidence.yaml > others > S1`.
- **Exact wording of a questionnaire** (Science 1): it goes into the private file `alice.questionnaire-texts`, never into this repository.
- **Items without a place in the table** (such as Clinical 9 and Legal 5): note the answer in [DECISIONS.md](../DECISIONS.md) and change the prose here.

73 points are still open for this release. The release gate prints more lines, because it names a study once for every place that uses it.

| Place in `config/` | Waits for | Now |
|---------------------------------------------|----------------------------------------|---------------|
| `account.yaml` | Legal 2, Legal 7, Science 8 | draft |
| `allocation.yaml`, `needBand` | Clinical 3, Science 6 | draft |
| `allocation.yaml`, `structureFit` | Science 12 | draft |
| `allocation.yaml`, `gentlerPace` | Science 12 | draft |
| `allocation.yaml`, `focusArea` | Science 7 | draft |
| `allocation.yaml`, `reallocation` | Science 12 | draft |
| `allocation.yaml`, `journalling` | Science 10 | draft |
| `allocation.yaml`, `breathing` | Science 10 | draft |
| `allocation.yaml`, `shorterMeditations` | Clinical 7 | draft |
| `allocation.yaml`, `timeCommitment` | Science 8 | draft |
| `allocation.yaml`, `catalogueConditions` | Science 11 | draft |
| `analytics.yaml` | Legal 8 | draft |
| `assessment.yaml` | Clinical 1, Science 3 | draft |
| `catalogue/flexible-plan.yaml` | Clinical 8, Clinical 10, Science 11 | draft |
| `catalogue/sos.yaml` | Clinical 8, Science 11 | draft |
| `checkin.yaml` | Science 13 | draft |
| `consents.yaml` | Legal 1 | draft |
| `identity.yaml` | Legal 10 | draft |
| `plan.yaml` | Science 8, Science 9 | draft |
| `plan.yaml`, `exerciseDisclaimer` | Clinical 11, Legal 6 | draft |
| `questionnaires/active_days.yaml` | Science 1, Science 2 | draft |
| `questionnaires/fitness.yaml` | Science 1, Science 2 | draft |
| `questionnaires/loneliness.yaml` | Science 1, Science 2 | draft |
| `questionnaires/mini_ipip.yaml` | Science 1, Science 2 | draft |
| `questionnaires/pss10.yaml` | Science 1, Science 2 | draft |
| `questionnaires/ryff42.yaml` | Science 1, Science 2 | draft |
| `questionnaires/safety_question.yaml` | Clinical 1 | draft |
| `questionnaires/sticsa_state.yaml` | Science 1, Science 2 | draft |
| `questionnaires/sticsa_trait.yaml` | Science 1, Science 2 | draft |
| `retention.yaml` | Legal 2, Legal 3, Legal 4 | draft |
| `safety.yaml` | Clinical 1, Clinical 2, Clinical 4, Clinical 5, Clinical 6 | draft |
| `texts.yaml` | Science 15 | draft |
| `tone.yaml` | Science 14 | draft |
| `evidence.yaml`, `entries` | Clinical 7, Science 4 | 21 open |
| `evidence.yaml`, `exemptions` | Clinical 1, Clinical 4, Clinical 6, Science 5 | 13 open |
| Private file with the licensed wording | Science 1 | 6 open |
