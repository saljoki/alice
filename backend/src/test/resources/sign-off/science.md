# Sign-off: science

{{include in-short.md}}

{{include how-to-answer.md}}

**Where to start.** Science 1 to 5 matter most. Without the permissions and the exact wording in Science 1, Alice can't be used at all. "The specification" is Alice's technical specification, version 0.1, with its spreadsheet. The values below started as a copy of it, and what we added or changed is marked. "Our choice" means that the specification says nothing about it.

## Science 1. Questionnaires: permission and exact wording

{{licences}}

We need two things for each questionnaire of others: a written permission for commercial use (L-3) and the exact wording from its owner (L-2). Until then, testers see short labels of our own instead of the questions.

Please look at these points:

- **We found no permission for STICSA.** The specification calls it free, but its authors hold the copyright, and we found nothing about commercial use.
- **What replaces PSS-10 if permission is refused?** Alice would lose its main measure of progress and part of the help message for high scores (Clinical 2).

{{answer questionnaires/active_days.yaml; questionnaires/fitness.yaml; questionnaires/loneliness.yaml; questionnaires/pss10.yaml; questionnaires/sticsa_state.yaml; questionnaires/sticsa_trait.yaml; questionnaires/mini_ipip.yaml; questionnaires/ryff42.yaml}}

## Science 2. How the answers are scored

The numbers are the positions of the questions in the original questionnaire. **R** means reversed: the highest answer counts as the lowest. The instructions are our own words.

**We could check these keys only through search results,** because the original pages were blocked where we work (P-33). Please compare them with the forms from the owners. Above all:

- **Ryff: 21 reversed questions, among them number 8.** The key that is copied most often online has 20 and leaves out number 8. That would move Environmental mastery by up to 5 points.
- **Ryff: the labels of the answers in the middle** are not confirmed.
- PSS-10 is the only questionnaire for which the specification lists the reversed questions.

{{scoring}}

{{answer questionnaires/active_days.yaml; questionnaires/fitness.yaml; questionnaires/loneliness.yaml; questionnaires/pss10.yaml; questionnaires/sticsa_state.yaml; questionnaires/sticsa_trait.yaml; questionnaires/mini_ipip.yaml; questionnaires/ryff42.yaml}}

## Science 3. What we ask, and when

{{occasions}}

- An occasion opens every {{assessment.yaml > daysBetweenOccasions}} days, counted from the first PSS-10 (D-52). Personality and anxiety in general are never asked again.
- Every question must be answered, and nothing is estimated (D-42). A questionnaire that was left half finished can be continued for {{assessment.yaml > resumeWithinHours}} hours. Then it starts again.
- If joining takes more than {{assessment.yaml > occasions > onboarding > sticsa_state > askAgainAfterDays}} days, anxiety at the moment is asked again. A PSS-10 counts for {{assessment.yaml > reuseForDays > pss10}} days.

Please look at these points:

- **We left out 35 questions of the specification,** because nothing in this release uses them: imagery (16), competitiveness (12), life areas (5), height and weight (2), and also the preferences and the main goal (D-43). This needs an explicit yes.
- Someone who misses all of week 8 (days 56 to 83) gets only the monthly stress questions afterwards. Their focus is never checked again (P-47).

{{answer assessment.yaml}}

## Science 4. The evidence behind each rule

Each entry needs a signature: does the source support the claim, and does the claim support what we use it for? We compared the details of the sources with search results only, because the pages themselves are blocked where we work. Please look at these points first:

- **E11 has no source.** It covers limits that the specification sets by estimate. The level of need, the gentler pace, the focus and new suggestions all rest partly on it.
- **E12, E14 and E20 are used for more than they list.** The specification doesn't name "Just walk" for E12 and E14, or "Three quick prompts" for E20.
- **E09** compared diagnosed patients with students, not with the general public.
- **E17** tested five minutes a day for a month, not a single use as in SOS.
- **E18** covers training with a device that shows the heartbeat. Alice has none.
- **E24** is about advertising, not about wellbeing texts. It covers personality only, but more than half of the rules for the tone follow the wellbeing results (Science 14).
- **E27:** about 8 % is an average, of 3.7 % in experiments and 33.2 % in observational studies.

"Fit" is the rating from the specification: how directly the source speaks about what Alice does.

{{evidence}}

{{answer }}

## Science 5. Values without evidence

The specification asks for evidence for every rule and measure (principle P1). For these we have none. Please name a source, or agree that none is needed. The reasons are our suggestions.

- **Daily stress:** a single slider. It shows users their own days, triggers help (Clinical 4) and has a small say in the choice of activities (Science 9 and 11). {{exemption evidence.yaml > others > M01}}
- **Daily mood:** a single slider that only shows users their own days. {{exemption evidence.yaml > others > M02}}
- **Age:** only checks that people are adults. {{exemption evidence.yaml > others > M17}}
- **Sex:** optional, and changes nothing for the user. {{exemption evidence.yaml > others > M18}}
- **Days and minutes a user has:** a wish, not a measurement. {{exemption evidence.yaml > others > M19}}
- **How many activities follow from that time** (Science 8): a design choice. {{exemption allocation.yaml > timeCommitment}}
- **Perceived fitness:** our own question. It only chooses a breathing exercise (Science 10). {{exemption questionnaires/fitness.yaml}}
- **How a week is put together** (Science 8): a design choice. {{exemption evidence.yaml > others > D-46}}
- **Learning from ratings** (Science 9): a design choice. {{exemption evidence.yaml > others > D-47}}

The clinical reviewer is asked about the safety rules without evidence (Clinical 1, 4 and 6).

{{answer }}

## Science 6. The level of need

| Level | When |
|------------|----------------------------------------|
| Elevated | Perceived stress {{allocation.yaml > needBand > elevatedPerceivedStressAtLeast}} or more (of 40), or anxiety at the moment {{allocation.yaml > needBand > elevatedStateAnxietyAtLeast}} or more (21 to 84) |
| Moderate | Otherwise, perceived stress {{allocation.yaml > needBand > moderatePerceivedStressAtLeast}} or more |
| Low | Everyone else |

In this release, the level is stored but changes nothing (D-45).

Please look at these points:

- The authors of PSS-10 publish no official limits, so these bands are a convention (evidence E10).
- **{{allocation.yaml > needBand > elevatedStateAnxietyAtLeast}} for anxiety at the moment is a starting value** from the specification: about the average of the general public plus one standard deviation. We found no published limit for this form.

{{answer allocation.yaml > needBand}}

## Science 7. The focus of the plan

- **Move:** {{allocation.yaml > focusArea > moveActiveDaysAtMost}} or fewer active days in the past 7.
- **Connect:** loneliness of {{allocation.yaml > focusArea > connectLonelinessAtLeast}} or more (3 to 9), or positive relations of {{allocation.yaml > focusArea > connectPositiveRelationsAtMost}} or less (7 to 42).
- **Calm:** when neither applies. Move and Connect can apply together.

Please look at these points:

- A loneliness of 6 or more is a convention among researchers, not part of the questionnaire. For 0 or 1 active days, we found no source at all. The specification presents both as part of the scales.
- **Connect has little to offer yet:** only loving-kindness meditation, and gratitude journalling for some. No activity involves another person (D-44).

{{answer allocation.yaml > focusArea}}

## Science 8. The weekly plan

Users say how many days a week they have ({{account.yaml > daysPerWeek > min}} to {{account.yaml > daysPerWeek > max}}) and how many minutes on such a day ({{account.yaml > minutesPerDay > min}} to {{account.yaml > minutesPerDay > max}}, in steps of {{account.yaml > minutesPerDay > step}}). They get one activity for each day, but at most {{plan.yaml > week > maxSlots}} a week, in this order (D-46, our choice):

{{slots}}

The two rows that combine Calm with another focus can't come up at the moment. Calm is part of every week anyway.

- **With one day a week** and two focus areas, the two take turns.
- **The length** is the longest version that fits the time. With less than {{plan.yaml > length > shortestBelowMinutes}} minutes, it is the shortest (D-48).
- **The first week** starts when the user accepts the plan. If fewer than {{plan.yaml > week > firstWeekMinDays}} days are left before Monday, the first plan runs for an extra week.
- No activity comes twice in a week, and last week's activities only return if nothing else counts as the same (Science 11).
- What wasn't done is not carried over. Users can swap or skip everything. To swap, Alice offers what counts as the same, or all activities if there are fewer than two of them (D-49).
- "{{activity plan.yaml > extraPillars > 1 > activity}}" also counts as {{Words plan.yaml > extraPillars > 1 > pillar}} for people with {{words plan.yaml > extraPillars > 1 > when}}.
- An activity that was finished without a connection still counts if it arrives within {{plan.yaml > lateSyncDays}} days.
- If the time is missing, Alice assumes {{allocation.yaml > timeCommitment > whenNotGiven > daysPerWeek}} days of {{allocation.yaml > timeCommitment > whenNotGiven > minutesPerDay}} minutes.

{{answer plan.yaml; allocation.yaml > timeCommitment; account.yaml}}

## Science 9. Learning from ratings

After each activity, users can rate it from 1 to 5. "{{web features/player/Rating.tsx: 1 is not for me, 5 is just right. It helps Alice choose your next activities.}}" The same history always leads to the same plan, nothing is random (D-47, our choice).

1. Activities the user hasn't had yet come first.
2. After that, the highest score wins. In a tie, it is the one that hasn't been planned for longest. The score is the average of all ratings and {{plan.yaml > learning > startingRatings}} starting ratings of {{plan.yaml > learning > startingRating}}, or of {{plan.yaml > learning > startingRatingWhenRecommended}} if the activity suits the user especially (Science 11).
3. After {{plan.yaml > learning > stressAfterCompletions}} completions, the user's stress counts too. If it was lower on the day after the activity, on average, the score rises by that difference, otherwise it falls. The most it can move is {{plan.yaml > learning > stressLimit}}. Check-ins count for {{plan.yaml > learning > checkinsConsidered}} days.
4. Below a score of {{plan.yaml > learning > minimumScore}}, Alice no longer plans the activity by itself. If nothing else that counts as the same is left, a Calm activity takes its place. The user can still pick the dropped one.

Please look at these points:

- "After 3 completions" can be read in two ways. We count only those with a check-in on that day and on the next (P-41).
- An activity that was planned but never done no longer counts as new (P-48).

{{answer plan.yaml}}

## Science 10. Which breathing exercise and which kind of writing

**Breathing** (D-50). The first line that fits decides. Users can always pick another one.

1. "{{activity plan.yaml > breathing > box}}" with an anxiety at the moment of {{allocation.yaml > breathing > boxStateAnxietyAtLeast}} or more, or in general of {{allocation.yaml > breathing > boxTraitAnxietyAtLeast}} or more (both 21 to 84).
2. "{{activity plan.yaml > breathing > resonance}}" with a perceived fitness of {{allocation.yaml > breathing > resonanceFitnessAtMost}} or less (1 to 7).
3. "{{activity plan.yaml > breathing > cyclic_sighing}}" for everyone else.

The SOS exercise that Alice suggests follows the same order. Before someone has answered the questions, it is the last of them: "{{activity plan.yaml > sos > box}}", "{{activity plan.yaml > sos > resonance}}", "{{activity plan.yaml > sos > cyclic_sighing}}".

**Writing** (D-51). The kind with the most points wins. Personality runs from 4 to 20, wellbeing from 7 to 42.

- **"{{activity plan.yaml > journalling > expressive}}":** 2 points for openness of {{allocation.yaml > journalling > expressiveOpennessAtLeast}} or more together with neuroticism of {{allocation.yaml > journalling > expressiveNeuroticismAtMost}} or less.
- **"{{activity plan.yaml > journalling > gratitude}}":** 1 point each for neuroticism of {{allocation.yaml > journalling > gratitudeNeuroticismAtLeast}} or more, positive relations of {{allocation.yaml > journalling > gratitudePositiveRelationsAtMost}} or less, and self-acceptance of {{allocation.yaml > journalling > gratitudeSelfAcceptanceAtMost}} or less.
- **"{{activity plan.yaml > journalling > best_possible_self}}":** 1 point each for purpose in life of {{allocation.yaml > journalling > bestSelfPurposeAtMost}} or less and personal growth of {{allocation.yaml > journalling > bestSelfGrowthAtMost}} or less. It wins a tie with conscientiousness of {{allocation.yaml > journalling > bestSelfFavouredConscientiousnessAtLeast}} or more.
- **"{{activity plan.yaml > journalling > brief_prompted}}":** 1 point each for conscientiousness of {{allocation.yaml > journalling > briefConscientiousnessAtMost}} or less and openness of {{allocation.yaml > journalling > briefOpennessAtMost}} or less. Also when nothing else has a point.

In any other tie, Alice starts with the first of these in the order above, and the user can switch to the others.

{{answer allocation.yaml > breathing; allocation.yaml > journalling}}

## Science 11. The activities, and who they suit especially

{{activities}}

The kind of writing that wins in Science 10 also counts as suiting the user especially, except for "{{activity plan.yaml > journalling > brief_prompted}}". That is why two kinds of writing have an empty fourth column.

What the words in that column mean, as far as Science 7 and 10 don't say it:

- **Low conscientiousness:** {{allocation.yaml > catalogueConditions > lowConscientiousnessAtMost}} or less (4 to 20).
- **Low self-acceptance:** {{allocation.yaml > catalogueConditions > lowSelfAcceptanceAtMost}} or less (7 to 42).
- **High daily stress:** {{allocation.yaml > catalogueConditions > highDailyStressAtLeast}} or more (0 to 10) on average over the last {{allocation.yaml > reallocation > dailyStressDays}} days. The specification gives no number, and **one single check-in is enough** (P-36).

The full instructions are in [activities.md](activities.md).

{{answer allocation.yaml > catalogueConditions; catalogue/flexible-plan.yaml; catalogue/sos.yaml}}

## Science 12. New suggestions, and rules that wait for a later release

**In this release,** Alice checks the focus again after the questions of weeks 4 and 8, and suggests a new plan only if the result differs from the plan the user has (D-53). The user decides.

**These values change nothing yet.** They belong to the eight-week Calm Programme, but the rules are already part of Alice, so they need an answer. You can also answer "approved for now, look again before the Calm Programme".

- **Suited to a programme:** conscientiousness of {{allocation.yaml > structureFit > conscientiousnessAtLeast}} or more (4 to 20). The specification calls 15 an average answer of "agree". That would be 16. The user also has to say that they would follow a programme. We don't ask that yet.
- **Gentler pace:** neuroticism of {{allocation.yaml > gentlerPace > neuroticismAtLeast}} or more (4 to 20), or anxiety in general of {{allocation.yaml > gentlerPace > traitAnxietyAtLeast}} or more (21 to 84).
- **Sessions a week** in the programme: {{allocation.yaml > timeCommitment > calmStandardSessions}}, or {{allocation.yaml > timeCommitment > calmGentlerSessions}} at the gentler pace. People with {{allocation.yaml > timeCommitment > gentlerDaysAtMost}} days a week or fewer always get the gentler pace. The weekly plan has at most {{allocation.yaml > timeCommitment > flexibleSessionsAtMost}}.
- **An early new suggestion** when perceived stress changes by {{allocation.yaml > reallocation > perceivedStressChangeAtLeast}} points or more, or the average daily stress of {{allocation.yaml > reallocation > dailyStressDays}} days by {{allocation.yaml > reallocation > dailyStressChangeAtLeast}} or more. After a No, Alice waits {{allocation.yaml > reallocation > waitDaysAfterDecline}} days.

{{answer allocation.yaml > reallocation; allocation.yaml > structureFit; allocation.yaml > gentlerPace}}

## Science 13. The daily check-in

"{{web features/home/CheckinCard.tsx: How is today?}}" with two sliders from 0 to 10:

- **Stress:** from "{{web features/home/CheckinCard.tsx: None at all}}" to "{{web features/home/CheckinCard.tsx: As much as it gets}}"
- **Mood:** from "{{web features/home/CheckinCard.tsx: Very low}}" to "{{web features/home/CheckinCard.tsx: Very good}}"

There is one check-in a day, and it can be changed until midnight. Users can't fill in earlier days (D-60). They see their own last 14 days as a curve. The website needs a connection for it (P-40). In the later mobile app, one that was made without a connection still counts if it arrives within {{checkin.yaml > lateSyncDays}} days.

{{answer checkin.yaml}}

## Science 14. The tone of the texts

Users don't see their results in Alice, only in the download of their data (Legal 9). But the results decide how some texts sound. Each text varies in one respect only (D-56). Help messages never vary.

{{tone}}

If several rules about contact with others fit, the first of these wins: low positive relations, low extraversion, high extraversion, high positive relations.

**Words that never appear in these texts.** An asterisk stands for any ending.

- **Clinical:** {{list tone.yaml > bannedWords > clinical}}
- **About personality:** {{list tone.yaml > bannedWords > traits}}
- **About failure:** {{list tone.yaml > bannedWords > failure}}
- **Pressure:** {{list tone.yaml > bannedWords > urgency}}
- **Assumptions about others:** {{list tone.yaml > bannedWords > assumptions}}

{{answer tone.yaml}}

## Science 15. The texts that depend on the answers

Each text has a neutral wording for everyone, followed by the versions for some people.

{{texts}}

**"Your style"** stands above the suggested plan, with up to three lines. The level of need and anxiety never lead to a line (D-55).

- Conscientiousness, high: "{{texts.yaml > style > clear_plan}}"
- Conscientiousness, low: "{{texts.yaml > style > room_to_choose}}"
- Focus Move: "{{texts.yaml > style > move}}"
- Focus Connect: "{{texts.yaml > style > connect}}"
- Focus Move and Connect: "{{texts.yaml > style > move_and_connect}}"
- Extraversion, high: "{{texts.yaml > style > outgoing}}"
- Extraversion, low: "{{texts.yaml > style > quiet_time}}"
- None of these: "{{texts.yaml > style > neutral}}"

**"{{web features/plan/OfferPage.tsx: Why this plan}}"** stands below it.

- Focus Move: "{{texts.yaml > why > move}}"
- Focus Connect: "{{texts.yaml > why > connect}}"
- Focus Calm: "{{texts.yaml > why > calm}}"
- When the plan fits the user's days: "{{texts.yaml > why > time}}"
- After week 4 or 8: "{{texts.yaml > why > latest_answers}}"
- Always: "{{texts.yaml > why > your_choice}}"
- Only with the Calm Programme, so not yet: "{{texts.yaml > why > programme}}"

Please look at this point: two of the texts have no place in Alice yet (P-115), the one after a longer break and the daily reminder. Reminders come with the mobile app.

{{answer texts.yaml}}

## Science 16. How values are changed

The specification says that all rules are data in its spreadsheet. We do it differently (D-16, D-17):

- **All values, texts and activities in these documents** are in text files that take the place of the spreadsheet. A change takes effect without a new version of the app, and every earlier state can be looked up.
- **The form of a rule** is program code. A new limit is a change of a value. A new kind of condition needs a developer.

{{answer }}
