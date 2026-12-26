# Alice: build plan

Based on Technical Specification v0.1 ([`Alice_TechSpecs.docx`](spec/Alice_TechSpecs.docx)) and its companion spreadsheet ([`Alice_MegaMega.xlsx`](spec/Alice_MegaMega.xlsx)), reviewed 24 December 2026. M0-6 copies the values from the spreadsheet into the repo; after that, the repo holds the live values (D-17).
[DECISIONS.md](DECISIONS.md) holds the choices behind this plan (D-nn). [QUESTIONS.md](QUESTIONS.md) holds the 18 open questions (Qn), and [PROBLEMS.md](PROBLEMS.md) what is known to be wrong or unfinished (P-nn).

## In short

- **R1** is onboarding, the daily check-in, SOS, signposting and the Flexible Plan. The web app comes first, then iOS and Android (D-04).
- **The backend and the web app are built**, including the Calm Programme and the add-ons, which are switched off (D-71). See [What is built](#what-is-built). Mobile starts with a spike on real phones that settles its framework (D-10), once the flows and screens are ready.
- **People will set the launch date, not code.** R1 can't launch without questionnaire texts and licences, evidence sign-off, a clinical reviewer, legal review and content. The clinical reviewer, the legal reviewer and the R1 content have no named owner. Start the long-lead list (L items) now.

### What the scope choices cost

Deferring social, Calm and Start to Run is still the right call, but it has side effects:

| Effect | Handled by |
|---|---|
| **Need level changes nothing in R1.** People with elevated need who would have been offered Calm get the same plan as everyone else. | Signposting still applies. Clinical and science confirm (D-45). |
| **Connect is nearly empty.** Every activity that involves other people is deferred. Lonely users get a loving-kindness meditation. | Q1, D-44 |
| **Move is thin too.** It has a walk and a walking meditation. Start to Run has no schedule, so a fitness goal leads nowhere. | Q2, D-44. The goal question is left out. |
| **35 of the 160 onboarding questions have little or no use in R1.** | Q3, D-43. We propose leaving them out, which changes a decision in the spec. The VVIQ and MCOI permissions can then wait too. |

## Releases

```mermaid
flowchart LR
  L[Long-lead items] --> R1
  M0[M0 Foundations] --> M1[M1 Core daily loop] --> M2[M2 Profile and allocate] --> M3[M3 Flexible Plan] --> M4[M4 Launch readiness] --> R1((R1 launch on the web))
  R1 --> P[R1.1 iOS and Android]
  R1 --> R2[R2 Calm] --> R3[R3 Add-ons] --> R4[R4 Start to Run] --> R5[R5 Social]
```

| Release | Contains | Can't launch without |
|---|---|---|
| **R1** | Core and Flexible Plan on the web. Journal text isn't stored, and there are no reminders | L-1 to L-10 and M4 |
| **R1.1** | The same on iOS and Android, plus offline check-ins, reminders and a private journal | Flows and screens, M0-5, store accounts |
| **R2** | Staged roll-out, 8-week Calm Programme | 13 new catalogue rows (20 pieces: CAL-12 to -23, LRN-01 to -08), VVIQ permission, a name agreed with legal, clinical sign-off |
| **R3** | Add-ons on the same programme engine | 9 new catalogue rows (12 pieces: CAL-24 to -27, LRN-09 to -12, AOM-01 to -04) |
| **R4** | Start to Run on the same programme engine | Session schedule and permission |
| **R5** | Groups, chat, leaderboards, S5 | Its own legal and clinical gate, MCOI permission |

R3 or R4 can go before R2 only if it takes R2-0 (staged roll-out) and R2-1 (programme engine) with it. R3 would then also need CAL-18 and CAL-19, and R4 the height and weight questions.

## How to read the work items

- **Size** is relative: S is one small change, M is a few, L should be split before anyone starts it. There are no dates, because team size and target date are unknown (Q12).
- **After** lists work items that must be finished first.
- **Waits on** lists outside input for the final version. Start without it and use a placeholder marked as unapproved. The release gate (M0-7) keeps placeholders out of production.
- Each item ends when its "Done when" holds in CI or on a real phone.

### IDs

- **R1 to R5** (one digit) are releases, and R2-1 is a work item in release R2. **R01 to R23** (two digits) are the spec's allocation rules.
- **S1 to S5** are safety triggers: S1 yes to the self-harm question, S2 very high stress in 5 of the last 7 check-ins, S3 high questionnaire score, S4 the help button, S5 distress in chat.
- **CAL, MOV, CON, SOS, LRN, AOM** are activities. **T** is a tone rule, **E** an evidence entry, **M01 to M21** a measure. W4-S1 is week 4, session 1 of the Calm Programme.
- **Focus area** is what the spec calls the lead pillar: Move, Connect or Calm.

## What is built

As of 25 December 2026. "Built" means written and tested, not approved: every text is a draft until someone signs it off. What we know to be wrong is in [PROBLEMS.md](PROBLEMS.md), and what the reviewers have to read and approve is in [sign-off](sign-off/README.md).

| State | Items |
|---|---|
| **Built** | M0-1, M0-2, M0-6 to M0-9, M1-2, M1-3, M1-4, M1-7, M1-9, M1-10, M2-1, M2-2, M2-4 to M2-9, M3-1, M3-4, M3-5, M3-7 to M3-10, M4-1, M4-2, M4-5 |
| **Built differently for the web** | **M1-1:** sessions live on the server (D-19). **M1-6:** S2 is checked on the server with every check-in (D-18). **M3-6:** journal text is never stored or sent (D-23) |
| **Partly built** | **M0-10:** logs are proven clean, but there is no crash reporting and there are no alerts. **M1-5:** without the offline queue (P-40). **M1-11:** time travel and sample people in local runs, nothing on staging. **M2-3:** scoring works, but the exact wording and the sign-off are missing. **M3-3:** timers and written instructions, no recorded audio. **M4-3:** deletions can be replayed after a restore, but no drill was run. **M4-7:** the [threat model](THREAT_MODEL.md) and our own attacks, no penetration test yet. **M4-10:** pages with draft texts and gaps. **M4-11:** the runbook, not rehearsed |
| **Built, switched off** | R2-1 to R2-4, R3-1 and R3-2, which are the Calm Programme and the add-ons (D-71) |
| **Not started** | M0-3 (Google Cloud), M4-4, M4-6, M4-8, M4-12, and all of mobile: M0-4, M0-5, M1-8, M3-2, M4-9, M4-13 |

## Long-lead items (no code, start now)

| ID | Item | Owner | Blocks |
|---|---|---|---|
| L-1 | Name the publishing company. Open Apple and Google organisation accounts, a Google Cloud organisation with billing, and a domain. | Q11 | M0-3 production, M1-1 real emails, store test builds, R1 |
| L-2 | Questionnaire pack for PSS-10, STICSA, Mini-IPIP, Ryff, Milton and loneliness: exact texts, labels, reversed items, which item belongs to which scale, one worked example each. Plus wording for Alice's own questions. | Science, Q7 | M2-3 finishing, R1 |
| L-3 | Written permissions for PSS-10, STICSA, Ryff, Milton and loneliness. A fallback for PSS-10. | Science, Q7 | Any real user |
| L-4 | Name the clinical reviewer. Review S1 to S4, the signposting text, the help numbers, and D-45. | Q10 | R1 |
| L-5 | Written opinion on medical device status. **Get a first view before M2-6 starts:** a yes changes how the scoring and allocation must be built. | Q10 | M2-6, R1 |
| L-6 | DPIA, DPO decision, privacy notice, terms, exercise disclaimer, processor contracts, ICO fee, and procedures for breaches, data rights and complaints. | Q10 | Any real user |
| L-7 | Evidence sign-off for R1: 21 of the 34 entries (E01 to E04, E07 to E12, E14 to E20, E22 to E24, E27). Add entries, or agree exemptions, for R23, S1, S2, S4, the weekly plan rules (D-46, D-47) and Alice's own questions. Link R10 to E11. | Science, Q10 | R1 |
| L-8 | R1 content: audio for CAL-01 and CAL-02 (phrase-based) in 10 and 20 minutes, and for CAL-06 in 10 and 30 minutes, 6 recordings with transcripts. The weekly plan never picks the 20-minute CAL-06, because users choose their time in steps of 15 minutes. The 10-minute CAL-01 must work with eyes open (D-70). Written instructions for the rest, and breathing rhythms in seconds. New Connect and Move activities if Q1 and Q2 agree. | Q1, Q2, Q8 | M3 finishing, R1 |
| L-9 | Screen designs, brand tokens, pillar colours and icons, banned words. | Q9 | Final UI |
| L-10 | Text inventory: every string with its ID, tone dimension, neutral default and approval. Includes "your style" lines, reminders, errors and offline states. Skip variants that are off in R1 (D-56). | Q9 | M3-9, R1 |
| L-11 | Start Calm Programme content production. | Q8 | R2 |

## M0. Foundations

**Exit:** a build on a real iPhone and Android phone calls the staging API, and the spike confirms the client framework.

| ID | Item | Done when | Size | After | Waits on |
|---|---|---|---|---|---|
| M0-1 | Monorepo and CI: `backend/`, `app/`, `config/`, `infra/` | Every pull request builds and tests the backend, validates the config and scans for secrets and for libraries with known vulnerabilities. App builds join in M0-4 | S | — | — |
| M0-2 | Backend skeleton: modules, `identity` and `service` schemas, Flyway | ArchUnit fails the build if a module reaches into another, or if anything outside `identity` reads an email. Tests run on real MySQL | M | M0-1 | — |
| M0-3 | Infrastructure as code: staging and production, Cloud Run, Cloud SQL, storage, secrets, scheduler, all in London | Staging deploys from the main branch. A check on staging proves that neither database user can read the other schema (see D-15). Nobody has standing access to production data, and emergency access is logged. Backups expire within 35 days | L | M0-1 | L-1 |
| M0-4 | App skeleton: navigation, theme tokens, API client generated from OpenAPI | Installs on both platforms and shows data from staging. CI compiles iOS, Android and web | M | M0-2, M0-3, M0-5 | — |
| M0-5 | **Client spike, go or no-go. Do this first.** Throwaway code on real phones | Proven: offline check-in opened from a reminder, audio with the screen locked, an encrypted database kept out of cloud backup, a 21-item questionnaire with VoiceOver and TalkBack, and the web build. Result recorded in D-10 | M | — | — |
| M0-6 | Config module: measures, thresholds, safety, tone, catalogue as YAML with a schema and one release ID | R1 values transcribed from the spreadsheet, validated in CI, and shown as a readable table for science | L | M0-2 | — |
| M0-7 | Release gate | A production build fails if any R1 rule, measure or activity lacks an evidence ID (or a recorded exemption), a named sign-off or an approved status. Staging only warns | S | M0-6 | — |
| M0-8 | Safety config and guards | No enabled flag. Out-of-range values are rejected. The build fails if safety code depends on flags, experiments or tone. The app starts with its built-in copy when the fetch fails | M | M0-6 | — |
| M0-9 | Retention registry | A test fails if any table has no declared retention period and end action | S | M0-2 | — |
| M0-10 | Logging, crash reporting (D-26), alerts | A test proves that no score, answer or journal text reaches logs or crash reports | M | M0-2, M0-4 | — |

## M1. Core daily loop

**Exit:** an internal tester uses the app for a day in flight mode, reconnects, and nothing is lost or duplicated.

| ID | Item | Done when | Size | After | Waits on |
|---|---|---|---|---|---|
| M1-1 | Sign-up and sign-in by email code (D-19, D-25), session handling, change of email | Codes expire and are rate-limited. The access token holds the internal ID, never the email | M | M0-2, M0-4 | Domain: L-1 |
| M1-2 | Age check and consent ledger (D-30 to D-32) | Nothing reaches the server before the age check passes. Every consent stores type, wording version, channel and time | M | M1-1 | Final wording: L-6 |
| M1-3 | Withdrawing consent and deleting the account (D-33, D-63) | Both lock the app at once. Within 30 days the deletion job removes the user's rows from every table in the retention registry, except proof of consent and a deletion marker. A public web page accepts deletion requests too | M | M1-2, M0-9 | — |
| M1-4 | Signposting screen and help control (S4, D-39, D-40) | Reachable from every screen, works in flight mode, numbers open the phone or messages app | M | M0-4, M0-8 | Final text: L-4 |
| M1-5 | Daily check-in, and one offline queue for check-ins, SOS uses, activity events and safety events (D-60, D-61) | Two sliders, no value until touched. Late and repeated syncs never create duplicates. Missed days show as missing | M | M1-1 | Labels: L-2 |
| M1-6 | S2 on the device, with safety events and the nightly server check (D-37, D-41) | Fires offline at the right moment, logs one event, and respects the repeat limit. The app and the nightly check pass the same set of test cases. After signing in on a new or reinstalled phone, the last 7 check-ins and the last S2 event are downloaded first. If the nightly check finds a missed S2, staff are alerted and the app shows the message when next opened | M | M1-4, M1-5, M0-8 | Final rule: L-4 |
| M1-7 | SOS: three breathing timers, before and after rating | One tap from every main screen, works offline, respects reduced motion, usable with a screen reader. The user can pick another. Each use logs exercise, duration and any rating | M | M0-4, M1-5 | Rhythms: L-8 |
| M1-8 | Reminders (D-20) | One a day at the chosen time, none after a check-in, still arriving after two weeks away. After a time-zone change they are rescheduled when the app next opens | S | M1-5 | — |
| M1-9 | 14-day trend | Shows the user's own entries with gaps for missed days | S | M1-5 | — |
| M1-10 | First-party analytics events (D-21) | Events are validated against the list. Health-revealing ones are in a restricted table. Check-in duration is included, to test the 10-second target | S | M1-1 | — |
| M1-11 | Test tools: time travel and synthetic people (staging only) | A tester can jump to day 28 or load any check-in history. The code is absent from production builds | M | M1-5 | — |

## M2. Profile and allocate

**Exit:** a new user completes onboarding and sees a recommended plan within 2 seconds of the last answer.

| ID | Item | Done when | Size | After | Waits on |
|---|---|---|---|---|---|
| M2-1 | Questionnaire screens driven by definition files | Exact wording, order and scale. Progress shown. Works one-handed and with a screen reader | M | M0-6, M1-1 | — |
| M2-2 | Save and resume with expiry (D-42) | Closing the app at any point loses nothing, and expired questionnaires restart | S | M2-1 | — |
| M2-3 | Scoring engine with versioned keys | Each questionnaire passes tests for lowest, highest, each item alone, and the worked example. PSS-10 first | M | M0-6 | Real keys: L-2 |
| M2-4 | Alice's own questions: sex, time commitment, perceived fitness | Stored with change history. Sex can be skipped | S | M2-1 | Wording: L-2 |
| M2-5 | S1 and S3 (D-35, D-36, D-38) | Automated tests fire each trigger and check the right screen appears, also when the server can't be reached | M | M2-1, M2-3, M1-4 | Final rule: L-4 |
| M2-6 | Allocation rules used in R1: R01 to R03, R08 to R10, R17, R18, R21 (D-70), R23, and the breathing choice (D-50) | Tests below, at and above every threshold. A sweep proves every score gives one need band and one or two focus areas. Each result stores its inputs and release ID | L | M2-3, M0-6 | First view: L-5 |
| M2-7 | "Your style" and the recommended plan: accept, change, decline (D-54, D-55) | No score, trait or clinical word appears. A "why this plan" text explains it plainly | M | M2-6 | Final text: L-10, L-5 |
| M2-8 | Onboarding assembled end to end | Every synthetic person reaches the expected plan. 95% of allocation results arrive within 2 seconds on staging, with one warm instance as in production | M | M2-2, M2-4, M2-5, M2-7, M1-2 | Q2, Q3 |
| M2-9 | Settings: plan, focus areas, time, reminders, consents | Every recommendation can be changed later (P7) | M | M2-7, M1-8 | — |

## M3. Flexible Plan

**Exit:** a synthetic person lives through 8 weeks of plans, ratings, reassessment and an offer to change.

| ID | Item | Done when | Size | After | Waits on |
|---|---|---|---|---|---|
| M3-1 | Catalogue: activities, plus variants for length and version | Each variant has its own media, transcript and approval status. The server never offers an unapproved one | M | M0-6 | — |
| M3-2 | Media delivery (D-22) | Audio starts within 2 seconds on 4G, plays offline once cached, and can't be published without a transcript | M | M3-1, M0-3 | — |
| M3-3 | Activity player: audio, timer or text, stop control, rating (D-59) | Survives calls, screen lock and headphones being unplugged. Just walk logs minutes, with no target. The exercise disclaimer shows before the first Move activity. Completions and ratings made offline sync later. Stopping is logged and never shown as failure | L | M3-2, M1-5 | Content: L-8. Disclaimer: L-6 |
| M3-4 | Weekly plan generator (D-46 to D-48) | Tested for each focus area at 1, 2 and 3 slots, 15 minutes a day, and a Sunday sign-up: no empty slot, no activity twice in a week, only approved content, and the same inputs give the same plan | L | M2-6, M3-1 | Q1, Q4 |
| M3-5 | Home and week view: complete, skip, swap (D-49) | Every activity can be swapped, and each shows only approved content | M | M3-4, M3-3 | Design: L-9 |
| M3-6 | Journalling on the device: four types (D-23, D-51) | Text never appears in any request. It is missing from a restored cloud backup. The app refuses to open the journal if the database isn't really encrypted. The user can export it | M | M0-5, M2-6 | Prompts: L-8 |
| M3-7 | Learning from ratings (D-47) | A simulated user who dislikes an activity sees it less often, even when it is the only one in its pillar. The tier never changes | S | M3-4, M3-5 | Q4 |
| M3-8 | Reassessment on day 28 and 56, then PSS-10 every 28 days (D-52), and offers to change (D-53) | PSS-10 is never asked twice within 28 days. S3 fires on the second high score. A plan never changes without consent | M | M2-5, M2-6, M1-11 | — |
| M3-9 | Tone variants (D-56) | The right variant shows for each synthetic person. A missing one falls back to neutral. Safety text never varies | M | M2-6 | L-10 |
| M3-10 | Activity history | Lists what the user did, with pillar and date | S | M3-5 | — |

## M4. Launch readiness

**Exit:** both stores approve the build and every sign-off is recorded.

| ID | Item | Done when | Size | After | Waits on |
|---|---|---|---|---|---|
| M4-1 | Retention jobs: 12-month limits, weekly averages, 24-month inactivity with notice | Proven with a controllable clock on real MySQL | M | M0-9, M3-8 | L-6 |
| M4-2 | Data export (D-64) | Complete, asks for a fresh sign-in, and adds journal text on the phone | M | M3-8 | L-6 |
| M4-3 | Restore drill | A restore replays deletions made since the backup, so deleted users stay deleted. No backup is older than 35 days | S | M4-1 | — |
| M4-4 | Staff access: support lookup, safety-event view for the clinical reviewer | Two-factor sign-in and every view logged. Build the reviewer view only once a reviewer is named | M | M1-6 | L-4 |
| M4-5 | Reports: onboarding drop-off by step, time spent per user on questions and activities, check-in rate and duration, completions and ratings per activity | Groups under 10 are hidden | S | M1-10, M3-5 | — |
| M4-6 | Accessibility audit against WCAG 2.2 AA | No open AA failures, checked by people using assistive technology | M | M3-10 | L-9 |
| M4-7 | Threat model and penetration test | No open high-severity findings | M | M3-10 | — |
| M4-8 | Clinical evidence pack | One document per safety release: thresholds, texts, screenshots, passing tests, signature | S | M2-5, M1-6 | L-4 |
| M4-9 | Forced update and support for older app versions | An outdated app is told to update and can still reach signposting | S | M0-8 | — |
| M4-10 | Public web pages: privacy, terms, support, complaints, deletion | Live before store submission, which needs the links | S | M1-3 | L-6 |
| M4-11 | Runbooks and on-call: breach, data request, complaint, emergency access, quarterly access-log review | Each one rehearsed once | S | M0-10 | L-6 |
| M4-12 | Closed beta with invited adults. Beta users are real users | At least 20 people complete 4 weeks, no open high-severity bug, every safety trigger that should have fired did, and onboarding completion is reported. Agree the numbers before starting | M | All of M1 to M3, M4-1, M4-2, M4-4, M4-7, M4-8, M4-10, M4-11 | L-1 to L-10 |
| M4-13 | Store submission: health declarations, privacy labels, UK only, reviewer account that skips onboarding | Approved on both stores | M | All other M4 items | L-1, L-5 |

## Later releases

Kept at outline level on purpose. Break each one down when its content and answers are in sight.

### R1.1 iOS and Android

The API, the scoring, the rules and the content are shared with the web. These items are left:

| ID | Item |
|---|---|
| A-1 | M0-5, the spike on real phones, then the app skeleton (M0-4) and sign-in with the session token in the keychain |
| A-2 | The R1 screens, following the mobile flows |
| A-3 | Offline check-ins and activity records, sent later (the API already accepts late and repeated ones) |
| A-4 | S2 on the device, with the nightly server check, both tested with the same cases (M1-6) |
| A-5 | Reminders (M1-8) and the consent to them, which the web app doesn't ask for (P-06). Whoever gives it must be able to withdraw it on the web too. Journal in an encrypted database (M3-6), recorded audio (M3-2) |
| A-6 | Forced update (M4-9) and store submission (M4-13) |

### R2 Calm Programme

| ID | Item |
|---|---|
| R2-0 | Staged roll-out: stable random 10% of new users, two config releases side by side, safety excluded. Ground rule 6 requires it before Calm changes anyone's allocation |
| R2-1 | Programme engine: ordered sessions, week gates, roll-forward, pause, pace, step down without losing progress. Shared with R3 and R4 |
| R2-2 | Questions Calm needs: willingness to follow a plan, imagery, height and weight |
| R2-3 | Rules R04 to R07, R19, R20 and the rest of R21, plus the early triggers of R12 (D-53) |
| R2-4 | 40 sessions as data, overview screen, logs kept on the device |
| R2-5 | Offer Calm to existing users who qualify. Reassessment inside W4-S1 and W8-S3 when due |

### R3 Add-ons

| ID | Item |
|---|---|
| R3-1 | Life-area ratings, offer and decline (R11), one at a time |
| R3-2 | Four add-ons plus the general one, on the R2-1 engine, with pace (R22) and the closing re-rating |

### R4 Start to Run

| ID | Item |
|---|---|
| R4-1 | Main goal question and version choice (R13) |
| R4-2 | Interval timer with sound cues that works with the screen locked |
| R4-3 | Schedule on the R2-1 engine, with repeat-a-week and rest days |

### R5 Social

| ID | Item |
|---|---|
| R5-1 | Ofcom risk assessment, children's access assessment, community rules, named moderators |
| R5-2 | Groups with nicknames, visible only after confirming |
| R5-3 | Chat with 7-day expiry, reporting, blocking, and a moderation console with an audit log |
| R5-4 | S5 distress rules with clinical sign-off. No chat without them |
| R5-5 | Competitiveness questions, leaderboards (R16), scheduled group meditation |

### Not scheduled

AI features (DECISIONS.md, section 5), wearables, in-person events, and threshold recalibration at about 500 users. The anonymised extract has a deadline: before the first users reach 12 months (D-24).

## Where each spec section is covered

| Spec section | Work items |
|---|---|
| 3 Onboarding | M1-1, M1-2, M2-1 to M2-8 |
| 4.1 Check-in, 4.2 SOS | M1-5 to M1-9 |
| 4.3 Flexible Plan, 4.7 Activities | M3-1 to M3-7, R4 |
| 4.4 Calm Programme | R2 |
| 4.5 Add-ons | R3 |
| 4.6 Step up and down | M2-9, M3-8, R2-1 |
| 4.8 Connect | R5 |
| 5 Allocation | M0-6, M2-6, M2-7, M3-8, R2-3 |
| 6 Measures | L-2, L-3, M2-1 to M2-4, M3-8 |
| 7 Safety | M0-8, M1-4, M1-6, M2-5, M4-8, R5-4 |
| 8 Learning and testing | M3-7, M4-5, R2-0 |
| 9 Data and privacy | M0-9, M1-2, M1-3, M1-10, M4-1 to M4-4, M4-11, L-6 |
| 10 Design, tone, accessibility | L-9, L-10, M3-9, M4-6 |
| 11 Platform and non-functional | M0, M2-8, M4-9 |
| 12 Open items | QUESTIONS.md |
