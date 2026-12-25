# Sign-off: legal reviewer

{{include in-short.md}}

{{include how-to-answer.md}}

**Where to start.** Legal 1 to 4 matter most: they decide what Alice may store at all. Alice handles health information, so the law asks for more than this list. These also have to exist before real people use Alice (L-5 and L-6 in our [plan](../PLAN.md)):

- the name and address of the company that publishes Alice, which is not decided yet
- a written opinion on whether Alice is a medical device
- the data protection impact assessment, and a decision on a data protection officer
- contracts with the companies that run the servers and send the emails, and the fee to the Information Commissioner's Office
- procedures for a data breach, for requests about data and for complaints

## Legal 1. What users agree to

Before anything else, users see "{{web features/onboarding/JoinPage.tsx: Your data, your choice}}" with these boxes. None is ticked in advance.

{{consents}}

Each choice is stored with its version, the way it was given and the time. Earlier entries are never overwritten (D-32).

Please look at these points:

- **When a text changes, nobody is asked again.** People who agreed to the earlier version simply carry on (P-111). The draft terms promise otherwise.
- **The box about reminders isn't shown yet.** The website sends no reminders, so it doesn't ask (P-06). The mobile app will send them, and will ask first.
- Consent to research, which the specification asks for, is left out because nothing uses it (D-34).

{{answer consents.yaml}}

## Legal 2. Withdrawing consent and deleting the account

- **Withdrawing one of the two required consents** locks Alice at once. Only help, the SOS exercises, the data download, the deletion and a way to agree again stay open. Without a new consent, everything is deleted after {{account.yaml > deletion > daysAfterWithdrawal}} days (D-33). An email says so (Legal 10), in case somebody else did it on an open device.
- **Deleting the account** locks it at once too. Everything is deleted {{account.yaml > deletion > daysAfterRequest}} days later. We promise 30, which leaves time to repeat a deletion that failed.
- **A sign-up that broke off** is deleted after {{account.yaml > deletion > daysAfterUnfinishedSignup}} day.
- **An account nobody uses** is deleted after {{period retention.yaml > limits > inactiveAfter}}, {{period retention.yaml > limits > inactivityNotice}} after an email that says so.
- **What stays:** the record of what the user agreed to, and the note that the account was deleted, for {{period retention.yaml > limits > proofKeptAfterDeletion}}. Is that period right, and does the law ask for it?
- Backups are overwritten within 35 days. That is the plan for the servers, which don't exist yet.

{{answer account.yaml; retention.yaml}}

## Legal 3. What is stored, why, and for how long

"As long as the account" means until the account is deleted. Every other period starts with the entry itself.

{{retention}}

Please look at these points:

- **The specification contradicts itself** about the legal basis of at least ten fields. We follow its sheet on data management: contract for account data, explicit consent for everything about health (D-62).
- **Year of birth, sex and the time a user has** are stored together with health information, so our table names explicit consent. The specification and the draft privacy notice say contract.
- **The specification doesn't list everything we store.** We added the time zone, the state of the account and of the plan, the minutes walked, the ratings around an SOS exercise, the tone of the texts, and earlier answers about sex and time that the user has changed since (D-66). The tables include them.
- **The help records** are deleted with the account. The specification proposes to keep them for 3 years. We found no confirmed basis for that (D-63).

{{answer retention.yaml}}

## Legal 4. Records about help

Each time Alice shows the help screen to someone with an account, it stores when and why. That way we can check that it works (D-65).

- **Yes to the question about self-harm** (Clinical 1): stored as the reason. A No is not stored, only that the question was answered (D-41). So whoever sees both can tell that the answer was No.
- **High questionnaire scores** (Clinical 2): stored with these scores.
- **Very high stress in the check-in** (Clinical 4): stored with the latest stress ratings, {{safety.yaml > triggers > s2 > outOfLatest}} at most.
- **The help button** (Clinical 6): stored with the screen it was opened from.

Please look at these points:

- The specification says that these records hold "no content". Ours hold the scores and ratings above (P-37).
- If someone has withdrawn consent and opens the help list, we store nothing (P-34). Is that right?

{{answer retention.yaml}}

## Legal 5. Privacy notice, terms and support pages

All texts are in [public-pages.md](public-pages.md). They are our drafts. What stands in square brackets is missing, mostly because the company isn't decided (P-32).

Please look at these points:

- **What the browser keeps.** Until they are sent, it keeps finished activities and uses of help and SOS, with the internal number of the account. While someone is joining, it also keeps the email address (P-49). The notice only mentions "things that couldn’t be sent yet".
- **What the notice leaves out.** Alice also stores the time zone, and each use of an SOS exercise with the stress before and after (P-119).

{{answer }}

## Legal 6. The note on exercise

Before each activity in the weekly plan that involves moving, users read:

> {{plan.yaml > exerciseDisclaimer > text}}

The page "Exercise and your health" in [public-pages.md](public-pages.md) says more. The clinical reviewer checks both as well. Someone who switches to a walk in the middle of another activity doesn't see the note (P-117).

{{answer plan.yaml > exerciseDisclaimer}}

## Legal 7. Age and sex

- **Alice is for people aged {{account.yaml > minimumAge}} and over.** We ask for the year of birth and store only that. If the year leaves it open, we ask "{{web features/onboarding/JoinPage.tsx: Have you already turned 18?}}" We don't check any proof. Someone who is too young sees the help list, and nothing is sent (D-30).
- **One exception:** someone who tries to sign in before joining has already confirmed their email address when we ask for their age. If they are too young, we keep the address for up to {{account.yaml > deletion > daysAfterUnfinishedSignup}} day, although the screen says "{{web features/onboarding/JoinPage.tsx: We haven’t kept anything you entered.}}" (P-118).
- **"{{web features/onboarding/AboutYouPage.tsx: What is your sex? (optional)}}"** has this explanation: "{{web features/onboarding/AboutYouPage.tsx: It doesn’t change your plan. It helps us check that Alice works well for everyone.}}" Nothing else uses the answer, so the data protection impact assessment has to justify it (D-43).

{{answer account.yaml}}

## Legal 8. What we record about the use of Alice

We store these events with the internal number of the account, never with a name, an email address or anything the user typed. How long we keep them is in Legal 3. Reports hide groups of fewer than {{analytics.yaml > reports > minimumGroupSize}} people.

{{events}}

Events about health are marked, so that they can be left out when someone works with the data. Does the consent in Legal 1 cover this use? Its text says "to build my plan and run the app".

{{answer analytics.yaml}}

## Legal 9. The download of one's own data

Users can download everything we hold about them: answers, results, plans, check-ins and the records about help, with explanations (D-64). They have to have signed in within the last {{identity.yaml > session > freshMinutes}} minutes.

Please look at this point: the specification wants no diagnostic wording anywhere, not even in the download. The screens of Alice keep to that. But the download has to name the results that we store, for example "Anxiety" or "Neuroticism" (P-116).

{{answer }}

## Legal 10. Signing in, and the emails we send

There are no passwords. Users type a code that we email to them.

- A code works once, for {{identity.yaml > code > validMinutes}} minutes and {{identity.yaml > code > tries}} tries. One address gets at most {{identity.yaml > limits > codesPerAddress > 1 > max}} codes in {{identity.yaml > limits > codesPerAddress > 1 > perMinutes}} minutes.
- People are signed out after {{identity.yaml > session > idleDays}} days without use, and after {{identity.yaml > session > absoluteDays}} days in any case.

Alice fills in what stands in curly brackets.

{{emails}}

Please look at these points:

- Two emails ask people to reply, so somebody has to read that mailbox (P-114).
- The last two emails say that we only keep the record of what the user agreed to. We also keep the note that the account was deleted (Legal 2).

{{answer identity.yaml}}
