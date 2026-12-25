# Decisions and working defaults

Based on Technical Specification v0.1 ([`Alice_TechSpecs.docx`](spec/Alice_TechSpecs.docx)) and its companion spreadsheet ([`Alice_MegaMega.xlsx`](spec/Alice_MegaMega.xlsx)), reviewed 24 December 2026. The rule, activity and trigger IDs used here come from those two files. [PLAN.md](PLAN.md#ids) has a short key.
The work items are in the same plan. Questions that need someone else's answer are in [QUESTIONS.md](QUESTIONS.md).

A **default** is what we build unless someone objects. It fills a point the spec leaves open or states two ways. "Confirm" names who must agree, and by when it matters. **Science** means Eva Feredoes, the author of the spec.

Release names: **R1** is the first public release. R2 to R5 follow it (see PLAN.md).

## 1. Decided

| ID | Decision | Consequence |
|---|---|---|
| D-01 | R1 has no groups, chat, leaderboards or S5 distress detection. | Removes the likely Online Safety Act duties, moderation and S5 from the R1 critical path. It also empties the Connect pillar (D-44). |
| D-02 | R1 is Core plus the Flexible Plan. Then Calm Programme, add-ons, Start to Run, social. | R1 needs 12 activities and 3 SOS exercises instead of the full catalogue. Need level no longer changes anyone's plan (D-45). |
| D-03 | Work items live as Markdown in this repo. | |
| D-04 | **The backend and the web app come first. Mobile follows once Kevin has the flows and screens.** Decided on 24 December 2026. | Replaces D-11. The web app now carries the full R1 flow, except reminders. The device spike (M0-5) moves to the start of the mobile work. |

## 2. Architecture

The backend and the web app are built on these choices. Only D-13 has been agreed explicitly. D-10 is still open: a spike decides it before any mobile code is written.

| ID | Default | Why | Rejected |
|---|---|---|---|
| D-10 | **Mobile client: React Native with Expo, in TypeScript.** One codebase for iOS and Android. It reuses the web app's API client and logic, which contain no browser code. Provisional: the device spike (M0-5) confirms or drops it. | The product is mobile first, with web wanted later. This route renders real HTML on the web, so standard screen readers work. | **Flutter:** good for mobile only. On the web it draws to a canvas and [accessibility is off by default](https://docs.flutter.dev/ui/accessibility/web-accessibility), which is awkward against the WCAG 2.2 AA requirement. It becomes the better choice only if web is dropped. **Two native apps:** double the work. |
| D-11 | *Replaced by D-04 and D-29.* It had the web app as a companion released after the mobile R1. | | |
| D-12 | **No AI in R1.** See section 5. | The spec contains no AI. Every plan choice is a fixed rule. | |
| D-13 | **Backend: one Spring Boot 4.2 application on Java 25, MySQL 8.4, Flyway.** Modules with boundaries enforced by ArchUnit. Java confirmed on 24 December 2026. | The work is fixed rules, scoring, consent, deletion deadlines and an audit trail on health data, so correctness and long life matter more than speed. Java checks types throughout, has mature transactions, migrations and security, and is the stack the owner knows best. The load is small, so performance doesn't decide it. | **TypeScript:** a close second. It would share one language with the app, but types aren't checked at run time and less of the framework is ready-made. Reconsider only if app developers will maintain the backend, and only before M1. **Python:** the weakest fit for a long-lived rules system. If we ever train our own models, use it for a separate job on anonymised data. **Microservices, Kafka, Redis:** nothing in the spec needs them. |
| D-14 | **Cloud Run and Cloud Run jobs in London (`europe-west2`), not GKE.** Production keeps at least one warm instance. | One stateless service and a few nightly jobs don't justify running a cluster. The same container moves to GKE later. A cold Spring Boot start would break the 2-second allocation limit. | GKE is equally defensible where a cluster is already being run. |
| D-15 | **One Cloud SQL instance, two schemas (`identity`, `service`), two database users with no shared grants.** | Meets "stored separately, linked by an internal ID" at the lowest cost. Identity is a few small tables. **Watch out:** on MySQL 8.0 and later, Cloud SQL gives a new password-based user the `cloudsqlsuperuser` role unless other roles are named, and that role can read both schemas ([Google's documentation](https://docs.cloud.google.com/sql/docs/mysql/users)). Create both users without it. | Two instances: stronger isolation. Switch before launch if the DPIA asks for it. |
| D-16 | **Rule logic is Java. Thresholds, mappings, catalogue, copy and safety values are versioned YAML shipped with the backend.** One release ID covers everything, and every decision stores it. | 23 rules in several different shapes. A general rule interpreter would be a small language to design, test and explain. A backend deploy needs no app release, which is what the spec asks for. | A JSON rule tree, Drools. **Confirm with science:** the spec says "all rules are data", and a changed rule *shape* would need a developer. |
| D-17 | **The repo replaces the spreadsheet as the source of values.** What the reviewers read is generated from it ([sign-off](sign-off/README.md), M0-6). | The cells are prose ("CAL-03/04/05", "~30 per session; 3×/week") and can't be imported reliably. Git gives history, review and rollback. | Spreadsheet importer, CMS. |
| D-18 | **Safety is a separate module with its own config.** S1 and S4 show help from content built into the client. S3 runs on the server. S2 also runs on the server while the web app is the only client, and moves onto the device with mobile. No enabled flag, hard bounds on load, and a last-known-good copy inside the app. | On mobile, S2 must work offline. From then on, a nightly server check reports any check-ins that met S2 without an event. | Firing S2 from both places. The nightly check still repeats the rule in Java, so one shared set of test cases must run against both versions. |
| D-19 | **Sign-in by one-time code sent by email. Sessions live on the server**, as a random token stored only as a hash. The browser holds it in a cookie that scripts can't read. | No passwords to reset or leak. A session ends the moment consent is withdrawn or deletion is requested. Mobile can send the same token from the keychain. Apple and Google sign-in can be added later. | **JWT with refresh tokens:** can't be revoked at once, and one application has no use for tokens that verify without a database. **Firebase Auth:** UK or EEA data location not confirmed. |
| D-20 | **Reminders are local notifications. No push service in R1.** About 50 single-day reminders are scheduled ahead and refilled when the app opens. | Works offline and sends nothing to a third party. iOS keeps at most 64 pending. | Server push. |
| D-21 | **First-party analytics only**, stored in a restricted table. | Several events reveal health, for example tier and safety triggers. | Third-party SDKs. |
| D-22 | **Audio in a London storage bucket**, short-lived signed URLs, cached on the device. Breathing exercises are animated timers, not recordings. | SOS doesn't have to wait for audio production. | Streaming vendor. |
| D-23 | **All free text a user writes stays on the phone**, in an encrypted database excluded from iCloud and Android backup. The user can export it. **On the web it isn't stored at all:** the user can copy or download it before leaving the page. | The spec only names journal text, but logs and worry lists are the same kind of data. | End-to-end encrypted sync. |
| D-24 | **No experiments, anonymised extract or wearables in R1.** Staged roll-out comes first in R2 (R2-0). | Nothing uses wearable data. An extract that honours the 10-person rule needs far more users. **Two consequences:** Ground rule 6 requires a test portion before content or rule changes, so both are frozen after launch until R2-0 exists, apart from safety fixes and corrections. And the extract must exist before the first users reach 12 months, because raw answers are deleted then. | |
| D-25 | **Email: one transactional provider** with UK or EEA processing, sending from our own domain. Choose before M1-1. | Sign-in codes, inactivity notices and deletion receipts all depend on it. It goes on the processor list (L-6). | |
| D-26 | **Crash reporting: one tool with EEA hosting or self-hosted.** Answers and user text are stripped on the device. | The one exception to D-21. Also goes on the processor list. | |
| D-27 | **Database access: plain SQL through Spring's `JdbcClient`, no Hibernate.** | Most writes are appends, or repeated syncs from the offline queue that must not create duplicates. Both are one SQL statement. Two schemas would also mean two Hibernate set-ups. | Hibernate: worth it for rich, editable object graphs, which R1 doesn't have. Cheap to reverse until M1-1. |
| D-28 | **Java base package `app.alice`.** | The publishing company is unknown (Q11), so the name avoids it. The app's store ID is different: it can't change after the first release, so it waits for Q11. | |
| D-29 | **Web app: React and TypeScript, built with Vite, in `web/`.** The Spring Boot application serves the finished files, so app and API share one address. | One thing to deploy, no cross-origin set-up, and the strictest cookie settings work. Real HTML gives the best start for WCAG 2.2 AA. | **Next.js:** a second server to run, and nothing here needs server rendering. **Expo for web:** ties the web app to the mobile framework before the spike has confirmed it. |

## 3. Behaviour defaults for R1

### Onboarding, consent and safety

| ID | Topic | Default | Confirm |
|---|---|---|---|
| D-30 | 18+ check | Current year minus birth year: 17 or less, block. 19 or more, pass. Exactly 18, ask "Have you already turned 18?". Store the year only. On a block, send nothing about it to the server and show help resources. Whoever tried to sign in first has confirmed an address by then. It is deleted at once (P-118). An account that exists is never deleted because of a year that someone enters. | Legal, before launch |
| D-31 | Account creation | The spec has no sign-up step. Consent and birth year are held on the device. The account is created right after the age check passes. | |
| D-32 | Consent | Append-only ledger: service, health data, reminders. Health data is its own unticked box. The web app doesn't ask about reminders, because only the mobile app will send any (P-06). Each entry stores type, wording version, channel and time. | Legal, before launch |
| D-33 | Withdrawing service or health consent | Warn, offer an export, stop processing at once, and lock the app to signposting and a re-consent button. Say so by email (P-143). Delete after 30 days. | Legal, before launch |
| D-34 | Research consent | Not shown in R1, because nothing uses it. Departs from spec section 9.1. | Legal |
| D-35 | Yes to the safety question (S1) | Signposting screen with a Continue button, then normal allocation. The spec text says this; its diagram shows a dead end. | Clinical, before launch |
| D-36 | Position of the safety question | Kept last, as specified, but configurable. **We recommend moving it earlier:** anyone who drops out during the questionnaires is never asked. | Clinical, before launch |
| D-37 | S2, sustained high distress | Looks at the last 7 completed check-ins, whatever their age. Fires when 5 are 9 or more, so it can fire from the 5th check-in. Full message the first time, then at most every 7 days while it stays true. A help card stays on Home in between. | Clinical, before launch |
| D-38 | S3, high scores | STICSA-Trait 43 or more: fires when that questionnaire is submitted. PSS-10 27 or more: needs the last two completed scores, so it can't fire at onboarding. If the server can't be reached, show the help card anyway. | Clinical: is no reaction to a single very high PSS-10 acceptable? |
| D-39 | Help control (S4) | On every screen, including consent, questionnaires, player and the under-18 block. Works offline. | |
| D-40 | Help resources | One UK list that needs no location: 999, Samaritans, Shout, NHS 111 (England, Scotland, Wales) and Lifeline 0808 808 8000 (Northern Ireland). Every number is called before launch. | Clinical, before launch |
| D-41 | Safety records | `safety_event` is the only record of any trigger. A Yes creates an event. A No stores only that the question was answered. | Legal |
| D-42 | Questionnaires | Every item is required and nothing is estimated. A half-finished questionnaire resumes within 24 hours, otherwise it restarts. If onboarding takes more than 7 days, STICSA-State and the safety question are asked again. PSS-10 is reused until it is 28 days old. | Science |

### Allocation and the Flexible Plan

| ID | Topic | Default | Confirm |
|---|---|---|---|
| D-43 | Questions we leave out of R1 | Imagery (16), competitiveness (12), life areas (5), height and weight (2), preferences (M14) and the main goal. Each one is asked when a feature needs it. **This departs from the spec** (section 3 step 3, section 5.1, and section 12, which accepts the full length). The cost in R1 is small: everyone gets the phrase-based loving-kindness meditation, competitive wording is off, and life areas don't steer the plan, for which the spec gives no rule anyway. Sex stays, but can be skipped: only cohort analysis uses it, so the DPIA must justify it. | Q2, Q3, science. Needs an explicit yes before M2-8 |
| D-44 | Thin focus areas | Move has only Just walk (MOV-05) and walking meditation (CAL-06). Connect has only loving-kindness (CAL-02), plus gratitude journalling (CAL-09) for low Positive Relations. No R1 activity involves another person. | Q1, Q2 |
| D-45 | People with elevated need | They get the Flexible Plan like everyone else, and signposting still applies. Their need band is stored but changes nothing until Calm launches, when Calm is offered to those who fit. | Clinical and science, before launch |
| D-46 | Weekly plan | Slots = the smaller of 3 and days per week, filled in this order. **Move:** Move, Calm, Move. **Connect:** Connect, Calm, Just walk. **Move and Connect:** Move, Connect, Calm, alternating the two when there is one slot. **Calm:** Calm, Just walk, Calm. CAL-06 counts as Move or Calm. Eligible activities follow the catalogue's "Recommended for" column, with one breathing type (D-50) and one journalling type (D-51). No activity twice in a week. Avoid last week's activities unless the pillar has nothing else. New plan on Monday, and undone items don't carry over. The first plan starts when it is accepted, and runs an extra week if fewer than 4 days are left before Monday. | Q4, science |
| D-47 | Learning from ratings | No randomness: the same inputs give the same plan. Activities the user hasn't tried come first. After that, the highest score wins, and ties go to the least recently used. Score = the average of all ratings (1 to 5) plus two starting ratings of 3, or 3.5 if the catalogue recommends the activity for this user. After 3 completions, subtract the mean change in stress from that day to the next, limited to ±0.5. Below 2.5 the activity drops out and Calm fills the slot. The user can still swap it back in. The tier never changes. | Q4, science |
| D-48 | Time per day (R23) | Under 20 minutes: the shortest version. Otherwise the longest version that fits. Always show the true length. Every R1 activity has a version of 15 minutes or less, so nothing is blocked. | |
| D-49 | Swap | Same pillar first. Any pillar when fewer than two options remain. | |
| D-50 | Breathing and SOS choice | First match wins: anxiety over the threshold gives box breathing, fitness 3 or less gives resonance, otherwise cyclic sighing. Before a profile exists, cyclic sighing. The user can always pick another. Ratings are logged, but choosing by past effectiveness (spec 4.2) comes later. | Science |
| D-51 | Journalling type (R17) | Count conditions met. Expressive scores 2 only if both its conditions hold. Conscientiousness only breaks a tie for "best possible self". Any other tie: the user chooses. None: brief prompted. | Science |
| D-52 | Reassessment | One clock for everyone, starting at the first PSS-10. **Day 28:** PSS-10, STICSA-State, Milton, loneliness and perceived fitness (36 questions). **Day 56:** the same plus Ryff (78 questions). Then PSS-10 alone every 28 days. Personality and STICSA-Trait are never repeated. Shown as a task on Home. | Science |
| D-53 | Re-allocation (R12) | In R1 only the focus area can change, so it is re-checked on day 28 and day 56. Show an offer only if the result differs from the plan the user has. A declined offer may come again in week 8. The two early triggers (PSS-10 and daily stress) move to R2: in R1 there is nothing they could change. They wait until 28 days after a declined offer. | Science |
| D-54 | Declining the plan | The user keeps Core only, and Home shows "Choose a plan". | |
| D-55 | "Your style" | Up to three approved lines: structure, focus area, social style. One neutral line if none match. Need and anxiety never produce a line. | Q9 |
| D-56 | Tone rules | Each text varies on one dimension at most, with a neutral fallback. All 11 dimensions combined would be about 472,000 profiles. "No urgency" and "don't assume friends or family" apply everywhere. Audio and safety text never vary. In R1, T10, T11 and T23 are off, everyone gets T12, and no text mentions a group. | Science and design |
| D-57 | Streaks | None in R1. Show "2 of 3 this week" and total sessions. | Design |
| D-58 | History | A list of past activities and a 14-day chart of the user's own stress and mood entries. No scores. | |
| D-59 | Stop control in the player | Pauses, then offers a switch to Just walk or a breathing timer (both work with eyes open), ending the session, or more help. | Clinical |
| D-70 | Higher trait anxiety (R21) | STICSA-Trait 40 or more gets the shorter version of the breathing meditation by default, recorded so that it works with eyes open. | Clinical |

### Check-in, data and operations

| ID | Topic | Default | Confirm |
|---|---|---|---|
| D-60 | Check-in | One per local calendar day, editable until midnight. No back-filling. A slider has no value until touched. "2 taps from the notification" becomes: the tap opens the check-in, one touch per slider, then it saves itself. | |
| D-61 | Missed days | Worked out when read, never stored or sent. A late sync would make a stored "missed" row wrong. So `checkin_missed` isn't an event, and reports calculate it. | |
| D-62 | Lawful basis | The two sheets disagree on at least ten fields. Follow the Data Management sheet: contract for account data, explicit consent for anything health-related. | Legal, before launch |
| D-63 | After account deletion | Delete everything within 30 days, including safety events. Keep only proof of consent and a deletion marker. The proposed 3-year retention of safety events has no confirmed basis. | Legal, before launch |
| D-64 | Data export | Complete: answers, scores, plans, check-ins and safety events, with plain explanations. "Never show scores" applies to app screens, not to a person's right to their own data. | Legal, before launch |
| D-65 | Audit trail | Each allocation and safety event stores its own snapshot of the inputs and the release ID, because raw answers are deleted after 12 months. | |
| D-66 | Fields missing from the Data Dictionary | Add with purpose, basis and retention in the same change that introduces them: account status, time zone, reminder time, plan and slot progress, SOS ratings and duration, minutes walked, tone profile, and for 12 months the answers from "About you" that were replaced (P-161). | Legal reviews the final sheet |
| D-67 | Config changes for existing users | Safety values, help resources, text and approvals reach everyone at once. Allocation rules reach new users at once, and existing users at their next reassessment. | |
| D-68 | Sizing | 10,000 registered users, 99.5% monthly availability, restore within 4 hours. Safety works with the backend down. | Q12 |
| D-71 | Built but switched off | The Calm Programme and the add-ons are built with the backend and stay off in `config/release.yaml`. While they are off, their questions aren't asked and nobody is offered them, and the privacy notice leaves out what they would store. Add it before switching them on: height and weight, willingness, programme sessions, life areas. | Science and clinical, before switching on |
| D-72 | Licensed questionnaire texts | The repo holds item numbers, scoring and a short topic label in our own words, never the wording. The real texts come from a private file at start-up. Without it the app shows the labels and marks them as draft. Only Mini-IPIP is in the public domain. | L-3 |
| D-73 | Draft content | Activity scripts, tone texts and consent texts are our own first drafts, marked `status: draft`. The application refuses to start while the release uses any draft, unless a setting for local and test use allows it. | Q8, Q9, Q10 |
| D-69 | Price | Free, with no billing code. Check-in, SOS and signposting always stay free. | Q5 |

## 4. Defaults for later releases

Recorded now so the findings aren't lost. Revisit each one before its release starts.

| Release | Topic | Default |
|---|---|---|
| R2 Calm | Session unlock | Only core sessions gate progress. The next week opens when the 3 cores are done and 7 days have passed. Missed cores extend the programme beyond 8 weeks. |
| R2 Calm | Pace: R07 and R23 disagree | Take the lower number of sessions. The user can still choose 3 to 5 in any week. |
| R2 Calm | Week 4 | A user who improves would be told to leave halfway. Keep the offer, but preselect "finish the programme". Science to confirm. |
| R2 Calm | Week 8 | A re-run can recommend Calm again, while the programme sheet says to continue on the Flexible Plan. Follow the sheet, with "repeat" as the second option. |
| R2 Calm | Group meditation | Solo version in W2-S2, W6-S4 and W8-S5 until groups exist. |
| R2 Calm | Imagery score (VVIQ) | The author's original scale runs from 1 = perfectly clear to 5 = no image. The ≤32 cut-off needs the reverse. We therefore show 5 as the clearest image, so the plain sum works. With the original labels, people with no imagery would get the imagery exercises. |
| R2 Calm | BMI | Used by R13 and R20 only. The Data Dictionary lists only R13. |
| R3 Add-ons | Body scan and health worries | The add-on excludes body scan, which is a core Calm session. Use sounds meditation (CAL-18) instead. Clinical to confirm. |
| R3 Add-ons | Gentler pace | Work it out for every user. R07 covers Calm users only. |
| R4 Start to Run | Weekly plan | An enrolled programme of 3 runs plus 1 focus-area activity, not part of the weekly draw. Needs at least 3 days a week and 30 minutes a day. |
| R4 Start to Run | Tracking | Interval timer and self-reported completion. No GPS. |
| R5 Social | Gate | Ofcom risk assessment and children's access assessment, clinically approved S5 rules, user blocking and named human moderators, all before chat opens. |
| R5 Social | Privacy | Nickname only. Nobody is visible in a group or on a leaderboard until they confirm. |

## 5. Where AI could fit

The spec has none, so this is a recommendation. In suggested order:

1. **Drafting content internally.** Tone variants, scripts and transcripts, always approved by a person. No user data involved. Can start now.
2. **Better activity suggestions.** Replace the D-47 formula with a learned ranking within a pillar, once there is enough data to beat it.
3. **Distress detection in chat (R5).** Only as an addition to the approved word rules, and only after clinical validation.
4. **A conversational coach.** Last. It carries the most safety and medical-device risk, sends health data to a model provider, and Ground rule 1 requires evidence for it.

Whatever comes, AI never decides a safety trigger, a score or a tier, and never runs without its own consent and a check on where data is processed. R1 needs no AI-specific code. The pieces AI would need are already there for other reasons: the decision log, activity ratings, approval status on content, and one backend that all calls pass through.

## 6. Corrections to make in the spec

- The journey diagram stops at signposting. The text continues to allocation.
- Section 4.8 says groups arrive "at launch". Sections 2 and 10.3 leave them out.
- Section 6 says item texts and scoring keys are in the Measures tab. No item texts are there, and only PSS-10 lists its reversed items.
- Section 7 makes clinical sign-off mandatory. Section 12 says "if possible".
- R05, R06, R10, R11 and R23 have no evidence ID, although principle P1 requires one.
- Evidence entries E14, E15 and E21 point at the wrong Connect activities. E12, E14 and E20 don't list MOV-05 and CAL-11, which cite them.
- Several measures have no evidence entry: daily stress, mood, the safety question, perceived fitness, age, sex and time.
- R21 names "sitting practices", which includes the R1 breathing meditation.
- `safety_event` allows S1 to S4. S5 is missing.
- The Analytics Events notes say "user_id and timestamp only" next to events that carry more.
- Section 12 and the Open Issues tab list different items. Keep only the tab.
- Medical device status, the Online Safety Act and a data protection complaints process are missing from the open items.
- The spec doesn't list Ryff's reversed items. The key most often copied online has 20 of them and misses item 8, which would shift Environmental Mastery by up to 5 points, enough to cross the thresholds of T16 and T17. We reverse 21. Science should confirm this on the form that Professor Ryff supplies.
- The spec calls STICSA a free equivalent. We found no permission for commercial use, and the authors hold the copyright.
- The spec gives the imagery score (VVIQ) no direction. Its source counts the other way round (see section 4).
- R04 explains 15 of 20 as an average answer of "agree". That would be 16. We keep 15.
- "6 or more is lonely" and "0 to 1 active days is low" are presented as part of the scales. The first is a research convention and we found no source for the second.
- The competitiveness scale (MCOI) runs from 1 to 6. "Top third" therefore means 13 or more of 18 per subscale. We couldn't confirm the published order of its items.
