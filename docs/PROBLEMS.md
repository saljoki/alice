# Problems

What is wrong, risky or unfinished in the build. Started on 24 December 2026 from the reviews of each part.

- Add a problem when it is found. Move it to [Fixed](#fixed) in the same change that fixes it.
- Points the spec leaves open are in [QUESTIONS.md](QUESTIONS.md), our defaults and the errors in the spec itself in [DECISIONS.md](DECISIONS.md), and unbuilt work in [PLAN.md](PLAN.md). This file doesn't repeat them.

**High** must be solved before real people use Alice. **Medium** should be solved before launch. **Low** can wait. Problems marked R2 or R3 only matter once the Calm Programme or the add-ons are switched on.

## Open: ours to fix

| ID | Severity | Problem | Next step |
|---|---|---|---|
| P-07 | Medium | Never tried with a screen reader, or on a real iPhone, iPad or Mac. The tests now also run in WebKit, the engine of Safari, and those with the simulated API in Firefox, but on Linux. That says nothing about VoiceOver, the on-screen keyboard, sound, or Alice on the home screen. | Part of the accessibility audit (M4-6) |
| P-08 | Medium | Behind a load balancer, all users could share one sign-in limit if its address isn't trusted. | Check when the infrastructure is built (M0-3) |
| P-17 | Low, R2 | Tone variants and shorter step lists (T16) aren't built for programme sessions. | Build with R2 |
| P-20 | Low | The base images of the container aren't pinned to an exact version. | Pin them when the deployment is built (M0-3) |
| P-21 | Low | The API sends about a dozen fields that no screen reads, and two requests accept a pace that nobody sends. | Decide with the mobile app, then clean up once |
| P-114 | Medium | Two emails ask people to reply if something is wrong, but nobody is named to read the replies. A reply can be the only sign that someone took over an account (TM-02) or forced its owner to delete it (TM-04). | Name the mailbox and its reader in the runbook once the address exists (L-1, Q10). How long replies are kept is Legal 10 in the [sign-off](sign-off/legal.md) |
| P-115 | Low | Two texts in the config are shown nowhere: the greeting after a longer break and the daily reminder. | Use the first one on Home, or take it out. The second waits for reminders in the mobile app (A-5) |
| P-117 | Medium | Someone who stops an activity and switches to "Just walk" doesn't see the note on exercise. Someone who switches to the breathing timer doesn't see the line on feeling dizzy. In the weekly plan, the same activities show them. | Show both after the switch, once Clinical has answered P-56 |
| P-22 | Low, R2 | A programme session that is finished without a connection is lost if the page is closed. Activities of the weekly plan are kept and sent later. | Use the same way |
| P-122 | Low | The check for known vulnerabilities covers the libraries we ship and all npm packages. It leaves out Java libraries that only the tests or the build use, and the operating system and Java itself in the container. | Scan the image when the deployment is built (M0-3) |
| P-146 | Medium | Whoever can read someone's email can sign in as them, and the person can't see it. Alice shows no list of signed-in devices, and the runbook has no steps for an account that someone else took over. | List the devices with the day of last use, send an email when a new one signs in, and add the steps to the runbook. An app lock comes with mobile |
| P-147 | Medium | On a shared computer, closing the browser doesn't sign anyone out. The next person can open Alice for up to 30 days. | Offer "This is a shared device" when signing in: signed out when the browser closes, and after an hour without use |
| P-148 | Medium | Limits on sign-in codes count per mailbox and per network, never in total. Someone with many networks could try many addresses, and no alarm would go off. The limit also shows whether someone asked for a code for an address in the last 15 minutes. | Count all codes and wrong tries, raise an alarm (M0-10), and count larger IPv6 blocks too. Answer the same when the limit for an address is reached, once the page explains that a code may not come |
| P-110, P-149 | Medium | An approval isn't tied to what was approved, or to who approved it. Once a status is `approved`, a text, threshold or help number under it can change and still counts. Who and when stand only in a comment, although M0-7 asks for a named sign-off. Evidence entries and exemptions have fields for both. | Record name, date and a checksum per file, and have the release gate compare them. Until then, a comment behind the status, and a review for changes to `config/` |
| P-152 | Low | Three emails tell people what happened to their account: a requested deletion, a withdrawn consent and a new address. Each is tried once. If the mail server is down at that moment, the email never comes, and only an error in the log shows it, without naming the account. | Keep them until they have been sent, or at least raise an alarm (M0-10) |
| P-153 | Low | An activity that was finished but not sent yet is lost if the same person changes the focus areas first, in another window or on another device. Its place in the week is then gone, the backend answers "not found", and the browser forgets the record. | Keep it in the history without a place in the week. The backend then has to tell a place that is gone from one that never existed |

## Open: someone else has to decide

| ID | Severity | Problem | Who | Until then |
|---|---|---|---|---|
| P-30 | High | No permission is confirmed for the wording of PSS-10, STICSA, Ryff, VVIQ, the activity question or the loneliness questions (L-3, Q7). | Science | The app shows short topic labels, marked as draft wording |
| P-31 | High | While the repository is public, anyone can read and copy the spec, the plan and these documents. | Repository owner | Make it private again once CI is no longer needed |
| P-32 | High | Company name, address and support email are missing from the public pages (Q11). The privacy notice, terms and disclaimer are drafts. | Kevin, legal | Highlighted placeholders |
| P-33 | High | The scoring keys were checked through search results, because the pages the spec links to are blocked in the build environment. | Science | Used as found. The weak spots are in DECISIONS.md, section 6 |
| P-34 | Medium | A locked account can see the help numbers, but pressing the help button isn't recorded. D-33 stops all processing, while D-39 wants every press on record. | Clinical, legal | Not recorded |
| P-35 | Medium | If very high stress stops and returns within 7 days, the user sees a help card, not the full screen again (D-37). | Clinical | As described |
| P-36 | Medium | An average stress of 7 or more over the last 14 days counts as "high daily stress" when suggesting activities, even if there was only one check-in in that time. The spec gives neither a number nor a minimum of check-ins. | Science | As described |
| P-37 | Medium | Safety events store the numbers that set them off, so that decisions can be checked (D-65). The Data Management sheet says "no content". | Legal | Stored |
| P-38 | Medium | The help text opens with "It sounds like things are hard right now", also for someone who only looks at the help screen. | Clinical | As in the spec, except for one dash |
| P-39 | Medium | The help list names no service for young people, such as Childline, although the under-18 screen shows it and some users will be under 18 (TM-22). It names none for domestic abuse either (TM-04). | Clinical | The same list for everyone |
| P-40 | Medium | The web check-in needs a connection. The spec wants it to work offline. | Kevin | Offline comes with mobile (A-3). A check-in that fails to save is kept while the app stays open |
| P-41 | Low | "After 3 completions" in D-47 can be read two ways. We wait for 3 completions that have a check-in on that day and the next. | Science | As described |
| P-44 | Medium | People with higher trait anxiety should get shorter, eyes-open versions of "sitting practices" (R21). We only do that for the breathing meditation. Loving-kindness is done sitting too, and has no eyes-open version. | Clinical | Up to 20 minutes, eyes closed if they like |
| P-45 | Medium | The help card on Home stays as long as the last 7 check-ins meet S2, even if they are weeks old. | Clinical | As described |
| P-46 | Low | If a Yes to the safety question can't be sent, help appears at once, but nothing is on record until the user answers again. D-41 speaks against keeping the answer in the browser. | Clinical | Not recorded |
| P-47 | Low | Someone who misses the whole week 8 window (days 56 to 83) only gets the monthly stress questions after that, so their focus area is never checked again. | Science | As described |
| P-48 | Low | An activity that was planned but never done counts as tried (D-47), so it no longer gets the priority of a new one. | Science | As described |
| P-55 | Low | If the answer to the check-in that sets off S2 gets lost, the user sees the help card, but not the full screen, for up to 7 days. The record says it was shown. | Clinical | As described |
| P-56, P-112 | Medium | SOS leaves out two lines that the same exercises have in the weekly plan: "If you feel dizzy or uncomfortable, stop and breathe normally", and for box breathing that a hold can be skipped. | Clinical | Not shown |
| P-111 | Medium | When the text of a consent changes, people who agreed to the earlier version aren't asked again. The draft terms promise that they are, if the change matters. | Legal | They carry on |
| P-113 | Medium | After a Yes to the safety question, the help screen opens once, and nothing stays on Home. After a high questionnaire score, a help card stays there for 28 days. | Clinical | No card |
| P-116 | Low | The data export names results such as "Anxiety" and "Neuroticism". The spec wants no diagnostic wording in exports either (principle P4), but the export has to say what we store (D-64). | Legal, science | As described |
| P-160 | Medium | Whoever can't open their old mailbox any more loses the account. A new address needs a code sent to the old one, and support accepts only a reply from there (TM-06). The support page said that being signed in is enough. | Kevin, legal | The support page says how it is, with a gap for what we accept as proof |
| P-161 | Low | When someone changes their answer about sex, the earlier one is kept for 12 months, like the other answers from "About you". Nothing uses it. | Legal | Kept |
| P-165 | Medium | Nobody has decided what we do when we learn that a user is under 18, for example because they or a parent write to us. The [runbook](RUNBOOK.md) has no steps for it. | Legal | Nothing. They can delete the account themselves |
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
| P-06 | Consent | We asked for consent to reminders, but the web app sends none. | The web app no longer asks. The API still takes the answer, and earlier answers stay on record, so the mobile app can ask (A-5) |
| P-09 | Breathing | The animation read "in", "hold" and "out" from the label text, so rewording a label could have broken it. | Every part of a breath has its own kind in `config/`. Both the backend and the web build stop if one is missing |
| P-10 | Config | Values that exist in two files could drift apart. | Tests compare them |
| P-11 | Privacy | The data export lacked several fields and gave days as midnight in UTC. | Completed. A test fails for every new column until it is exported or left out for a reason |
| P-12, P-51 | Safety | A request repeated after midnight recorded a safety event twice, and the help screen wasn't shown again. | A repeated answer stays one event and shows the screen again |
| P-13 | Robustness | An impossible date, an upload or a consent without a type gave a server error. | Handled. Thousands of random requests found no other |
| P-14 | Weekly plan | The total number of sessions wasn't shown. | "6 activities since you started" |
| P-15, P-16 | Calm Programme | A change of days didn't reach a running programme. People who had joined before the switch were never asked the questions it needs. | Both fixed. Finished sessions also appear in the history |
| P-19 | Speed | At the start, the web app waited for three answers one after the other before it showed anything. | Once it knows that someone is signed in, it asks the rest together. With 200 ms per request, Home opens after 0.47 instead of 0.68 seconds |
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
| P-18 | Security | Nothing checked our Java libraries for known vulnerabilities. | CI looks up the libraries we ship and all npm packages on every push and every Monday. P-122 says what is left. It fails for a malicious package, and for a severe vulnerability in what we ship once there is a fix. On 25 December none was known |
| P-120 | Safety | In Safari's engine, the help screen after a Yes to the safety question often closed by itself a moment after it had opened. Found by the first run of the browser tests in WebKit. | The questionnaire moves on only after help has been open and closed again |
| P-121 | Safety | A press on "I need more help" or SOS was lost if the screen finished loading between press and release, because the button was replaced at that moment. | The press counts, once, also on a touch screen |
| P-123 | Screen reader | Safari gives a button or link no focus when it is tapped. So after a question or help had closed, the focus was not back where the user had been. | Alice gives it the focus itself, without a ring around it |
| P-124 | Programme | After a change of pace, the old choice could come back for a few hundredths of a second, mostly in Safari's engine. | The choice stays until the new data is on the screen |
| P-126 | Tests | Three browser tests failed now and then. They were quicker than the app or the simulated API: a typed address got lost, a request was released before it had arrived, and a session that had ended came back. | They wait for what they depend on. The app was right each time |
| P-125, P-130 | Tests | The journey through the Calm Programme and an add-on had stopped working. CI skipped it, because it needs the backend with programmes switched on, so nobody noticed. | It works again in all three engines, and CI starts a second backend for it |
| P-140 | Security | The API also accepted YAML, without the size limit for JSON. One request of 10 MB from a stranger kept a processor busy for almost a minute. Found while trying the attacks in the [threat model](THREAT_MODEL.md). | JSON only, and at most 50 kB |
| P-141 | Security | The token that protects saves was also accepted in a form field. Another site on a neighbouring subdomain could have signed someone out that way. Broken forms and addresses such as `?days=%zz` were logged as server errors. | Only the header counts, and what can't be read is refused as a wrong request |
| P-142 | Security | The lock file of the web app had a checksum for 2 of 93 libraries, so a changed library would have been installed without a word. It also named the programs for Linux only, so `npm ci` was incomplete on a Mac or Windows. | Written anew with the same versions. A test fails if a checksum is missing |
| P-143 | Privacy | Whoever found an open browser could withdraw the consent. The account was then locked and deleted 30 days later, without a word to its owner. Asking for a deletion needs a new sign-in and sends an email, but withdrawing has to stay easy. | The owner gets an email, at most 3 in 15 minutes, and can agree again for 30 days |
| P-144 | Privacy | After signing out in one tab, a second one went on showing check-ins and history until someone clicked in it. If someone else signed in, it showed them the check-in of the person before. | Every tab closes at once and forgets what it had loaded |
| P-145 | Security | About 200 requests that stop in the middle used up every thread. One computer could keep everyone else out for as long as it liked. So could 30 changes of the focus areas at once from one account, which used up the database connections, and with larger requests the memory ran out and the app never recovered. | Each request has a virtual thread, holds about 0.1 MB while it arrives, and needs one database connection at a time. If memory still runs out, the app stops and starts again. What only hosting can limit is in the [threat model](THREAT_MODEL.md#before-the-test) |
| P-49, P-119 | Privacy | The draft privacy notice left out the time zone, uses of SOS, sign-ins, counts of sign-in attempts and most of what the browser keeps. It also named height and weight, which this release doesn't ask for. | Complete, also with the 2 years after which an unused account is deleted. A test fails if a table of the database isn't in it |
| P-118 | Privacy | Someone who confirmed a new address and then turned out to be under 18 read "We haven’t kept anything you entered". But the address stayed in the database for up to two days. | It is deleted at once. If that isn't possible, for example because the address wasn't confirmed, the screen says that it will be gone within 3 days |
| P-150 | Tests | If the journeys failed in CI, the step that should print the logs of the two backends failed too, because `tail -200` takes only one file. | `tail --lines=200` |
| P-151 | Sign-off | The lawyer would have been asked about a box for reminders that the web app no longer shows. The email about withdrawn consent and the stored earlier answers from "About you" weren't among the points to look at. | All three corrected in Legal 1 to 3 |
| P-155 | Privacy | Two tabs share one sign-in. If someone else signed in in the second tab after the first session had run out, the open questionnaire in the first tab saved its next answer for the new person. A check-in that was still waiting to be sent went the same way, even after an ordinary sign-out. | Signing in tells every tab. A tab that sees somebody else forgets everything loaded and unsent. What waits offline is sent only for whoever wrote it |
| P-156 | Privacy | In the same case, the words in an open journal stayed on the screen for the next person, and the stress rating given to SOS by the first person was sent as theirs. | The journal closes unless the same person comes back. SOS starts empty for somebody else and records an exercise only for whoever started it |
| P-157 | Safety | Help and SOS closed by themselves when an answer arrived that led to another screen, for example after asking for a code or starting a plan. While the app started, a press on them could be lost. | The app moves on only once help or SOS is closed. Both controls stay on the page during the whole start |
| P-158 | Safety | Two quick presses opened help or SOS twice, so Close seemed not to work. With the keyboard, the second press closed them again. | They open once, and the focus goes to the heading, not to Close |
| P-159 | Accessibility | After closing help, the focus was lost if the screen below had loaded in the meantime. After a press during loading, a click from a screen reader could be ignored. | The focus goes to the heading of the screen below. Only the click that belongs to the press is ignored |
| P-162 | Privacy | The emails about a deletion said that only the record of consent is kept, or named no exception at all. The note that the account was deleted stays too. | All three name both |
| P-166 | Privacy | The first fix of P-118 still said "We haven’t kept anything you entered" when more was left: after a mistyped first address, after a code that couldn't be sent, and when the account had already been created but the answer got lost. | The browser remembers what it has sent. The API never deletes an account this way, but says that there is one, and the screen says how to delete it |
| P-167 | Tests | The journey through the Calm Programme failed once in CI, and passed at other times. Its helper noted which screen was open, and then pressed Start on the next one, which had come up in between. It took that for progress and pressed Start again, after the button had gone. | The helper looks again before it presses anything |
