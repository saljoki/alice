<!-- Generated from config/. Don't edit it here, README.md says how to change it. -->

# Sign-off: legal reviewer

**Alice in short.** Alice is a wellbeing app for adults in the UK, first as a website. New users answer 120 questions. Fixed rules turn the answers into a suggested plan of up to 3 activities a week, such as a walk, a meditation or some writing. Once a day, users can record their stress and mood. They can open a short breathing exercise (called SOS) or a list of help services at any time. Alice makes no diagnosis and uses no artificial intelligence. Nobody at Alice watches the answers.

**How to answer.** Write "approved", "change to ..." or a comment under each item, with your full name and the date. You can answer in a Word copy or by email with the number of the item. Alice won't open to the public before every item has an answer. If something that you approved has to change later, we ask you again. Codes such as D-38 or P-46 lead to our notes on [decisions](../DECISIONS.md) and [open problems](../PROBLEMS.md). You don't need them to answer. The other files that an item refers to stand at the end of the Word copy.

**Where to start.** Legal 1 to 4 decide what Alice may store at all, and Legal 11 lists the risks that only you can judge. Alice handles health information, so the law asks for more than this list. These also have to exist before real people use Alice (L-5 and L-6 in our [plan](../PLAN.md)):

- the name and address of the company that publishes Alice, which is not decided yet
- a written opinion on whether Alice is a medical device
- the data protection impact assessment, and a decision on a data protection officer. Our [threat model](../THREAT_MODEL.md) lists who could harm users, and how
- contracts with the companies that run the servers and send the emails, and the fee to the Information Commissioner's Office
- procedures for a data breach, for requests about data and for complaints. Our drafts are in the [runbook](../RUNBOOK.md)

## Legal 1. What users agree to

Before anything else, users see "Your data, your choice" with the first two of these boxes. Neither is ticked in advance. The third is for the later mobile app: the website sends no reminders, so it doesn't ask.

**Use of my data to run Alice** (needed to use Alice, version `service-draft-1`)

"Alice uses my answers, check-ins and activities to build my plan and run the app. My data is never sold or shared with others for their own use."

**Use of my health information** (needed to use Alice, version `health-draft-1`)

"Some of my answers are about stress, anxiety and wellbeing, which counts as health information. I agree that Alice uses them to suggest activities and to point me to help. I can change my mind at any time in settings."

**Reminders** (optional, version `reminders-draft-1`)

"Alice may send me one gentle reminder a day at a time I choose."

Each choice is stored with its version, the way it was given and the time. Earlier entries are never overwritten (D-32).

Please look at these points:

- **When a text changes, nobody is asked again.** People who agreed to the earlier version simply carry on (P-111). The draft terms promise otherwise.
- Consent to research, which the specification asks for, is left out because nothing uses it (D-34).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 2. Withdrawing consent and deleting the account

- **Withdrawing one of the two required consents** locks Alice at once. Only help, the SOS exercises, the data download, the deletion and a way to agree again stay open. Without a new consent, everything is deleted after 30 days (D-33). An email says so (Legal 10), because anyone at an open browser could have done it.
- **Deleting the account** locks it at once too. Everything is deleted 28 days later. We promise 30, which leaves time to repeat a deletion that failed.
- **A sign-up that broke off** waits for 1 day. After that, the next nightly job deletes it.
- **An account nobody uses:** after 24 months without a visit, we send an email. 30 days after that, the account is deleted, unless the person has signed in again.
- **What stays:** the record of what the user agreed to, and the note that the account was deleted, for 6 years. Is that period right, and does the law ask for it?
- Backups are overwritten within 35 days. That is the plan for the servers, which don't exist yet.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 3. What is stored, why, and for how long

"As long as the account" means until the account is deleted. Every other period starts with the entry itself, or when it expires. A nightly job does the deleting, so 1 day can turn into a little over 2.

**Health information (basis: explicit consent)**

| What | Kept for | Then |
|--------------------------------------------------|------------------------|--------------------------|
| Your account and what you told us about yourself | as long as the account | Deleted |
| What you told us about yourself before you changed it. Answers that stayed the same are empty | 12 months | Deleted |
| Your daily stress and mood, to show your trend, adjust suggestions and notice when to offer help | 12 months | Replaced by weekly averages |
| Weekly averages of check-ins older than 12 months | as long as the account | Deleted |
| When and why Alice showed you where to find support | as long as the account | Deleted |
| Which parts of Alice you used, to find out what works | 12 months | Counted per day without you in it, then deleted |
| Which set of questionnaires you finished last, and when the next one opens | as long as the account | Deleted |
| Answers to a questionnaire you haven’t finished yet | 1 day | Deleted once you can no longer continue the questionnaire |
| Which questionnaires you answered, when, and your answers | 12 months | Your answers are deleted. That you answered, and your scores, are kept |
| The scores worked out from your answers, to suggest a plan and to point you to help | as long as the account | Deleted |
| Which plan Alice suggested to you, why, and what you answered | as long as the account | Deleted |
| The plan settings you chose, and when you changed them | as long as the account | Deleted |
| Whether you follow the weekly plan, and since when | as long as the account | Deleted |
| The weeks of your plan | as long as the account | Deleted |
| The activities in each week of your plan, and why each one was picked | as long as the account | Deleted |
| When you used an SOS exercise, and how you felt before and after | as long as the account | Deleted |
| The programmes you started, and how far you got | as long as the account | Deleted |
| When you turned down an extra programme, so that we don’t ask again too soon | as long as the account | Deleted |

**Other personal data (basis: legal obligation)**

| What | Kept for | Then |
|--------------------------------------------------|------------------------|--------------------------|
| Proof that your account was deleted | as long as the account, and 6 years after | Deleted |
| What you agreed to and when, as proof | as long as the account, and 6 years after | Deleted |

**Other personal data (basis: contract)**

| What | Kept for | Then |
|--------------------------------------------------|------------------------|--------------------------|
| When we told you that your unused account will be deleted | as long as the account | Deleted, also as soon as you use Alice again |
| Your email address, to sign you in and to contact you about your account | as long as the account | Deleted |
| Where you are signed in, and when you last used Alice there | 90 days | Deleted |
| The code we emailed you to sign in or to change your address | 1 day | Deleted |
| Your confirmed email address, until you finish signing up | 1 day | Deleted |
| The activities you did, for how long, and how you rated them | as long as the account | Deleted |
| The programme sessions you finished | as long as the account | Deleted |

**Nothing personal**

| What | Kept for | Then |
|--------------------------------------------------|------------------------|--------------------------|
| Which database changes have been applied | without a limit | Kept |
| Counts sign-in attempts to stop abuse, without a readable email or IP address | 1 day | Deleted |
| How often each part of Alice was used per day, by everyone together | without a limit | Kept |

Please look at these points:

- **The specification contradicts itself** about the legal basis of at least ten fields. We follow its sheet on data management: contract for account data, explicit consent for everything about health (D-62).
- **Year of birth, sex, time zone and the time a user has** are stored together with health information, so our table names explicit consent. The specification says contract. So does the draft privacy notice, but it names no basis for sex.
- **Earlier answers.** When users change what they said about their sex or their time, we keep the earlier answer for 12 months. Is it right to keep an earlier answer about sex, although nothing uses it (P-161)?
- **Counts of sign-in attempts** stand under "Nothing personal", because they hold the email and internet address only in scrambled form. Do you agree?
- **The specification doesn't list everything we store.** We added the time zone, earlier answers about oneself, the state of the account and of the plan, the minutes walked, the ratings around an SOS exercise, and the tone of the texts (D-66). The tables include them.
- **The help records** are deleted with the account. The specification proposes to keep them for 3 years. We found no confirmed basis for that (D-63).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 4. Records about help

Each time Alice shows the help screen to someone with an account, it stores when and why. That way we can check that it works (D-65).

- **Yes to the question about self-harm** (Clinical 1): stored as the reason. A No is not stored, only that the question was answered (D-41). So whoever sees both can tell that the answer was No.
- **High questionnaire scores** (Clinical 2): stored with these scores.
- **Very high stress in the check-in** (Clinical 4): stored with the latest stress ratings, 7 at most.
- **The help button** (Clinical 6): stored with the screen it was opened from.

Please look at these points:

- The specification says that these records hold "no content". Ours hold the scores and ratings above (P-37).
- If someone has withdrawn consent and opens the help list, we store nothing (P-34). Is that right?
- **Nobody at Alice follows up,** not even after a Yes to the question about self-harm. The user sees the help list, and that is all. Does the law ask us to do more once we hold such an answer?

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 5. Privacy notice, terms and support pages

All texts are in [public-pages.md](public-pages.md). They are our drafts. What stands in square brackets is missing, mostly because the company isn't decided (P-32).

Please look at these points:

- **The privacy notice names everything that Alice and the browser store today.** Two things have to be added once they are decided: messages that people send us (Legal 10), and what the companies that run the servers and send the emails record (Legal 11).
- **Someone who has lost their old mailbox** can't change their address by themselves, because we first send a code to the old one. The support page has a gap there: what may we accept as proof that it's them (P-160)?

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 6. The note on exercise

Before each activity in the weekly plan that involves moving, users read:

> Go at a pace that feels comfortable and stop if you feel unwell, dizzy or in pain. If you have a health condition, are pregnant, or haven’t been active for a while, check with your GP or another health professional first.

The page "Exercise and your health" in [public-pages.md](public-pages.md) says more. The clinical reviewer checks both as well. Someone who switches to a walk in the middle of another activity doesn't see the note (P-117).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 7. Age and sex

- **Alice is for people aged 18 and over.** We ask for the year of birth and store only that. If the year leaves it open, we ask "Have you already turned 18?" We don't check any proof. Someone who is too young sees the help list, and nothing is sent (D-30).
- **One exception:** sometimes we already have the email address when we ask for the age, mostly because someone tried to sign in before joining. If they are too young, we delete it at once. If that isn't possible, for example because they never confirmed it, the nightly job deletes it, and the screen says "Your email address and anything else that reached us will be gone within 3 days at the latest." A finished account is never deleted because of a year that someone enters.
- **"What is your sex? (optional)"** has this explanation: "It doesn’t change your plan. It helps us check that Alice works well for everyone." Nothing else uses the answer, so the data protection impact assessment has to justify it (D-43).

Please look at these points:

- **The year of birth is the only check.** Someone who is refused can go back and enter another year, so some users will be under 18. Is that enough for an app like this?
- **What do we do when we learn that a user is under 18,** for example because they or a parent write to us? Nothing is planned yet (P-165).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 8. What we record about the use of Alice

We store these events with the internal number of the account, never with a name, an email address or anything the user typed. How long we keep them is in Legal 3. Reports hide groups of fewer than 10 people.

| What is recorded | About health | Stored with it |
|----------------------------------|------------|------------------------------------------------------|
| Started to join |  |  |
| Finished joining |  | how long it took |
| Finished a questionnaire |  | which questionnaire, how long it took |
| Saw a suggested plan | yes | type of plan, pace, focus, extra programme, version of the rules |
| Accepted it |  |  |
| Changed the plan | yes | before, after |
| Changed the type of plan | yes | before, after, by the user or by our suggestion |
| Got a new suggestion | yes | reason |
| Changed the days or minutes |  | days a week, minutes a day |
| Checked in |  |  |
| Opened SOS | yes | screen it was opened from |
| Finished an SOS exercise | yes | which exercise, stress before, if given, stress after, if given |
| Started an activity |  | which activity |
| Finished an activity |  | which activity, how long it took |
| Rated an activity |  | which activity, rating from 1 to 5 |
| Started a session of a programme (later releases) | yes | which session |
| Finished a session of a programme (later releases) | yes | which session |
| Finished writing. The text itself is never sent |  | type of writing |

Events about health are marked, so that they can be left out when someone works with the data. Does the consent in Legal 1 cover this use? Its text says "to build my plan and run the app".

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 9. The download of one's own data

Users can download everything we hold about them: answers, results, plans, check-ins and the records about help, with explanations (D-64). They have to have signed in within the last 10 minutes.

Please look at this point: the specification wants no diagnostic wording anywhere, not even in the download. The screens of Alice keep to that. But the download has to name the results that we store, for example "Anxiety" or "Neuroticism" (P-116).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 10. Signing in, and the emails we send

There are no passwords. Users type a code that we email to them.

- A code works once, for 10 minutes and 5 tries. One address gets at most 3 codes in 15 minutes and 10 in a day.
- People are signed out after 30 days without use, and after 90 days in any case.

Alice fills in what stands in curly brackets.

Subject: **Your sign-in code for Alice**

> Hello,
>
> Your code for Alice is {code}
>
> Type it into the page where you asked for it. It works once, for {minutes} minutes.
>
> If you didn’t ask for this code, you can ignore this email. Never give the code to anyone.

Subject: **Confirm your new email address for Alice**

> Hello,
>
> Your code to use this address with Alice is {code}
>
> Type it into the page where you asked for it. It works once, for {minutes} minutes.
>
> If you didn’t ask for this code, you can ignore this email. Never give the code to anyone.

Subject: **Your email address for Alice has changed**

> Hello,
>
> Your Alice account now uses a different email address, and this one no longer signs you in. You were signed out on your other devices.
>
> If this wasn’t you, reply to this email straight away.

Subject: **Your Alice account will be deleted in 30 days**

> Hello,
>
> You haven’t used Alice for a long time. We don’t keep data longer than we need it, so your account and everything in it will be deleted in 30 days. We only keep a record of what you agreed to and a note that your account was deleted, because the law asks us to be able to show both.
>
> To keep your account, sign in once before then. If you no longer need it, you don’t have to do anything.

Subject: **Your Alice account will be deleted**

> Hello,
>
> You asked us to delete your Alice account. It is locked now, and your data will be deleted within 30 days. We only keep a record of what you agreed to and a note that your account was deleted, because the law asks us to be able to show both.
>
> If you didn’t ask for this, reply to this email straight away.

Subject: **You withdrew your consent**

> Hello,
>
> You withdrew a consent that Alice needs, so your account is locked and we have stopped using your data. In 30 days, your account and everything in it will be deleted. We only keep a record of what you agreed to and a note that your account was deleted, because the law asks us to be able to show both.
>
> If you change your mind, or this wasn’t you, sign in before then and agree again. Everything will be where you left it. If this wasn’t you, also choose “Sign out on all devices” in your account settings.

Please look at these points:

- **Two emails ask people to reply if something is wrong,** and nobody is named yet to read the replies (P-114). A reply can be the only sign that someone else has taken over an account, or that someone was forced to delete it. Who should read them, how fast, and how long may we keep them?
- **Every email names Alice.** Whoever can read the mailbox learns that the person uses it.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Legal 11. Risks that need your decision

These come from our [threat model](../THREAT_MODEL.md). Changes to the app alone can't settle them.

- **The police or a court demands data** (TM-18), for example about custody of a child. What the law demands, we have to hand over, also a Yes to the question about self-harm. Today, our [runbook](../RUNBOOK.md) says to give nothing and to ask the data protection contact, who isn't named yet. Who decides, do we tell the person, and is it enough that the privacy notice says "We may have to pass data on when the law requires it."?
- **Someone close reads along** (TM-01, TM-02). Whoever can read a person's email can sign in as them, and Alice doesn't show it. They can even change the address, and then we have no way to give the account back. A browser stays signed in until the person signs out, for up to 30 days without use. We plan a list of devices and a choice for shared computers (P-146, P-147). Do they have to be there at launch?
- **Someone is forced to delete their account or to hand over the download** (TM-04). Support can stop a deletion for 28 days, once somebody is named to do it. We can't prevent the rest, and nobody gets an email when the data is downloaded. Do we have to do more? The clinical reviewer is asked about help for people who suffer domestic abuse (Clinical 5).
- **One database system holds both email addresses and answers** (TM-15), in two parts with separate access. Its administrators could see both. Is that separate enough (D-15)?
- **Other companies would see traces** (TM-16): the server company internet addresses and which pages were opened, the email company addresses and the name Alice. What do the contracts have to say about that?

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**
