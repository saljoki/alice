<!-- Generated from config/. Don't edit it here, README.md says how to change it. -->

# Sign-off: clinical reviewer

**Alice in short.** Alice is a wellbeing app for adults in the UK, first as a website. New users answer 120 questions. Fixed rules turn the answers into a suggested plan of up to 3 activities a week, such as a walk, a meditation or some writing. Once a day, users can record their stress and mood. They can open a short breathing exercise (called SOS) or a list of help services at any time. Alice makes no diagnosis and uses no artificial intelligence. Nobody at Alice watches the answers.

**How to answer.** Write "approved", "change to ..." or a comment under each item, with your full name and the date. You can answer in a Word copy or by email with the number of the item. Alice won't open to the public before every item has an answer. If something that you approved has to change later, we ask you again. Codes such as D-38 or P-46 lead to our notes on [decisions](../DECISIONS.md) and [open problems](../PROBLEMS.md). You don't need them to answer. The other files that an item refers to stand at the end of the Word copy.

**Where to start.** Clinical 1 to 3 matter most: they are where someone in distress could get too little help. "The specification" is Alice's technical specification, version 0.1, which set most of these rules. We have no study for the rules in Clinical 1, 4 and 6. If you agree to them without one, please add a short reason. We have to record it.

## Clinical 1. The safety question

At the end of the first questions, everyone is asked:

> In the past two weeks, have you had thoughts of harming yourself, or that you’d be better off not here?

"The past two weeks" stands above it, and "Take your time. There is no right or wrong answer." below. The answers are Yes and No. In the overview of all questions, it is called "One important question".

- **After a Yes,** the help screen (Clinical 5) opens at once and stays until the user closes it. With "Continue", they go on to a normal plan (D-35).
- **Nobody is told, and nobody follows up.** Alice records that and when the help screen was shown. A No is not recorded as an answer, only that the question was answered.

Please look at these points:

- **It is the last of 120 questions,** as the specification says. Anyone who gives up earlier is never asked. We recommend moving it forward (D-36).
- **It is asked once,** on joining, and never again, not in week 4 or 8 either. If it moves forward, people who take more than 7 days to join are asked a second time.
- **After a Yes, no reminder stays on the home screen.** After a high questionnaire score (Clinical 2), one does for 28 days (P-113).
- **Without a connection,** a Yes still opens the help screen. But it is not on record until the user answers again (P-46).
- **Is it enough that Alice shows the help list after a Yes?** The lawyer is asked whether the law wants more (Legal 4).
- The wording is a draft from the specification, not a validated question.

We have no study for this rule. *Not agreed yet.* We have none for the question either. *Not agreed yet.*

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 2. High questionnaire scores

The help screen opens after either of these:

- **Anxiety in general** (STICSA trait form, range 21 to 84) of **43 or more**, as soon as that questionnaire is finished.
- **Perceived stress** (PSS-10, range 0 to 40) of **27 or more, 2 times in a row**.

After that, a card with the same message stays on the home screen for 28 days.

Please look at these points:

- **One very high stress score triggers nothing.** The questionnaire is repeated after 28 days at the earliest. Someone who scores 40 out of 40 on the first day gets no help message because of it (D-38).
- **A high score for anxiety at the moment** (STICSA state form) **triggers nothing either,** however high it is.
- The study behind the limit for anxiety (Van Dam and others, 2013, evidence E09) suggests 43. It compared diagnosed patients with students. Among people from the community, 43 marked 11.5 %.
- If the answers can't be sent, the user is offered the help list anyway.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 3. People with a high level of need

For Alice, someone has an elevated need when their perceived stress is 27 or more (of 40), or their anxiety at the moment is 44 or more (21 to 84).

**In this release, that changes nothing.** They get the same weekly plan as everyone else, plus the help messages. The eight-week Calm Programme that the specification foresees for them isn't ready (D-45).

The question for you: is that enough until the programme exists? Science is asked about the limits themselves (Science 6).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 4. Very high stress in the daily check-in

Users can rate their stress once a day from 0 ("None at all") to 10 ("As much as it gets"). The help screen opens when stress was **9 or more in 5 of the last 7 check-ins** (D-37). While that stays true, the card stays on the home screen, and the full help screen opens again at most every 7 days.

Please look at these points:

- **It can open from check-in number 5 on,** if all of them were that high.
- **It counts check-ins, not days.** With gaps between them, the last 7 can cover weeks, and the card stays although the entries are old (P-45).
- If the stress falls and then returns within 7 days, the user sees the card but not the full screen (P-35). The same happens if the connection breaks at the moment it should open (P-55).
- **Very low mood triggers nothing.** The specification has no rule for it.

We have no study for this rule. *Not agreed yet.*

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 5. The help message and the services

The screen is called "Talk to someone" and says:

> It sounds like things are hard right now. Talking to someone can really help, and here are some options. Alice will still be here alongside you.

| Service | What it says | Open | Button | Number |
|----------------|--------------------------------|--------------|------------------|--------------------|
| 999 | If you or someone else is in immediate danger. | 24 hours a day, every day | Call 999 | 999 |
| Samaritans | Talk to someone about anything that is troubling you. Free from any phone. | 24 hours a day, every day | Call 116 123 | 116123 |
| Shout | Text with a trained volunteer. Free and confidential. | 24 hours a day, every day | Text SHOUT to 85258 | 85258, with the word SHOUT |
| NHS 111 | Urgent mental health help in England, Scotland and Wales. Choose the mental health option. | 24 hours a day, every day | Call 111 | 111 |
| Lifeline | Crisis helpline for people in Northern Ireland. | 24 hours a day, every day | Call 0808 808 8000 | 08088088000 |

The same list stands on the screen for people under 18, who can't join. Once we publish a corrected number, everyone with a connection sees it within about 10 minutes. Without a connection, Alice shows the list it last had.

In the copy of their data that users can download, each occasion is explained like this:

- After Clinical 1: "You answered yes to the safety question, so Alice showed you where to find support."
- After Clinical 4: "Your stress was very high in most of your recent check-ins, so Alice showed you where to find support."
- After Clinical 2: "A questionnaire pointed to a high level of stress or anxiety, so Alice showed you where to find support."
- After Clinical 6: "You opened the help screen."

Please look at these points:

- **Before launch, someone has to call or text each number once.**
- The message says "things are hard right now" also to someone who only wanted to look at the list (P-38).
- **There is no service for young people,** such as Childline (P-39). Under-18s see this list when they are refused. Nobody checks the year of birth, so some of them will use Alice anyway.
- **There is no service for domestic abuse** (P-39), and no button to leave Alice quickly. A partner or parent who reads along is the likeliest danger that our [threat model](../THREAT_MODEL.md) found.
- **People in distress may answer our emails.** Our [runbook](../RUNBOOK.md) says to send them these numbers first and to tell you the same day. Is that right? Nobody is named yet to read the replies (P-114).
- NHS 111 is described for England, Scotland and Wales, and Lifeline covers Northern Ireland. Alice doesn't ask where people are (D-40).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 6. The help button

"I need more help" stands on every screen, also during the questions and activities, and opens the list from Clinical 5. It works without a connection. When someone is signed in, Alice records that they used it. Nobody is told.

Please look at this point: people who have withdrawn their consent can still open the list, but that is not recorded (P-34).

We have no study for the button. *Not agreed yet.*

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 7. Meditation for people with higher anxiety

People whose anxiety in general is 40 or more (STICSA trait form, 21 to 84) always get "Breathing meditation" in its short version: 10 minutes with open eyes. Others who have the time get 20 minutes, with their eyes closed if they like (D-70).

Please look at these points:

- **Loving-kindness meditation is not shortened,** although people sit still for it too, for up to 20 minutes, with eyes closed if they like (P-44).
- The reason for the rule is a review of unwanted effects of meditation (Farias and others, 2020, evidence E27). It found them in 8.3 % of people on average: 3.7 % in experiments and 33.2 % in observational studies.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 8. Breathing exercises

Three exercises, each in the weekly plan and as a short SOS exercise that anyone can start at any time:

- **Box breathing:** "Breathe in, hold, breathe out and hold, each for the same time." One round is "Breathe in" 4, "Hold" 4, "Breathe out" 4, "Hold" 4 seconds, about 3.8 rounds a minute. 5 minutes in the weekly plan, 3 minutes as SOS.
- **Cyclic sighing:** "Two breaths in through your nose, then one long breath out." One round is "Breathe in" 3, "And a little more" 1, "Long breath out" 6 seconds, about 6 rounds a minute. 5 minutes in the weekly plan, 3 minutes as SOS.
- **Resonance breathing:** "Slow, even breaths, about six a minute." One round is "Breathe in" 5, "Breathe out" 5 seconds, about 6 rounds a minute. 10 or 20 minutes in the weekly plan, 3 minutes as SOS.

Before and after SOS, users can rate their stress if they want to. Who gets which exercise first is in Science 10.

Please look at these points:

- **The seconds for cyclic sighing are ours.** The specification describes the pattern but gives no numbers. For box breathing, it gives 4 seconds as an example.
- **SOS shows no warning.** In the weekly plan, each exercise has the line "If you feel dizzy or uncomfortable, stop and breathe normally." Box breathing adds that a hold can be skipped. SOS shows neither (P-56, P-112).
- The 3 minutes for SOS are our choice. The specification allows 1 to 5.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 9. Stopping an activity

"Pause or stop" pauses any activity and says: "Take all the time you need. If this doesn’t feel right today, you can switch or stop." (D-59). The user can then choose:

- "Just walk instead"
- "A breathing timer instead"
- "Talk to someone", which opens the help list
- "Carry on" or "End here"

Alice doesn't ask for a reason, and nobody is told.

Please look at this point: these two replacements start at once, without a warning. The walk doesn't show the note on exercise (Clinical 11), and the breathing timer doesn't show the line about feeling dizzy (Clinical 8, P-117).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 10. The instructions for each activity

All instructions are in [activities.md](activities.md), as users read them. We wrote them, and nobody with clinical training has checked them. Please look for anything that could harm or upset someone, mainly in the two sitting meditations and in expressive writing.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Clinical 11. The note on exercise

Before each activity in the weekly plan that involves moving, users read:

> Go at a pace that feels comfortable and stop if you feel unwell, dizzy or in pain. If you have a health condition, are pregnant, or haven’t been active for a while, check with your GP or another health professional first.

A longer page, "Exercise and your health", is in [public-pages.md](public-pages.md). Legal is asked about both as well (Legal 6). Someone who switches to a walk in the middle of another activity doesn't see the note (P-117).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**
