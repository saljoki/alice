# Sign-off: legal reviewer

{{include in-short.md}}

{{include how-to-answer.md}}

**Where to start.** Legal 1 to 4 decide what Alice may store at all, and Legal 11 lists the risks that only you can judge. Alice handles health information, so the law asks for more than this list. These also have to exist before real people use Alice (L-5 and L-6 in our [plan](../PLAN.md)):

- the name and address of the company that publishes Alice, which is not decided yet
- a written opinion on whether Alice is a medical device
- the data protection impact assessment, and a decision on a data protection officer. Our [threat model](../THREAT_MODEL.md) lists who could harm users, and how
- contracts with the companies that run the servers and send the emails, and the fee to the Information Commissioner's Office
- procedures for a data breach, for requests about data and for complaints. Our drafts are in the [runbook](../RUNBOOK.md)

## Legal 1. What users agree to

Before anything else, users see "{{web features/onboarding/JoinPage.tsx: Your data, your choice}}" with the first two of these boxes. Neither is ticked in advance. The third is for the later mobile app: the website sends no reminders, so it doesn't ask.

{{consents}}

Each choice is stored with its version, the way it was given and the time. Earlier entries are never overwritten (D-32).

Please look at these points:

- **When a text changes, nobody is asked again.** People who agreed to the earlier version simply carry on (P-111). The draft terms promise otherwise.
- Consent to research, which the specification asks for, is left out because nothing uses it (D-34).

{{answer consents.yaml}}

## Legal 2. Withdrawing consent and deleting the account

- **Withdrawing one of the two required consents** locks Alice at once. Only help, the SOS exercises, the data download, the deletion and a way to agree again stay open. Without a new consent, everything is deleted after {{account.yaml > deletion > daysAfterWithdrawal}} days (D-33). An email says so (Legal 10), because anyone at an open browser could have done it.
- **Deleting the account** locks it at once too. Everything is deleted {{account.yaml > deletion > daysAfterRequest}} days later. We promise 30, which leaves time to repeat a deletion that failed.
- **A sign-up that broke off** waits for {{account.yaml > deletion > daysAfterUnfinishedSignup}} day. After that, the next nightly job deletes it.
- **An account nobody uses:** after {{period retention.yaml > limits > inactiveAfter}} without a visit, we send an email. {{period retention.yaml > limits > inactivityNotice}} after that, the account is deleted, unless the person has signed in again.
- **What stays:** the record of what the user agreed to, and the note that the account was deleted, for {{period retention.yaml > limits > proofKeptAfterDeletion}}. Is that period right, and does the law ask for it?
- Backups are overwritten within 35 days. That is the plan for the servers, which don't exist yet.

{{answer account.yaml; retention.yaml}}

## Legal 3. What is stored, why, and for how long

"As long as the account" means until the account is deleted. Every other period starts with the entry itself, or when it expires. A nightly job does the deleting, so 1 day can turn into a little over 2.

{{retention}}

Please look at these points:

- **The specification contradicts itself** about the legal basis of at least ten fields. We follow its sheet on data management: contract for account data, explicit consent for everything about health (D-62).
- **Year of birth, sex, time zone and the time a user has** are stored together with health information, so our table names explicit consent. The specification says contract. So does the draft privacy notice, but it names no basis for sex.
- **Earlier answers.** When users change what they said about their sex or their time, we keep the earlier answer for 12 months. Is it right to keep an earlier answer about sex, although nothing uses it (P-161)?
- **Counts of sign-in attempts** stand under "Nothing personal", because they hold the email and internet address only in scrambled form. Do you agree?
- **The specification doesn't list everything we store.** We added the time zone, earlier answers about oneself, the state of the account and of the plan, the minutes walked, the ratings around an SOS exercise, and the tone of the texts (D-66). The tables include them.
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
- **Nobody at Alice follows up,** not even after a Yes to the question about self-harm. The user sees the help list, and that is all. Does the law ask us to do more once we hold such an answer?

{{answer retention.yaml}}

## Legal 5. Privacy notice, terms and support pages

All texts are in [public-pages.md](public-pages.md). They are our drafts. What stands in square brackets is missing, mostly because the company isn't decided (P-32).

Please look at these points:

- **The privacy notice names everything that Alice and the browser store today.** Two things have to be added once they are decided: messages that people send us (Legal 10), and what the companies that run the servers and send the emails record (Legal 11).
- **Someone who has lost their old mailbox** can't change their address by themselves, because we first send a code to the old one. The support page has a gap there: what may we accept as proof that it's them (P-160)?

{{answer }}

## Legal 6. The note on exercise

Before each activity in the weekly plan that involves moving, users read:

> {{plan.yaml > exerciseDisclaimer > text}}

The page "Exercise and your health" in [public-pages.md](public-pages.md) says more. The clinical reviewer checks both as well. Someone who switches to a walk in the middle of another activity doesn't see the note (P-117).

{{answer plan.yaml > exerciseDisclaimer}}

## Legal 7. Age and sex

- **Alice is for people aged {{account.yaml > minimumAge}} and over.** We ask for the year of birth and store only that. If the year leaves it open, we ask "{{web features/onboarding/JoinPage.tsx: Have you already turned 18?}}" We don't check any proof. Someone who is too young sees the help list, and nothing is sent (D-30).
- **One exception:** sometimes we already have the email address when we ask for the age, mostly because someone tried to sign in before joining. If they are too young, we delete it at once. If that isn't possible, for example because they never confirmed it, the nightly job deletes it, and the screen says "{{web features/onboarding/JoinPage.tsx: Your email address and anything else that reached us will be gone within 3 days at the latest.}}" A finished account is never deleted because of a year that someone enters.
- **"{{web features/onboarding/AboutYouPage.tsx: What is your sex? (optional)}}"** has this explanation: "{{web features/onboarding/AboutYouPage.tsx: It doesn’t change your plan. It helps us check that Alice works well for everyone.}}" Nothing else uses the answer, so the data protection impact assessment has to justify it (D-43).

Please look at these points:

- **The year of birth is the only check.** Someone who is refused can go back and enter another year, so some users will be under {{account.yaml > minimumAge}}. Is that enough for an app like this?
- **What do we do when we learn that a user is under {{account.yaml > minimumAge}},** for example because they or a parent write to us? Nothing is planned yet (P-165).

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

- A code works once, for {{identity.yaml > code > validMinutes}} minutes and {{identity.yaml > code > tries}} tries. One address gets at most {{identity.yaml > limits > codesPerAddress > 1 > max}} codes in {{identity.yaml > limits > codesPerAddress > 1 > perMinutes}} minutes and {{identity.yaml > limits > codesPerAddress > 2 > max}} in a day.
- People are signed out after {{identity.yaml > session > idleDays}} days without use, and after {{identity.yaml > session > absoluteDays}} days in any case.

Alice fills in what stands in curly brackets.

{{emails}}

Please look at these points:

- **Two emails ask people to reply if something is wrong,** and nobody is named yet to read the replies (P-114). A reply can be the only sign that someone else has taken over an account, or that someone was forced to delete it. Who should read them, how fast, and how long may we keep them?
- **Every email names Alice.** Whoever can read the mailbox learns that the person uses it.

{{answer identity.yaml}}

## Legal 11. Risks that need your decision

These come from our [threat model](../THREAT_MODEL.md). Changes to the app alone can't settle them.

- **The police or a court demands data** (TM-18), for example about custody of a child. What the law demands, we have to hand over, also a Yes to the question about self-harm. Today, our [runbook](../RUNBOOK.md) says to give nothing and to ask the data protection contact, who isn't named yet. Who decides, do we tell the person, and is it enough that the privacy notice says "{{web features/public/PrivacyNoticePage.tsx: We may have to pass data on when the law requires it.}}"?
- **Someone close reads along** (TM-01, TM-02). Whoever can read a person's email can sign in as them, and Alice doesn't show it. They can even change the address, and then we have no way to give the account back. A browser stays signed in until the person signs out, for up to {{identity.yaml > session > idleDays}} days without use. We plan a list of devices and a choice for shared computers (P-146, P-147). Do they have to be there at launch?
- **Someone is forced to delete their account or to hand over the download** (TM-04). Support can stop a deletion for {{account.yaml > deletion > daysAfterRequest}} days, once somebody is named to do it. We can't prevent the rest, and nobody gets an email when the data is downloaded. Do we have to do more? The clinical reviewer is asked about help for people who suffer domestic abuse (Clinical 5).
- **One database system holds both email addresses and answers** (TM-15), in two parts with separate access. Its administrators could see both. Is that separate enough (D-15)?
- **Other companies would see traces** (TM-16): the server company internet addresses and which pages were opened, the email company addresses and the name Alice. What do the contracts have to say about that?

{{answer }}
