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

{{open}} points are still open for this release. The release gate prints more lines, because it names a study once for every place that uses it.

{{places}}
