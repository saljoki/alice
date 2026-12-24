# Questionnaires

One file per questionnaire: the scale, the items and the scoring key. `config/assessment.yaml` says which ones are asked, when and in which order.

| Field | Meaning |
|---|---|
| `version` | Raise it with every change to the scale, the items or the scoring. A half-finished questionnaire of another version starts again |
| `items[].id`, `number` | The ID never changes once people have answered. The number is the published one |
| `items[].topic` | What the item is about, in our own words. Never the licensed wording |
| `items[].text` | The exact wording. Only for questionnaires in the public domain and our own questions, and then for every item |
| `items[].reversed` | Counts as lowest plus highest minus the answer |
| `scores[]` | The sum of the items with this `subscale`, of the listed `items`, or of all items |
| `scores[].lowest`, `highest` | The published range. The backend doesn't start if the items and the scale give another range |

The raw answer is always the number shown on the scale. Reversing happens only when scoring.

Never delete a file once people have answered it: their data export needs it. Take it out of `config/assessment.yaml` instead.

## Licensed wording stays out of this repository

The wording of licensed questionnaires is read at start-up from a file outside the repository. Its path is in the setting `alice.questionnaire-texts` (environment variable `ALICE_QUESTIONNAIRE_TEXTS`). Without the file the app shows the topics instead, and the API marks the questionnaire with `draftWording: true`. That is good enough for testing, and not for real users.

For each questionnaire the file has the official instruction, answer labels and items:

```yaml
some_questionnaire:
  instruction: The official instruction
  labels:
    1: The official label of answer 1
    2: The official label of answer 2
  items:
    q1: The official wording of item 1
    q2: The official wording of item 2
```

- A questionnaire needs every one of them, or must be left out completely. Several of our own answer labels are paraphrases, or unknown (`vviq`, `mcoi`, `ryff42`), so official items with our labels wouldn't be the published questionnaire.
- The numbers are ours, not always the published ones. In `vviq` 5 is the most vivid answer, which the original numbers 1.
- An unknown questionnaire, answer or item, or an empty text, stops the backend from starting.

## After correcting a scoring key

Raise the `version`, then start the backend once with `alice.rescore` set to the questionnaire's ID (environment variable `ALICE_RESCORE`). It calculates the stored scores again from the raw answers. Decisions already made keep the scores they were based on.
