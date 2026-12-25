# Threat model

Who could harm the people who use Alice, how, what stops them today, and what is left. Written on 25 December 2026 for the penetration test (M4-7) and the DPIA (L-6), from the code and from attacks on the running app. IDs such as D-19, P-50 and M0-3 are explained in [DECISIONS.md](DECISIONS.md), [PROBLEMS.md](PROBLEMS.md) and [PLAN.md](PLAN.md).

## In short

- **Nothing is deployed.** Everything below is about the app and its configuration. What hosting has to add is [listed at the end](#before-the-test).
- **The most likely attacker is someone close:** a partner, a parent, a flatmate. Whoever can read the person's email can open the account (P-146), and a browser that was only closed stays signed in (P-147).
- **A stranger got nowhere near anyone's data** in what we tried. But a few requests were enough to slow the app down, block it for everyone or end it. The ways we found are fixed (P-140, P-145).
- **An approval doesn't notice a later change.** An approved text or threshold can be edited and still counts as approved (P-110, P-149).
- **The law can open every door.** A court or the police may demand answers to the self-harm question, and nobody has decided yet how we answer (TM-18).

## The system

```mermaid
flowchart LR
  subgraph device["1 · A device: own, borrowed or shared"]
    web["Web app<br/>journal text never leaves it"]
    mailbox["Mailbox"]
  end
  subgraph cloud["2 · Google Cloud, London (planned, M0-3)"]
    lb["Load balancer"] --> app["Alice<br/>one application"]
    app --> identity[("identity<br/>email address, sessions, consent")]
    app --> service[("service<br/>answers, check-ins, safety events")]
    jobs["Nightly jobs"] --> identity
    jobs --> service
    jobs --> deletions[("Deletion log")]
    identity -.-> backups[("Backups, 35 days")]
    service -.-> backups
  end
  provider["3 · Email provider<br/>not chosen yet (D-25)"]
  subgraph build["4 · GitHub"]
    repo["Code, texts, thresholds"] --> ci["CI"]
  end
  web -- "HTTPS, session cookie" --> lb
  app -- "codes and notices" --> provider --> mailbox
  ci -. "container" .-> app
```

The numbers show who is in charge: the person, Google, the email provider, GitHub. Whatever crosses from one to another is either checked, or we depend on it, as with the code and texts from 4. Inside box 2 there is one more border: `identity` knows who someone is, `service` knows how they feel, and each has its own database user. Only a random internal ID links them.

| Worth protecting | Where it is | If it goes wrong |
|---|---|---|
| **That someone uses Alice at all** | Mailbox, browser history, email provider, hosting logs | Pressure, shame, risk from an abusive partner |
| **Answers, scores, check-ins, safety events.** A Yes to the self-harm question is a safety event. For a No, only the fact that it was answered is kept | `service`, its backups, a downloaded export | As above, and much worse. It can't be undone |
| **Who is behind an internal ID** | `identity` only | Makes everything in `service` personal |
| **What signs someone in:** codes, session tokens, the server's secret | Mailbox, cookie, environment. The database holds only hashes | Someone else is in the account |
| **Help and its triggers:** numbers, texts, thresholds | `config/`, and a copy inside the web app | Someone in need sees a wrong number, or nothing |
| **Consent records and deletions** | `identity`, deletion log | We can't show what was agreed, or deleted data comes back |

## Threats

"Tried" means tried on the running app, see [below](#what-we-tried). **Who** acts on what is left: us, hosting (M0-3), legal, clinical.

### Someone close

| ID | Who, and what they try | What stops them today | Proof | What is left | Who |
|---|---|---|---|---|---|
| TM-01 | **Has the unlocked phone or an open browser.** Reads, exports, deletes, takes over the account, or answers in the person's name | Export, deletion and a new email address need a sign-in from the last 10 minutes (`SignedIn`). Deleting, withdrawing consent and changing the address each send an email | `PrivacyApiTest`, `EmailChangeTest`, `AccountDeletionTest`, `LockedAccountTest`, tried | Everything on the screens can be read. Check-ins entered by someone else can keep help from opening. An export sends no email, and the other emails are tried only once (P-152). There is no PIN and no button to leave the page quickly | Us: P-146, app lock with mobile |
| TM-02 | **Can read the person's email,** also as an employer or university that runs the mailbox, or sees a code on the locked phone | Nothing. The mailbox is the key (D-19). "Sign out on all devices" ends their session, and a change of address tells the former one | `SignInTest`, `EmailChangeTest` | The person can't see where they are signed in. An account taken over by changing its address can't be given back | Us: P-146. Legal: DPIA |
| TM-03 | **Wants to know whether someone has an account** | Known and unknown addresses go through the same steps (`SignIn`) and get the same answer | `SignInTest`, `EmailChangeTest`, tried | The limit on codes shows that somebody asked for one in the last 15 minutes (P-148). Emails and browser history name Alice | Us |
| TM-04 | **Forces the person to delete or to hand over the export** | Deletion starts only after 28 days, and support can stop it until then ([runbook](RUNBOOK.md)) | `AccountDeletionTest`, tried | Support has no name and no mailbox yet (Q10, Q11). No software prevents a forced export. The help list has no service for domestic abuse (P-39) | Owner. Clinical: the help list |
| TM-05 | **Uses a shared computer next** | Signing out ends the session on the server, empties every tab and makes it forget what it had loaded (`startSession`). So does somebody else's sign-in, also when the session before had simply run out. Answers of the API are never stored (`no-store`, `sw.js`) | `account.spec.ts`, `activities.spec.ts`, `tabs.spec.ts`, `outbox.test.ts`, tried | Closing the browser isn't signing out (P-147). Browser history, an email address the browser remembers and a downloaded export stay. So do unsaved words in a journal that is open in another tab, until someone chooses Leave | Us: P-147 |
| TM-06 | **Pretends to be the person** and asks support for the data, or to stop a deletion | Support believes only a reply to an email that we sent to the account's own address ([runbook](RUNBOOK.md)) | Nothing to try yet | Whoever reads the mailbox passes. Someone who has lost theirs can't prove anything (P-160) | Owner: who does support (Q10, Q11) |

### Strangers

| ID | Who, and what they try | What stops them today | Proof | What is left | Who |
|---|---|---|---|---|---|
| TM-07 | **Guesses sign-in codes,** many at once or from many networks | 5 tries per code, 10 minutes, 10 codes a day per address, 30 tries per network in 15 minutes (`OneTimeCodes`, `RateLimits`) | `SignInTest`, `SessionsTest`, tried | 50 guesses a day per address: a chance of 1 in 20,000. Against 10,000 known addresses that is one account every two days, and no alarm counts the total (P-148) | Us, hosting |
| TM-08 | **Asks for codes in bulk,** to annoy people, run up costs or lock someone out | The same limits. They count per mailbox: `sam+1@` and `sam+2@` are one. An email server that hangs is given up after 5 seconds | `SignInTest`, `EmailAddressTest`, `MailServerTest`, tried | Ten requests a day keep one person from signing in, every day, and 30 in 15 minutes everyone on the same network (P-50, P-148) | Us, hosting |
| TM-09 | **Steals, forges or plants a session cookie** | 256 random bits, only a hash in the database, not readable by scripts, not sent by other sites, new at each sign-in, over after 30 days without use and 90 in any case (`Sessions`, `SessionCookie`) | `SignInTest`, `SessionsTest`, tried | A copied cookie works anywhere until then. The person can't see it (P-146) | Us |
| TM-10 | **Lets another site act for a signed-in person** | Strict cookie, a token that must come in a header, no access for other origins, no framing (`SecurityConfig`) | `SignInTest`, `SecurityHeadersTest`, tried | Nothing known | Hosting: no other site under Alice's domain |
| TM-11 | **Uses someone else's IDs** | Queries ask for the user as well as the ID. Someone else's ID is "not found" | `PlanApiTest`, `AllocationOfferTest`, tried | New endpoints depend on review: no test tries foreign IDs on all of them | Us |
| TM-12 | **Plants a script or a link that leads elsewhere** | Almost no free text reaches the server: codes and lists instead (`EventList`). The page runs only its own scripts and talks only to its own server | `EventListTest`, `SecurityHeadersTest`, tried | Nothing known | — |
| TM-13 | **Brings the app down** with large, broken, slow or many requests | 50 kB at most, JSON only, no uploads, a virtual thread per request, and none waits for a second connection to the same database. Help and SOS are inside the web app and work without the server | `OddRequestsTest`, `SlowSendersTest`, `RealModulesTest`, `sos-and-help.spec.ts`, tried | A plain flood of requests. About 8,200 connections that stay open also keep everyone out | Hosting |
| TM-14 | **Copies Alice** with a fake page, app or email, and asks for the code | The email says where to type the code and never to pass it on | Not tried | A code typed into a fake page works for the thief too. Only a sign-in without codes (passkeys) would end that | Hosting: SPF, DKIM, DMARC. Us: after launch |

### Insiders, authorities and operations

| ID | Who, and what they try | What stops them today | Proof | What is left | Who |
|---|---|---|---|---|---|
| TM-15 | **Has access to the database** | Two schemas, two users without shared rights. Codes and sessions are only hashes | `IdentityDatabaseTest`, `SignInTest`, tried | A database administrator sees both schemas in plain text. Whoever can write to `identity` can put in their own address and sign in as anyone | Hosting: D-15, no standing access, access log. Legal: is one instance enough? |
| TM-16 | **Reads logs** | The app logs route, status and time. No ID, address, answer or IP address (`RequestLog`, `ErrorSummary`) | `LogPrivacyTest`, `RequestLogTest`, tried | Google's own request logs would hold the IP address with the full path, such as the safety question or the help button. The email provider sees addresses, codes and the name Alice | Hosting. Legal: contract, short storage |
| TM-17 | **Restores a backup,** and deleted people are back | A deletion log outside the database, and a job that repeats the deletions | `AccountDeletionTest` | Never rehearsed (M4-3). Requests from the hours before the failure are looked up by hand | Hosting, us |
| TM-18 | **Demands the data:** the police, a court (for example about custody of a child), an insurer, an employer | We hold little: no journal text and no name. After 12 months, check-ins are only weekly averages, and answers from "About you" that the person has changed since are gone | `RetentionJobTest`, `AccountTest` | What the law demands, we have to hand over, also a Yes to the self-harm question. The [runbook](RUNBOOK.md) only says to forward the request and give nothing. The privacy notice says only that the law may require it | Legal |

### Build and content

| ID | Who, and what they try | What stops them today | Proof | What is left | Who |
|---|---|---|---|---|---|
| TM-19 | **Uses the local tools** that show codes, move time and make sample people | They live with the tests, so the packaged app doesn't contain them | `SamplePeopleTest`, tried | `spring-boot:test-run` shows everyone on the same network all codes, and the tools take requests from any website that is open there. Never use it for staging or for real addresses | Us |
| TM-20 | **Gets a changed library or CI step in** | Checksums for all web libraries and for Maven itself. On every push and every Monday, CI looks up all libraries we ship in the public list of known vulnerabilities (`scan-libraries.sh`). It can only read the repository, has no secrets and can't deploy. The browser refuses connections to other servers | `lockfile.test.ts`, tried | Base images (P-20) and most CI steps are named by version, which their owner can move to other content. The list knows only what somebody has reported, and nothing looks up the container's own system or the Java libraries that only the build uses (P-122) | Us, before CI may deploy |
| TM-21 | **Changes a text, threshold or help number without sign-off,** on purpose or not | Production refuses drafts and everything without a status. Safety values have fixed bounds and no switch. Each decision stores a fingerprint of the configuration | `ReleaseGateTest`, `ConfigFilesTest`, `SafetyFileTest`, `ModuleBoundaryTest`, tried | An approval isn't tied to what was approved, and texts and values carry no name (P-110, P-149). One setting, `alice.release.allow-draft`, turns the gate off | Us. Clinical and science: who signs |

### Not an attack, but a risk

| ID | Who | What we do today | Proof | What is left | Who |
|---|---|---|---|---|---|
| TM-22 | **Is under 18 and says otherwise** | The year of birth comes before the address, and the server checks it again (D-30). An address that someone tried to sign in with before is deleted at once | `AgeCheckTest`, `SignInTest`, `join.spec.ts`, tried | Nobody checks the answer. Whoever is refused can enter another year. The help list names no service for young people (P-39) | Legal, clinical |

### How much is left

Our estimate of likelihood and harm together, for the DPIA to confirm or change.

| Left | Threats |
|---|---|
| **High** | TM-01, TM-02 and TM-04: someone close is likely to try, and the harm can't be undone. TM-18 and TM-21: unlikely, but severe |
| **Medium** | TM-03, TM-05 to TM-07, TM-13 to TM-17, TM-20 and TM-22. TM-13 becomes low once hosting limits what reaches the app |
| **Low** | TM-08 to TM-12 and TM-19 |

## What we tried

On the real app with its own MySQL, as two signed-in people and as a stranger.

| Attack | What happened |
|---|---|
| Someone else's offer, activities, history and record IDs | "Not found" for all 9. Reusing the ID of someone else's record creates one of your own and leaves theirs alone |
| 99 wrong codes at once from 99 networks, then the right one | All refused, the right one too: the code was used up. The right code sent 20 times at once: one session |
| 40 requests at once from one network, 40 networks for one address | 30 and 3 got through, as configured. From 40 different IPv6 networks, which one customer can have, 39 of 40 got through (P-148) |
| Known or unknown address, 120 requests each | Same answers. Median 11.7 and 11.2 ms for asking, 8.2 and 8.3 ms for a wrong code |
| Forged, changed, empty, doubled and planted cookies, cookies from before signing out and after 31 days without use | All refused. A copy of a valid cookie works from another network |
| No token, a wrong one, someone else's, other content types, other origins, a frame | All refused. **A form with a planted token worked and is fixed (P-141)** |
| Export, deletion, new address, code and sign-up token an hour later | All refused. **Withdrawing consent works, as it must, but told nobody. Fixed (P-143)** |
| Script in 16 inputs that take text and in 9 page addresses, foreign addresses in 4 parameters | Refused, or neither stored nor shown. No redirect. Script put into the page by hand: blocked |
| 35 unusual paths, 6 methods, Spring's management pages | None led past the sign-in. Of the management pages, only `/actuator` and `/actuator/health` answer, with nothing but "UP". `/error` called directly gives an empty server error, which is harmless |
| Large, deeply nested and broken requests | Refused within a second. **YAML went around the size limit: one request of 10 MB kept a processor busy for 54 seconds. Fixed (P-140)** |
| 230 requests that stop after one byte | **Nobody else got an answer. Fixed: with 2,000 of them, answers still take milliseconds (P-145)** |
| 1,000 requests that stop after 190 kB | **With 400 MB of memory, the app ended for good. Fixed: each one now takes about 0.1 MB instead of 0.5, and if memory does run out, the app stops so that it can be started again (P-145)** |
| 8,300 connections from one computer that stay open | Nobody else gets in until they close. Only hosting can prevent that |
| 30 changes of the focus areas at once, from one account | **Nobody got an answer for 30 seconds. Fixed: 120 at once take 4 seconds (P-145)** |
| 30 changes of "About you" at once, together with up to 100 other changes and reads by the same person, also with the programmes switched on | All answered within about 3 seconds. The history has each change once and in the right order |
| One address written in 30 ways, as in `sam+1@` | **30 codes went to one mailbox. Fixed: 3** |
| Withdrawing consent and agreeing again, 25 times | **25 emails. Fixed: 3 in 15 minutes (P-143)** |
| Two accounts that take the same new address at once, one sign-up sent 15 times at once | One of the two gets it. One account |
| Saving from 10 connections while the nightly job deletes the account | Everything is deleted, and every later request is refused. Only the proof of consent and the note about the deletion stay, as planned |
| Browser after signing out | Left: the token cookie, the files of the app, the choice of colours. Going back shows the welcome page. **A second tab went on showing everything, and showed the next person the check-in of the one before. Fixed (P-144)** |
| The packaged app with production settings | Doesn't start with drafts. The local tools aren't there. Log lines hold no address. In the container, it can't change its own files |
| Getting drafts past the release gate | **One approved part was enough for a whole file, and a file named `config/application.yaml` could switch the gate off. Fixed: every value needs a status, and a test refuses such a file** |
| A database that offers no encryption | The app doesn't start. With `allowPublicKeyRetrieval=true` in the database address, a common piece of advice, it connects without encryption. So the server must insist on it, see below |

**Not tried:** anything that hosting adds, a real email provider, these attacks in Firefox and Safari (only our own tests run in their engines), a restore, the Calm Programme and the add-ons (switched off) apart from many changes at once, and long automated scans.

## For the penetration testers

### Attack first

1. **Signing in:** codes, limits, change of address, sign-up token, two requests at once (`identity`).
2. **Someone else's data:** every ID in the API, with two accounts.
3. **Around the fresh sign-in** for export, deletion and a new address, and around the lock after withdrawn consent or a requested deletion (`SecurityConfig`).
4. **What hosting adds:** faked client addresses (P-08), a way past the load balancer, caches that keep a personal answer, request logs.
5. **What stays on a device:** service worker, storage, several tabs, back button, in all common browsers.
6. **The way into production:** repository rights, CI, secrets, who can deploy or change a setting.

### Out of scope

- Google's and the email provider's own systems, floods of traffic, and tricking staff or users.
- Mobile apps (not built) and whether the clinical rules are right (M4-8).
- Accounts of real people. If you see real data, stop and call `[NAME]`.

### What you need

- **A staging system** and mailboxes of your own. Everyone signs up themselves, there are no shared passwords.
- **Two accounts with data,** one of them with a Yes to the safety question, one with withdrawn consent, and one waiting for deletion. All four can be made in the app within minutes.
- **The source code.** For everything that takes weeks, run the app on your own computer: `/local/emails` shows the codes, `/local/time` moves the clock, and `/local/people` makes someone who is already weeks in ([how](../backend/README.md#try-things-out)). Staging has none of them (M1-11).
- **An exception from the limits** for your network, for part of the time. The limits themselves need testing too.

### Before the test

A test without these would test something else than production. All of it belongs to M0-3 unless another ID is given.

- [ ] Staging runs the same container with the `production` profile, in a project of its own, without real people's data.
- [ ] The app can only be reached through the load balancer, and sees each visitor's own address (P-08).
- [ ] Limits and an alarm in front of the app, a maximum number of instances, and alarms for failed jobs, server errors, codes sent and wrong codes (M0-10).
- [ ] The app gets no more requests at once than its memory allows, at about 0.1 MB for each one that is still arriving. Requests that take too long are cut off.
- [ ] Google's request logs leave out the path or the IP address, or aren't kept.
- [ ] The database insists on encrypted connections, has no public address, and neither of the app's users has `cloudsqlsuperuser` (D-15). A user of its own changes tables, so that the app can't drop them.
- [ ] Nobody has standing access, and every access is logged. Backups expire after 35 days, and one restore has been rehearsed (M4-3).
- [ ] Email comes from our own domain with SPF, DKIM and DMARC, the provider keeps messages only briefly, and someone reads the replies: two of our emails ask people to reply straight away (P-114).
- [ ] Nothing else runs under Alice's domain or its subdomains.
- [ ] Changes to `main` need a review, CI steps and base images are pinned to exact versions (P-20), and only CI can deploy.
