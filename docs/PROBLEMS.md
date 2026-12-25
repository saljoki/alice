# Problems

What is wrong, risky or unfinished in the build. Started on 24 December 2026 from the reviews of each part.

- Add a problem when it is found. Move it to [Fixed](#fixed) in the same change that fixes it.
- Points the spec leaves open are in [QUESTIONS.md](QUESTIONS.md), our defaults and the errors in the spec itself in [DECISIONS.md](DECISIONS.md), and unbuilt work in [PLAN.md](PLAN.md). This file doesn't repeat them.

**High** must be solved before real people use Alice. **Medium** should be solved before launch. **Low** can wait. Problems marked R2 or R3 only matter once the Calm Programme or the add-ons are switched on.

## Open: ours to fix

| ID | Severity | Problem | Next step |
|---|---|---|---|
| P-06 | Medium | We ask for consent to reminders, but the web app sends none. | Ask only once reminders exist |
| P-07 | Medium | Tested in Chromium only. No Firefox, Safari or real screen reader yet. | Part of the accessibility audit (M4-6) |
| P-08 | Medium | Behind a load balancer, all users could share one sign-in limit if its address isn't trusted. | Check when the infrastructure is built (M0-3) |
| P-09 | Low | The breathing animation reads "in", "hold" and "out" from the label text, so rewording a label could break it. | Send the kind of each phase |
| P-17 | Low, R2 | Tone variants and shorter step lists (T16) aren't built for programme sessions. | Build with R2 |
| P-18 | Medium | Nothing checks our Java libraries for known vulnerabilities. The web libraries had none on 25 December. | Add a scan to CI |
| P-19 | Low | At the start, the web app sends four requests one after the other. On a slow phone that costs about 0.8 seconds. | Answer them in one request |
| P-20 | Low | The base images of the container aren't pinned to an exact version. | Pin them when the deployment is built (M0-3) |
| P-21 | Low | The API sends about a dozen fields that no screen reads, and two requests accept a pace that nobody sends. | Decide with the mobile app, then clean up once |
| P-110 | Low | `status: approved` in the config has no field for who approved it and when, although M0-7 asks for a named sign-off. The release gate checks a name and a date only for evidence and exemptions. | Until then, a comment behind the status |
| P-112 | Medium | The SOS exercises don't show the line "If you feel dizzy or uncomfortable, stop and breathe normally". The same exercises in the weekly plan do. | Show it in SOS too, together with P-56 |
| P-114 | Medium | Two emails ask people to reply if something is wrong, but nothing says that the sender's mailbox must be read by someone. | Name the mailbox in the runbook once the address exists (L-1) |
| P-115 | Low | Two texts in the config are shown nowhere: the greeting after a longer break and the daily reminder. | Use the first one on Home, or take it out. The second waits for reminders (P-06) |
| P-117 | Medium | Someone who stops an activity and switches to "Just walk" doesn't see the note on exercise. Someone who switches to the breathing timer doesn't see the line on feeling dizzy. In the weekly plan, the same activities show them. | Show both after the switch, once Clinical has answered P-56 and P-112 |
| P-118 | Medium | Someone who tries to sign in with a new address and then turns out to be under 18 reads "We haven’t kept anything you entered". But the confirmed email address stays in the database for up to a day. | Delete it at once, or change the sentence (Legal 7) |
| P-119 | Low | The draft privacy notice doesn't mention the time zone, or the uses of SOS with the stress before and after. Alice stores both. | Add them when the lawyer has seen the notice |
| P-22 | Low, R2 | A programme session that is finished without a connection is lost if the page is closed. Activities of the weekly plan are kept and sent later. | Use the same way |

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
| P-38 | Medium | The help text opens with "It sounds like things are hard right now", also for someone who only looks at the help screen. | Clinical | As in the spec, except for one dash |
| P-39 | Medium | The under-18 screen shows the adult help list. Services for young people, such as Childline, aren't on it. | Clinical | Adult list |
| P-40 | Medium | The web check-in needs a connection. The spec wants it to work offline. | Kevin | Offline comes with mobile (A-3). A check-in that fails to save is kept while the app stays open |
| P-41 | Low | "After 3 completions" in D-47 can be read two ways. We wait for 3 completions that have a check-in on that day and the next. | Science | As described |
| P-44 | Medium | People with higher trait anxiety should get shorter, eyes-open versions of "sitting practices" (R21). We only do that for the breathing meditation. Loving-kindness is done sitting too, and has no eyes-open version. | Clinical | Up to 20 minutes, eyes closed if they like |
| P-45 | Medium | The help card on Home stays as long as the last 7 check-ins meet S2, even if they are weeks old. | Clinical | As described |
| P-46 | Low | If a Yes to the safety question can't be sent, help appears at once, but nothing is on record until the user answers again. D-41 speaks against keeping the answer in the browser. | Clinical | Not recorded |
| P-47 | Low | Someone who misses the whole week 8 window (days 56 to 83) only gets the monthly stress questions after that, so their focus area is never checked again. | Science | As described |
| P-48 | Low | An activity that was planned but never done counts as tried (D-47), so it no longer gets the priority of a new one. | Science | As described |
| P-49 | Low | Until they are sent or the user signs out, the browser keeps finished activities and records of help and SOS, with the internal account number. While someone is joining, it also keeps the email address. | Legal | To be named in the privacy notice |
| P-55 | Low | If the answer to the check-in that sets off S2 gets lost, the user sees the help card, but not the full screen, for up to 7 days. The record says it was shown. | Clinical | As described |
| P-56 | Low | The box breathing in SOS doesn't say that a hold can be skipped. The same exercise in the weekly plan does. | Clinical | Not shown |
| P-111 | Medium | When the text of a consent changes, people who agreed to the earlier version aren't asked again. The draft terms promise that they are, if the change matters. | Legal | They carry on |
| P-113 | Medium | After a Yes to the safety question, the help screen opens once, and nothing stays on Home. After a high questionnaire score, a help card stays there for 28 days. | Clinical | No card |
| P-116 | Low | The data export names results such as "Anxiety" and "Neuroticism". The spec wants no diagnostic wording in exports either (principle P4), but the export has to say what we store (D-64). | Legal, science | As described |
| P-42 | Medium, R2 | The programme sheet puts the week 4 and week 8 questionnaires inside two sessions, but they only become due on days 28 and 56, after someone on schedule has passed those sessions. | Science | Home asks them when they are due |
| P-53 | Medium, R2 | Some programme sessions are shorter or longer than in the sheet, because the activities have other lengths. W4-S1 takes 5 minutes instead of 15 to 20. For people with 15 minutes a day, some sessions in weeks 1, 3 and 6 take about 20. | Science | Shown with their true length |
| P-54 | Low, R2 | Loving-kindness has no version with pictures in the mind, so people with vivid imagery get the same as everyone else. | Science | One version |
| P-43 | Medium, R3 | Some of the advice services named in the sheet may not cover Scotland or Northern Ireland. | Content owner | As in the sheet, not checked |

## Accepted

| ID | Problem | Why |
|---|---|---|
| P-50 | Someone who knows an email address can use up its sign-in codes and block that person for a while. | Comes with any limit on codes. The block ends by itself |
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
| P-01 | Everything | The web app had never run on the real backend. | 57 journeys now do, some over 84 days |
| P-02, P-03 | Release | The release gate stopped R1 because of drafts that only the switched-off programmes use, and didn't notice missing evidence. | It looks at what the release offers. Evidence is required, or an exemption with a name and a date |
| P-04 | Privacy | A sign-up that broke off left an account that nobody could reach or delete. | Deleted after a day |
| P-05 | Privacy | During onboarding, two screens had no link to the consent settings. | Added |
| P-10 | Config | Values that exist in two files could drift apart. | Tests compare them |
| P-11 | Privacy | The data export lacked several fields and gave days as midnight in UTC. | Completed. A test fails for every new column until it is exported or left out for a reason |
| P-12, P-51 | Safety | A request repeated after midnight recorded a safety event twice, and the help screen wasn't shown again. | A repeated answer stays one event and shows the screen again |
| P-13 | Robustness | An impossible date, an upload or a consent without a type gave a server error. | Handled. Thousands of random requests found no other |
| P-14 | Weekly plan | The total number of sessions wasn't shown. | "6 activities since you started" |
| P-15, P-16 | Calm Programme | A change of days didn't reach a running programme. People who had joined before the switch were never asked the questions it needs. | Both fixed. Finished sessions also appear in the history |
| P-82 | Security | Every signed-in answer replaced the token that protects saves, so a save sent at the same moment was refused at random. In one run, 5 of 12 presses of the help button were lost. | The token stays the same during a session |
| P-83 | Security | After signing out, a token left in the browser from joining could open the account again. | Signing out deletes it |
| P-84 | Security | Emails with sign-in codes could have been sent unencrypted. | Encryption is required, otherwise the email isn't sent |
| P-85 | Security | After losing a phone, the only way to end its session was to change the email address. | "Sign out on all devices" in the account settings |
| P-86 | Check-in | With Alice open in two windows, a change in one put the other feeling back to its old value. A check-in that failed to save was lost on leaving the page, and a page left open past midnight refused the new one. | All three fixed |
| P-87 | Plan offer | Someone who declined the offer of week 4 a few days late never got another one. | Weeks 4 and 8 always lead to an offer if the result differs, as the sheet says |
| P-88 | Weekly plan | People with low Openness didn't get brief journalling recommended, as the sheet says. Found by comparing 24,344 decisions with a second implementation. | Corrected. No other difference is left |
| P-89 | Calm Programme | The check for changed stress (R12) could miss a change of exactly two points. | Corrected |
| P-90 | Usage events | Two devices sending events at once could cause a server error, and events of some add-on sessions were refused. | Both fixed |
| P-91 | Speed | The web app was sent uncompressed and in one piece, about 600 kB. | About 210 kB. On a slow phone, the first picture appears after 2.4 instead of 3.6 seconds |
| P-92 | Release | A failed production start didn't say why. | The log names the missing setting or the drafts |
| P-93 | Licences | The instruction of the activity question was close to the licensed wording. | Replaced by our own |
| P-94 | Check-in | After two failed saves in a row, "Try again" sent the older answer and called it saved. The check-in feeds S2. | The newest answer is always the one that is sent |
| P-95 | Safety | A late answer from the server could open the help screen over a journal that was being written, and the words were gone. A session that ended had the same effect. | Help opens over the current screen, and the journal asks before it closes |
| P-96 | Safety | Records of the help button and SOS were dropped when the session had ended or a token was out of date. | Kept, and sent when the same person signs in again |
| P-97 | Weekly plan | An activity finished without a connection was lost if the page was closed. One that was swapped in another window was recorded under the wrong name. | Kept in the browser and filed under its own day and name |
| P-98 | Speed | Without a connection, opening a screen for the first time replaced the whole app with an error page, without SOS and help. | Only that screen shows the error. The rest keeps working |
| P-99 | Security | "Sign out on all devices" looked successful even if the session had already ended and nothing was signed out. | The user is asked to sign in and try again |
| P-100 | Safety | A second Yes to the safety question days later wasn't recorded if saving the first one had failed halfway. | Each day with a Yes is recorded |
| P-101 | Calm Programme | Two changes at the same moment could bring back a programme the user had just left. | They wait for each other |
| P-102 | Upkeep | Start to Run was half built, and several rules, texts and helpers existed twice. | Removed or merged |
| P-103 | Accessibility | After the app had restarted itself because of a new release, the focus stayed at the top, so a screen reader didn't say which screen had opened. | Focus moves to the heading, as after any change of screen |
| P-104 | Operations | A deletion job without its folder stopped without saying why, although the runbook quotes a message. | The log names the missing setting |
| P-105 | Tests | On a slow machine, the journeys on the real backend could press the button of the previous screen once more and then fail. | The tests go by what is on the screen, not by the address |
