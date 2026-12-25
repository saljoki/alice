# Problems

What is wrong, risky or unfinished in the build. Started on 24 December 2026 from the reviews of each part.

- Add a problem when it is found. Move it to [Fixed](#fixed) in the same change that fixes it.
- Points the spec leaves open are in [QUESTIONS.md](QUESTIONS.md), our defaults and the errors in the spec itself in [DECISIONS.md](DECISIONS.md), and unbuilt work in [PLAN.md](PLAN.md). This file doesn't repeat them.

**High** must be solved before real people use Alice. **Medium** should be solved before launch. **Low** can wait. Problems marked R2 or R3 only matter once the Calm Programme or the add-ons are switched on.

## Open: ours to fix

| ID | Severity | Problem | Next step |
|---|---|---|---|
| P-01 | High | On the real backend, only joining, the questionnaires and the start of the first week are tested so far. The other screens have only run against a simulated API. | Test the other journeys too, including weeks 4 and 8 |
| P-02 | High | The release gate also stops on drafts of the programmes that are switched off, so R1 couldn't launch until the R2 and R3 content is approved. | Skip files that the release doesn't offer |
| P-03 | Medium | The release gate doesn't notice a rule, measure or activity that names no evidence at all. There is also no way to record an agreed exemption (M0-7). | Require the entry and add a format for exemptions |
| P-04 | Medium | A sign-up that breaks off between the two databases can leave an account row (birth year and time zone) that no job deletes. | Clean up accounts without an identity |
| P-05 | Low | The consent text says people can change their mind in settings. During onboarding only the questionnaire overview links there. | Add the link to "about you" and the first plan offer |
| P-06 | Medium | We ask for consent to reminders, but the web app sends none. | Ask only once reminders exist |
| P-07 | Medium | Tested in Chromium only. No Firefox, Safari or real screen reader yet. | Part of the accessibility audit (M4-6) |
| P-08 | Medium | Behind a load balancer, all users could share one sign-in limit if its address isn't trusted. | Check when the infrastructure is built (M0-3) |
| P-09 | Low | The breathing animation reads "in", "hold" and "out" from the label text, so rewording a label could break it. The web app also keeps its own copy of the SOS exercises for offline use. | Send the kind of each phase, and generate the copy from config |
| P-10 | Low | Some values exist in two config files and must be changed together: the add-on threshold, the 20 and 45 minute limits, the breathing and journalling mappings, and the exercise disclaimer. | Keep each one in a single file, or test that they match |
| P-11 | Low | No test proves that the data export is complete. One field is missing: when the user's plan started. | Compare the export with the columns of each table |
| P-12 | Low | A safety event is identified by its UTC day, so a request repeated just after midnight can record it twice. The user still sees the right screen. | Identify it by the questionnaire it belongs to |
| P-13 | Low | An impossible date in an SOS record gives a server error instead of a refusal. No normal client sends one. | Check the range |
| P-14 | Low | The total number of sessions (D-57) isn't shown, because the API doesn't return it. | Add it to the week |
| P-15 | Medium, R2 | Changing the days per week doesn't reach a running programme, and an add-on can start at the wrong pace. | Tell the programme when the time commitment changes |
| P-16 | Medium, R2 | People who join before the Calm Programme is switched on are never asked the imagery questions it needs. | Ask them before the first offer |
| P-17 | Low, R2 | Programme sessions don't appear in the history, and tone variants and shorter step lists (T16) aren't built for them. | Build with R2 |

## Open: someone else has to decide

| ID | Severity | Problem | Who | Until then |
|---|---|---|---|---|
| P-30 | High | No permission is confirmed for the wording of PSS-10, STICSA, Ryff, VVIQ, the activity question or the loneliness questions (L-3, Q7). | Science | The app shows short topic labels, marked as draft wording |
| P-31 | High | While the repository is public, anyone can read and copy the spec, the plan and these documents. | Repository owner | Make it private again once CI is no longer needed |
| P-32 | High | Company name, address and support email are missing from the public pages (Q11). The privacy notice, terms and disclaimer are drafts. | Kevin, legal | Highlighted placeholders |
| P-33 | High | The scoring keys were checked through search results, because the pages the spec links to are blocked in the build environment. | Science | Used as found. The weak spots are in DECISIONS.md, section 6 |
| P-34 | Medium | A locked account can see the help numbers, but pressing the help button isn't recorded. D-33 stops all processing, while D-39 wants every press on record. | Clinical, legal | Not recorded |
| P-35 | Medium | If very high stress stops and returns within 7 days, the user sees a help card, not the full screen again (D-37). | Clinical | As described |
| P-36 | Medium | One check-in of 7 or more already counts as "high daily stress" when suggesting activities. The spec gives neither a number nor a minimum of check-ins. | Science | As described |
| P-37 | Medium | Safety events store the numbers that set them off, so that decisions can be checked (D-65). The Data Management sheet says "no content". | Legal | Stored |
| P-38 | Medium | The help text opens with "It sounds like things are hard right now", also for someone who only looks at the help screen. | Clinical | As in the spec |
| P-39 | Medium | The under-18 screen shows the adult help list. Services for young people, such as Childline, aren't on it. | Clinical | Adult list |
| P-40 | Medium | The web check-in needs a connection. The spec wants it to work offline. | Kevin | Offline comes with mobile (A-3) |
| P-41 | Low | "After 3 completions" in D-47 can be read two ways. We wait for 3 completions that have a check-in on that day and the next. | Science | As described |
| P-42 | Medium, R2 | The programme sheet puts the week 4 and week 8 questionnaires inside two sessions, but they only become due on days 28 and 56, after someone on schedule has passed those sessions. | Science | Home asks them when they are due |
| P-43 | Medium, R3 | Some of the advice services named in the sheet may not cover Scotland or Northern Ireland. | Content owner | As in the sheet, not checked |

## Accepted

| ID | Problem | Why |
|---|---|---|
| P-50 | Someone who knows an email address can use up its sign-in codes and block that person for a while. | Comes with any limit on codes. The block ends by itself |
| P-51 | If the reply to a high score is lost and the retry comes on the next day, the help screen isn't repeated. | Rare, and the help button is on every screen |
| P-52 | Two deletion requests at the same moment can send two emails. | The deletion still happens once |

## Fixed

| ID | Area | Problem | Fix |
|---|---|---|---|
| P-60 | Safety | If working out the plan failed right after a Yes to the safety question, the record of the Yes was lost with it. | The Yes is stored on its own first |
| P-61 | Safety | A phone clock a few minutes fast lost every check-in, so S2 could never fire for that user. | Such times are accepted and set to now |
| P-62 | Safety | Stress of 8.9 was saved as 8, below the S2 limit, and 0.9 on the safety question counted as No. | Answers must be whole numbers |
| P-63 | Security | Changing the email address got around the fresh sign-in that the data export needs. Anyone at an open browser could take over the account. | Changing the address needs a sign-in within 10 minutes too |
| P-64 | Privacy | Someone who withdrew consent and later asked for deletion was deleted up to 28 days later than promised. | The earliest day counts |
| P-65 | Privacy | If the deletion of an inactive or half-deleted account failed, the account was open again. | Locked first, and its account row goes almost last |
| P-66 | Privacy | After a restore, deletion dates were overwritten and old notices could delete someone who had come back. | Both corrected, in the job and in the runbook |
| P-67 | Privacy | A mistake in the private questionnaire file could write licensed wording to the log. | The message gives only the line number |
| P-68 | Release | The release gate accepted a new config file that had no status at all. | A missing status stops the release |
| P-69 | Questionnaires | The first requests of a new user could deadlock and give a server error. | The lock is kept after a refusal |
| P-70 | Questionnaires | Travelling west could bring back a questionnaire that was already answered. | Answers count for their occasion, whatever the local day |
| P-71 | Plan offer | After a declined offer, the check 28 days later came too early to offer anything. | The wait counts from the offer, not from the answer |
| P-72 | Plan offer | Accepting a new offer replaced the pace the user had chosen. | The user's own pace stays |
| P-73 | Weekly plan | A swap to another focus area couldn't be undone. | The original activity stays on offer |
| P-74 | Weekly plan | People whose profile points to a type of journalling didn't get the better starting rating of D-47. | The chosen type counts as recommended |
| P-75 | Usage events | A mistake in a usage event could have failed the user's request, for example a check-in. | Tests fail on it. In production the event is dropped and logged |
| P-76 | Usage events | Starting onboarding and changing the time commitment were never recorded, and the check-in rate was too low. | Recorded, and counted by local day |
| P-77 | Sign-in | An address such as `sam..b@example.com` was accepted, and then the email failed. | Refused as a wrong address |
| P-78 | Calm Programme | People with higher trait anxiety could get eyes-closed or longer versions (R21), and some sessions ran twice as long as planned. | Versions and lengths corrected |
| P-79 | Calm Programme | Restarting overwrote the user's own number of sessions, and a new pace could be ignored. | Both keep the user's choice |
| P-80 | Safety | Nothing stopped a later change from making the safety code depend on a release switch or on tone. | The build fails if it does |
| P-81 | Release | The container couldn't be built, because the image lacks `unzip` and the Maven wrapper then downloads another archive. | `unzip` is installed for the build |
