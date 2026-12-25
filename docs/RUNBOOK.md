# Runbook

What to do when something has to happen outside the app. Rehearse each procedure once before launch and write the date in the table (M4-11).

**`[NAME]` marks a person who hasn't been named yet.** Production can't open while one is left (Q10, Q11).

| Role | Who | Needed for |
|---|---|---|
| On call (engineer) | `[NAME]` | Jobs, restore, first response to a breach |
| Data protection contact, later the DPO | `[NAME]` | Breach, data requests, complaints |
| Clinical reviewer | `[NAME]` (L-4) | Complaints or breaches involving safety |
| Second person who approves emergency access | `[NAME]` | Emergency access |

| Procedure | Last rehearsed |
|---|---|
| Restore drill | never |
| Breach | never |
| Data request | never |
| Complaint | never |
| Emergency access | never |

## Settings

| Setting | Production | Staging | Local and tests |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `production` | `production` | not set |
| `alice.release.allow-draft` | **never set** | `true` | `true`, set by the test configuration |
| `alice.questionnaire-texts` | the licensed wording | the same, or not set | not set |
| `alice.privacy.deletion-log` (jobs only) | folder of the mounted deletion-log bucket | the same, with its own bucket | any folder |

- **"Release … isn't ready for real people"** at start-up is the release gate. The list under it names every unapproved value, missing or unsigned evidence entry and missing wording that this release uses. Get them approved in `config/`, see [its README](../config/README.md). Don't switch the gate off.
- **Logs** are one JSON object per line. Every response has an `X-Request-Id` header, and `requestId` is on each line logged for that request. Logs hold no user IDs, answers, scores, addresses or error messages. An error shows its type, database code and place in the code.

## Jobs

The jobs are the same container as the app, started with one more argument (D-14). Exit code 0 means everything worked. Anything else must alert the person on call.

```bash
java -jar alice-backend.jar --alice.job=<name> --server.port=0
```

| Job | When | Does |
|---|---|---|
| `retention` | Every night | Removes or condenses what has reached its limit in `config/retention.yaml`. Emails people whose account has been unused for 24 months and, 30 days later, starts the deletion. Removes proof of consent 6 years after a deletion |
| `delete-accounts` | Every night, after `retention` | Deletes accounts whose day has come: 28 days after a request, 30 after withdrawing service or health consent (`config/account.yaml`), or after the inactivity notice. Also deletes accounts whose sign-up broke off, a day later. Finishes deletions that were interrupted |
| `replay-deletions` | Only after a restore | Deletes again whatever was deleted since the backup |
| `rescore` | Only after a scoring key was corrected | Calculates the stored scores of the questionnaires in `--alice.rescore=<id>,<id>` again from the raw answers |

**A job failed.** Every job can be started again at any time, and one account or table that fails doesn't stop the others. The log names the table, but never the account.

- *"Rows of a deleted account are left in …"*: the module that owns the table doesn't delete them. Fix its `PersonalData` component.
- *"… has a limit in retention.yaml, but 0 Purge components"*: the module that owns the table needs one.
- *"alice.privacy.deletion-log must name an existing folder"*: the bucket isn't mounted. Nothing was deleted.
- `replay-deletions` stops with an `IllegalArgumentException`: a file in the bucket isn't named after an ID. Find out what it is, remove it and run the job again.

Deletion is promised within 30 days of the request. Neither of these may return a row after the nightly run:

```sql
SELECT started_at FROM account_deletion WHERE completed_at IS NULL;
SELECT deletion_requested_at FROM account WHERE deletion_requested_at < UTC_TIMESTAMP(6) - INTERVAL 29 DAY;
```

**Someone wants to stop a deletion**, because it was a mistake or they were forced. Possible until the job has started it. [Confirm who it is](#data-request), then use emergency access. If no row changes, it is too late:

```sql
UPDATE account SET deletion_requested_at = NULL WHERE user_id = UUID_TO_BIN('<user id>')
  AND NOT EXISTS (SELECT 1 FROM account_deletion d WHERE d.user_id = account.user_id);
```

## Restoring a backup

A backup still contains everyone who was deleted after it was made. The deletion log is a separate bucket with one empty file per deleted account, named after the internal ID, so it survives a restore.

**What the bucket needs:** its own access rights for the jobs, London only, and a lifecycle rule that removes files after 60 days. Backups expire after 35 days, so 60 always covers the oldest one.

1. Stop the app and pause both nightly jobs. Nobody may use the restored data before step 4 has succeeded.
2. Restore both schemas to the **same** moment, as late as possible. Use point-in-time recovery if the instance allows it.
3. Start one job with `--alice.job=replay-deletions`. It repeats every deletion in the log, including older ones, which does no harm.
4. Check the exit code is 0. If not, fix the cause and run it again.
5. Give everyone with an inactivity notice a new one, because the backup doesn't know who has come back since: `DELETE FROM inactivity_notice;`. Then start the app, but leave the nightly jobs paused.
6. **Close the gap.** Deletion requests and withdrawn consents made between the restored moment and the failure are lost, because only finished deletions are in the log. Compare the deletion receipts and the emails about withdrawn consent that the email provider sent in that window with the database. Enter the missing deletion requests in `account.deletion_requested_at`, and ask the people who had withdrawn to do it again.
7. Resume the nightly jobs, at the latest two days after the failure: that is all the slack the promised 30 days leave.
8. Write down the restored moment, the size of the gap and how many deletions were replayed.

**Drill, before launch and then every quarter:** on staging, back up, delete a test account through the app, set its `deletion_requested_at` back by 28 days, run `delete-accounts`, restore the backup, run step 3, and check the account is gone. Then check no backup is older than 35 days. Target: back in service within 4 hours (D-68).

## Personal data breach

A breach is any loss, change, disclosure or unauthorised access to personal data. Alice holds health data, so assume high risk until shown otherwise.

1. **Write down the time you became aware.** The ICO must be told within 72 hours of it, unless a risk to people is unlikely.
2. Contain it: revoke the key, session or account, or stop the app. Don't delete logs or evidence.
3. Call the data protection contact `[NAME]`, and the clinical reviewer `[NAME]` if safety events or answers are involved.
4. Establish what data, how many people, since when, and whether it's still going on.
5. The data protection contact decides whether to report, and does so at [ico.org.uk](https://ico.org.uk). Report what is known, and add the rest later.
6. If the risk to people is high, tell them without undue delay and in plain words: what happened, what it could mean, what they can do and who to contact.
7. Record every breach, reported or not, with facts, effects and what was done. Where: `[PLACE]`.

## Data request

People can export and delete in the app. Any other request, by any channel and in any wording, must be answered **within 1 month**.

1. Log the date it arrived and forward it to the data protection contact `[NAME]`.
2. **Confirm who it is.** Send a message with a random word to the address of the account and wait for a reply with that word. An incoming email alone proves nothing, because its sender can be faked. Don't ask for identity documents if it can be avoided.
3. **Copy of the data:** point them to the export in the app. It contains everything, with explanations. If they can't sign in, an engineer makes it through emergency access.
4. **Deletion:** point them to the app. If they can't sign in, an engineer sets `account.deletion_requested_at` through emergency access.
5. **Correction:** answers and check-ins are corrected by giving new ones. The former answer from "About you" stays on record for 12 months, and in the export. If the person wants that one gone too, the data protection contact decides, and an engineer deletes their rows in `profile_change` through emergency access. Anything else goes to the data protection contact.
6. **Objection or restriction:** withdrawing consent in the app stops the processing at once.
7. Answer, and log what was done and when. The anonymised data set, once it exists, can't be searched for a person or withdrawn.

**Someone else asks,** such as the police, a court, an insurer, a partner or a parent: give them nothing, and don't say whether the person has an account. Forward it to the data protection contact `[NAME]` the same day. Only they decide, with legal advice.

## Complaint

1. Log the date it arrived and acknowledge it. For a complaint about data, the law allows 30 days for that. Don't use them.
2. **Someone may be at risk:** send the help numbers from the signposting screen first, then tell the clinical reviewer `[NAME]` the same day. Alice isn't an emergency service, so don't counsel.
3. About data: data protection contact `[NAME]`. About content or advice: clinical reviewer `[NAME]`. About a fault: on call `[NAME]`.
4. Look into it without undue delay, keep the person informed, and tell them the outcome in plain words.
5. If it's about data, tell them they can also complain to the ICO.
6. Log the outcome, and what changes because of it.

## Emergency access to production data

Nobody has standing access (M0-3). Use this only when the app or a job can't do it.

1. Write down why, which data, and for how long.
2. Get approval from a second person: `[NAME]`.
3. Grant yourself the narrowest role that works, for at most 4 hours. Prefer read-only. Never both schemas at once unless the case needs it, because together they connect health data to a name.
4. Work in the database console. Don't copy data to a laptop, a ticket or a chat.
5. Remove the role, and record what you looked at or changed.
6. The access log is reviewed every quarter by `[NAME]`.
