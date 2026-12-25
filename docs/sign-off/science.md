<!-- Generated from config/. Don't edit it here, README.md says how to change it. -->

# Sign-off: science

**Alice in short.** Alice is a wellbeing app for adults in the UK, first as a website. New users answer 120 questions. Fixed rules turn the answers into a suggested plan of up to 3 activities a week, such as a walk, a meditation or some writing. Once a day, users can record their stress and mood. They can open a short breathing exercise (called SOS) or a list of help services at any time. Alice makes no diagnosis and uses no artificial intelligence. Nobody at Alice watches the answers.

**How to answer.** Write "approved", "change to ..." or a comment under each item, with your full name and the date. You can answer in a Word copy or by email with the number of the item. Alice won't open to the public before every item has an answer. If something that you approved has to change later, we ask you again. Codes such as D-38 or P-46 lead to our notes on [decisions](../DECISIONS.md) and [open problems](../PROBLEMS.md). You don't need them to answer. The other files that an item refers to stand at the end of the Word copy.

**Where to start.** Science 1 to 5 matter most. Without the permissions and the exact wording in Science 1, Alice can't be used at all. "The specification" is Alice's technical specification, version 0.1, with its spreadsheet. The values below started as a copy of it, and what we added or changed is marked. "Our choice" means that the specification says nothing about it.

## Science 1. Questionnaires: permission and exact wording

| Questionnaire | Questions | Permission | Exact wording |
|--------------------------------|--------------|--------------------------------------|----------------|
| Active days (single question by Milton and others) | 1 | Published research item. Permission to be confirmed (L-3). | **missing** |
| Perceived fitness (our own question) | 1 | Alice’s own question. Wording to be confirmed (L-2). | there |
| Three-Item Loneliness Scale | 3 | Permission to be confirmed (L-3). | **missing** |
| Perceived stress (PSS-10) | 10 | Copyrighted, and commercial use needs written permission through Mapi Research Trust (L-3). | **missing** |
| Anxiety at the moment (STICSA, state form) | 21 | Copyrighted by its authors. Written permission is needed (L-3). | **missing** |
| Anxiety in general (STICSA, trait form) | 21 | Copyrighted by its authors. Written permission is needed (L-3). | **missing** |
| Personality (Mini-IPIP) | 20 | Public domain, including commercial use. | there |
| Wellbeing (Ryff, 42 items) | 42 | Not openly licensed. Written permission from the author is needed (L-3). | **missing** |
| Safety question (our own) | 1 | Alice’s own question. Draft wording from the specification. | there |

We need two things for each questionnaire of others: a written permission for commercial use (L-3) and the exact wording from its owner (L-2). Until then, testers see short labels of our own instead of the questions.

Please look at these points:

- **We found no permission for STICSA.** The specification calls it free, but its authors hold the copyright, and we found nothing about commercial use.
- **What replaces PSS-10 if permission is refused?** Alice would lose its main measure of progress and part of the help message for high scores (Clinical 2).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 2. How the answers are scored

The numbers are the positions of the questions in the original questionnaire. **R** means reversed: the highest answer counts as the lowest. The instructions are our own words.

**We could check these keys only through search results,** because the original pages were blocked where we work (P-33). Please compare them with the forms from the owners. Above all:

- **Ryff: 21 reversed questions, among them number 8.** The key that is copied most often online has 20 and leaves out number 8. That would move Environmental mastery by up to 5 points.
- **Ryff: the labels of the answers in the middle** are not confirmed.
- PSS-10 is the only questionnaire for which the specification lists the reversed questions.

### Active days (single question by Milton and others)

About: "The past 7 days". Instruction: "Choose how many of these days you were active on." Answers: 0 days, 1 day, 2 days, 3 days, 4 days, 5 days, 6 days, 7 days.

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Active days in the past week | All | 0 to 7. Higher means more active. |

### Perceived fitness (our own question)

About: "Right now". Instruction: "Move the slider to where you feel you are." Answers: 1 ("Not fit at all") to 7 ("Very fit").

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| How fit you feel | All | 1 to 7. Higher means fitter. |

The exact wording:

1. How fit do you feel right now?

### Three-Item Loneliness Scale

About: "In general". Instruction: "Choose how often each of these applies to you." Answers: 1 "Hardly ever or never", 2 "Some of the time", 3 "Often".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Loneliness | All | 3 to 9. Higher means lonelier. |

### Perceived stress (PSS-10)

About: "The past month". Instruction: "Think back over the past month. For each line, choose how often it applied to you." Answers: 0 "Never", 1 "Almost never", 2 "Sometimes", 3 "Fairly often", 4 "Very often".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Perceived stress | 1, 2, 3, 4 R, 5 R, 6, 7 R, 8 R, 9, 10 | 0 to 40. Higher means more stress. |

### Anxiety at the moment (STICSA, state form)

About: "Right now". Instruction: "Answer for this moment, not for a typical day." Answers: 1 "Not at all", 2 "A little", 3 "Moderately", 4 "Very much so".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Anxiety, at the moment | All | 21 to 84. Higher means more anxiety. |
| Of which thoughts | 3, 4, 5, 9, 10, 11, 13, 16, 17, 19 | 10 to 40. Higher means more anxiety. |
| Of which body | 1, 2, 6, 7, 8, 12, 14, 15, 18, 20, 21 | 11 to 44. Higher means more anxiety. |

### Anxiety in general (STICSA, trait form)

About: "In general". Instruction: "Choose how often each of these is true for you in general." Answers: 1 "Almost never", 2 "Occasionally", 3 "Often", 4 "Almost always".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Anxiety, in general | All | 21 to 84. Higher means more anxiety. |
| Of which thoughts | 3, 4, 5, 9, 10, 11, 13, 16, 17, 19 | 10 to 40. Higher means more anxiety. |
| Of which body | 1, 2, 6, 7, 8, 12, 14, 15, 18, 20, 21 | 11 to 44. Higher means more anxiety. |

### Personality (Mini-IPIP)

About: "In general". Instruction: "Describe yourself as you generally are now, not as you wish to be in the future. Choose how accurately each statement describes you." Answers: 1 "Very inaccurate", 2 "Moderately inaccurate", 3 "Neither accurate nor inaccurate", 4 "Moderately accurate", 5 "Very accurate".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Extraversion | 1, 6 R, 11, 16 R | 4 to 20. Higher means more extraversion. |
| Agreeableness | 2, 7 R, 12, 17 R | 4 to 20. Higher means more agreeableness. |
| Conscientiousness | 3, 8 R, 13, 18 R | 4 to 20. Higher means more conscientiousness. |
| Neuroticism | 4, 9 R, 14, 19 R | 4 to 20. Higher means more neuroticism. |
| Openness | 5, 10 R, 15 R, 20 R | 4 to 20. Higher means more openness. |

The exact wording:

1. I am the life of the party
2. I sympathize with others’ feelings
3. I get chores done right away
4. I have frequent mood swings
5. I have a vivid imagination
6. I don’t talk a lot
7. I am not interested in other people’s problems
8. I often forget to put things back in their proper place
9. I am relaxed most of the time
10. I am not interested in abstract ideas
11. I talk to a lot of different people at parties
12. I feel others’ emotions
13. I like order
14. I get upset easily
15. I have difficulty understanding abstract ideas
16. I keep in the background
17. I am not really interested in others
18. I make a mess of things
19. I seldom feel blue
20. I do not have a good imagination

### Wellbeing (Ryff, 42 items)

About: "In general". Instruction: "Choose how strongly you agree or disagree that each of these describes you and your life." Answers: 1 "Strongly disagree", 2 "Disagree somewhat", 3 "Disagree slightly", 4 "Agree slightly", 5 "Agree somewhat", 6 "Strongly agree".

| Result | Questions added up | Range |
|--------------------------|------------------------------------------|--------------------------------|
| Autonomy | 1, 7, 13 R, 19 R, 25, 31 R, 37 | 7 to 42. Higher is better. |
| Environmental mastery | 2, 8 R, 14 R, 20, 26 R, 32 R, 38 | 7 to 42. Higher is better. |
| Personal growth | 3 R, 9, 15 R, 21, 27 R, 33, 39 R | 7 to 42. Higher is better. |
| Positive relations | 4, 10 R, 16 R, 22, 28, 34 R, 40 | 7 to 42. Higher is better. |
| Purpose in life | 5 R, 11, 17 R, 23 R, 29, 35, 41 R | 7 to 42. Higher is better. |
| Self acceptance | 6, 12, 18 R, 24, 30 R, 36 R, 42 | 7 to 42. Higher is better. |

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 3. What we ask, and when

| In this order | At the start | Week 4 | Week 8 | Later, every 4 weeks |
|--------------------------------------------|--------------|------------|------------|------------------|
| Active days (single question by Milton and others) | 1 | 1 | 1 |  |
| Perceived fitness (our own question) | 1 | 1 | 1 |  |
| Three-Item Loneliness Scale | 3 | 3 | 3 |  |
| Perceived stress (PSS-10) | 10 | 10 | 10 | 10 |
| Anxiety at the moment (STICSA, state form) | 21 | 21 | 21 |  |
| Anxiety in general (STICSA, trait form) | 21 |  |  |  |
| Personality (Mini-IPIP) | 20 |  |  |  |
| Wellbeing (Ryff, 42 items) | 42 |  | 42 |  |
| Safety question (our own) | 1 |  |  |  |
| **Questions in total** | **120** | **36** | **78** | **10** |

- An occasion opens every 28 days, counted from the first PSS-10 (D-52). Personality and anxiety in general are never asked again.
- Every question must be answered, and nothing is estimated (D-42). A questionnaire that was left half finished can be continued for 24 hours. Then it starts again.
- If joining takes more than 7 days, anxiety at the moment is asked again. A PSS-10 counts for 28 days.

Please look at these points:

- **We left out 35 questions of the specification,** because nothing in this release uses them: imagery (16), competitiveness (12), life areas (5), height and weight (2), and also the preferences and the main goal (D-43). This needs an explicit yes.
- Someone who misses all of week 8 (days 56 to 83) gets only the monthly stress questions afterwards. Their focus is never checked again (P-47).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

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

**E01. PSS measures perceived stress**

Source: Cohen, Kamarck & Mermelstein (1983), [doi.org/10.2307/2136404](https://doi.org/10.2307/2136404)\
Kind: Validation. Fit: Direct.\
Used for: level of need, new suggestions, Perceived stress (PSS-10). *Not signed off yet.*

**E02. STICSA measures state and trait anxiety; validated against STAI**

Source: Ree et al. (2008); Grös et al. (2007), [cambridge.org](https://www.cambridge.org/core/journals/behavioural-and-cognitive-psychotherapy/article/distinguishing-cognitive-and-somatic-dimensions-of-state-and-trait-anxiety-development-and-validation-of-the-statetrait-inventory-for-cognitive-and-somatic-anxiety-sticsa/78FDDC5BCDE9D4164434AC10E83DCEF3), [doi.org/10.1037/1040-3590.19.4.369](https://doi.org/10.1037/1040-3590.19.4.369)\
Kind: Validation. Fit: Direct.\
Used for: level of need, Anxiety at the moment (STICSA, state form), Anxiety in general (STICSA, trait form). *Not signed off yet.*

**E03. Mini-IPIP measures the Big Five**

Source: Donnellan et al. (2006), [doi.org/10.1037/1040-3590.18.2.192](https://doi.org/10.1037/1040-3590.18.2.192)\
Kind: Validation. Fit: Direct.\
Used for: following a programme, gentler pace, suitable activities, Personality (Mini-IPIP), tone of the texts. *Not signed off yet.*

**E04. Ryff PWB measures six wellbeing dimensions**

Source: Ryff (1989); Ryff & Keyes (1995), [doi.org/10.1037/0022-3514.57.6.1069](https://doi.org/10.1037/0022-3514.57.6.1069), [doi.org/10.1037/0022-3514.69.4.719](https://doi.org/10.1037/0022-3514.69.4.719)\
Kind: Validation. Fit: Direct.\
Used for: focus of the plan, suitable activities, Wellbeing (Ryff, 42 items), tone of the texts. *Not signed off yet.*

**E07. Single-item measure of days of ≥30 min activity**

Source: Milton, Bull & Bauman (2011), BJSM 45:203–208, [doi.org/10.1136/bjsm.2009.068395](https://doi.org/10.1136/bjsm.2009.068395)\
Kind: Validation. Fit: Direct.\
Used for: focus of the plan, Active days (single question by Milton and others). *Not signed off yet.*

**E08. Three-Item Loneliness Scale**

Source: Hughes et al. (2004), Research on Aging 26:655–672, [doi.org/10.1177/0164027504268574](https://doi.org/10.1177/0164027504268574)\
Kind: Validation. Fit: Direct.\
Used for: focus of the plan, Three-Item Loneliness Scale. *Not signed off yet.*

**E09. STICSA-Trait cut-offs: 40 (screening), 43 (probable clinical anxiety)**

Source: Van Dam et al. (2013), Anxiety Stress Coping 26:70–86, [doi.org/10.1080/10615806.2011.631525](https://doi.org/10.1080/10615806.2011.631525)\
Kind: Validation. Fit: Direct for cut-off; indirect for pacing use.\
Used for: gentler pace, shorter meditation, help after high scores, Anxiety in general (STICSA, trait form). *Not signed off yet.*

**E10. PSS has no diagnostic cut-offs; bands are conventional**

Source: Cohen lab PSS FAQ (CMU), [cmu.edu](https://www.cmu.edu/dietrich/psychology/stress-immunity-disease-lab/scales/.doc/pssfaqs.doc)\
Kind: Expert guidance. Fit: Indirect.\
Used for: level of need. *Not signed off yet.*

**E11. Informed starting estimates; calibrated empirically once enough data are gathered, then refined as users increase. Measures cited under E01–E10**

Source: Alice (Eva Feredoes)\
Kind: Expert estimate. Fit: Indirect.\
Used for: level of need, following a programme, gentler pace, focus of the plan, new suggestions. *Not signed off yet.*

**E12. Physical activity has medium effects on depression, anxiety and distress**

Source: Singh et al. (2023), Br J Sports Med (umbrella review), [doi.org/10.1136/bjsports-2022-106195](https://doi.org/10.1136/bjsports-2022-106195)\
Kind: Umbrella review. Fit: Direct.\
Used for: Just walk. *Not signed off yet.*

**E14. Walking reduces depressive and anxiety symptoms**

Source: Xu et al. (2024), JMIR Public Health Surveill 10:e48355, [doi.org/10.2196/48355](https://doi.org/10.2196/48355)\
Kind: Meta-analysis. Fit: Direct.\
Used for: Just walk, Walking meditation. *Not signed off yet.*

**E15. Meditation programmes give small–moderate reductions in anxiety, depression, stress**

Source: Goyal et al. (2014), JAMA Intern Med 174:357–368, [doi.org/10.1001/jamainternmed.2013.13018](https://doi.org/10.1001/jamainternmed.2013.13018)\
Kind: Meta-analysis. Fit: Direct.\
Used for: Breathing meditation, Walking meditation. *Not signed off yet.*

**E16. Loving-kindness meditation increases daily positive emotions**

Source: Zeng et al. (2015), Front Psychol 6:1693, [doi.org/10.3389/fpsyg.2015.01693](https://doi.org/10.3389/fpsyg.2015.01693)\
Kind: Meta-analysis. Fit: Direct.\
Used for: Loving-kindness meditation. *Not signed off yet.*

**E17. Daily 5-min breathwork improves mood and anxiety; cyclic sighing most effective**

Source: Balban et al. (2023), Cell Rep Med 4:100895, [doi.org/10.1016/j.xcrm.2022.100895](https://doi.org/10.1016/j.xcrm.2022.100895)\
Kind: RCT. Fit: Direct.\
Used for: type of breathing, suitable activities, Box breathing, Cyclic sighing, Box breathing (SOS), Cyclic sighing (SOS). *Not signed off yet.*

**E18. HRV biofeedback (resonance breathing) reduces stress and anxiety**

Source: Goessl, Curtiss & Hofmann (2017), Psychol Med 47:2578–2586, [doi.org/10.1017/S0033291717001003](https://doi.org/10.1017/S0033291717001003)\
Kind: Meta-analysis. Fit: Indirect (biofeedback device).\
Used for: type of breathing, Resonance breathing, Resonance breathing (SOS). *Not signed off yet.*

**E19. 10+ minutes in nature improves psychological and physiological markers**

Source: Meredith et al. (2020), Front Psychol 10:2942, [doi.org/10.3389/fpsyg.2019.02942](https://doi.org/10.3389/fpsyg.2019.02942)\
Kind: Scoping review. Fit: Indirect (college-age samples).\
Used for: suitable activities, Noticing nature. *Not signed off yet.*

**E20. Expressive writing has a small positive effect**

Source: Frattaroli (2006), Psychol Bull 132:823–865, [doi.org/10.1037/0033-2909.132.6.823](https://doi.org/10.1037/0033-2909.132.6.823)\
Kind: Meta-analysis. Fit: Direct (small effect).\
Used for: type of journal, Expressive writing, Three quick prompts. *Not signed off yet.*

**E22. Gratitude interventions: modest effects; some benefit may be placebo-driven**

Source: Davis et al. (2016), J Couns Psychol 63:20–31, [doi.org/10.1037/cou0000107](https://doi.org/10.1037/cou0000107)\
Kind: Meta-analysis. Fit: Direct (modest).\
Used for: type of journal, Gratitude journal. *Not signed off yet.*

**E23. Best Possible Self improves wellbeing (d = .33), optimism and positive affect**

Source: Carrillo et al. (2019), PLoS One 14:e0222386, [doi.org/10.1371/journal.pone.0222386](https://doi.org/10.1371/journal.pone.0222386)\
Kind: Meta-analysis. Fit: Direct.\
Used for: type of journal, Best possible self. *Not signed off yet.*

**E24. Messages tailored to Big Five personality traits are rated as more persuasive**

Source: Hirsh, Kang & Bodenhausen (2012), Psychol Sci 23:578–581, [doi.org/10.1177/0956797611436349](https://doi.org/10.1177/0956797611436349)\
Kind: Experiment. Fit: Indirect (advertising context).\
Used for: tone of the texts. *Not signed off yet.*

**E27. Meditation adverse events in about 8% of practitioners; anxiety most common**

Source: Farias et al. (2020), Acta Psychiatr Scand 142:374–393, [doi.org/10.1111/acps.13225](https://doi.org/10.1111/acps.13225)\
Kind: Systematic review. Fit: Direct.\
Used for: shorter meditation. *Not signed off yet.*

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 5. Values without evidence

The specification asks for evidence for every rule and measure (principle P1). For these we have none. Please name a source, or agree that none is needed. The reasons are our suggestions.

- **Daily stress:** a single slider. It shows users their own days, triggers help (Clinical 4) and has a small say in the choice of activities (Science 9 and 11). *Not agreed yet.*
- **Daily mood:** a single slider that only shows users their own days. *Not agreed yet.*
- **Age:** only checks that people are adults. *Not agreed yet.*
- **Sex:** optional, and changes nothing for the user. *Not agreed yet.*
- **Days and minutes a user has:** a wish, not a measurement. *Not agreed yet.*
- **How many activities follow from that time** (Science 8): a design choice. *Not agreed yet.*
- **Perceived fitness:** our own question. It only chooses a breathing exercise (Science 10). *Not agreed yet.*
- **How a week is put together** (Science 8): a design choice. *Not agreed yet.*
- **Learning from ratings** (Science 9): a design choice. *Not agreed yet.*

The clinical reviewer is asked about the safety rules without evidence (Clinical 1, 4 and 6).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 6. The level of need

| Level | When |
|------------|----------------------------------------|
| Elevated | Perceived stress 27 or more (of 40), or anxiety at the moment 44 or more (21 to 84) |
| Moderate | Otherwise, perceived stress 14 or more |
| Low | Everyone else |

In this release, the level is stored but changes nothing (D-45).

Please look at these points:

- The authors of PSS-10 publish no official limits, so these bands are a convention (evidence E10).
- **44 for anxiety at the moment is a starting value** from the specification: about the average of the general public plus one standard deviation. We found no published limit for this form.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 7. The focus of the plan

- **Move:** 1 or fewer active days in the past 7.
- **Connect:** loneliness of 6 or more (3 to 9), or positive relations of 21 or less (7 to 42).
- **Calm:** when neither applies. Move and Connect can apply together.

Please look at these points:

- A loneliness of 6 or more is a convention among researchers, not part of the questionnaire. For 0 or 1 active days, we found no source at all. The specification presents both as part of the scales.
- **Connect has little to offer yet:** only loving-kindness meditation, and gratitude journalling for some. No activity involves another person (D-44).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 8. The weekly plan

Users say how many days a week they have (1 to 7) and how many minutes on such a day (15 to 120, in steps of 15). They get one activity for each day, but at most 3 a week, in this order (D-46, our choice):

| Focus | First | Second | Third |
|----------------------------|------------------------|------------------------|------------------------|
| Move | Move | Calm | Move |
| Connect | Connect | Calm | Move: Just walk |
| Calm | Calm | Move: Just walk | Calm |
| Move and Connect | Move | Connect | Calm |
| Move and Calm | Move | Calm | Move |
| Connect and Calm | Connect | Calm | Move: Just walk |

The two rows that combine Calm with another focus can't come up at the moment. Calm is part of every week anyway.

- **With one day a week** and two focus areas, the two take turns.
- **The length** is the longest version that fits the time. With less than 20 minutes, it is the shortest (D-48).
- **The first week** starts when the user accepts the plan. If fewer than 4 days are left before Monday, the first plan runs for an extra week.
- No activity comes twice in a week, and last week's activities only return if nothing else counts as the same (Science 11).
- What wasn't done is not carried over. Users can swap or skip everything. To swap, Alice offers what counts as the same, or all activities if there are fewer than two of them (D-49).
- "Gratitude journal" also counts as Connect for people with low positive relations.
- An activity that was finished without a connection still counts if it arrives within 14 days.
- If the time is missing, Alice assumes 3 days of 15 minutes.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 9. Learning from ratings

After each activity, users can rate it from 1 to 5. "1 is not for me, 5 is just right. It helps Alice choose your next activities." The same history always leads to the same plan, nothing is random (D-47, our choice).

1. Activities the user hasn't had yet come first.
2. After that, the highest score wins. In a tie, it is the one that hasn't been planned for longest. The score is the average of all ratings and 2 starting ratings of 3, or of 3.5 if the activity suits the user especially (Science 11).
3. After 3 completions, the user's stress counts too. If it was lower on the day after the activity, on average, the score rises by that difference, otherwise it falls. The most it can move is 0.5. Check-ins count for 366 days.
4. Below a score of 2.5, Alice no longer plans the activity by itself. If nothing else that counts as the same is left, a Calm activity takes its place. The user can still pick the dropped one.

Please look at these points:

- "After 3 completions" can be read in two ways. We count only those with a check-in on that day and on the next (P-41).
- An activity that was planned but never done no longer counts as new (P-48).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 10. Which breathing exercise and which kind of writing

**Breathing** (D-50). The first line that fits decides. Users can always pick another one.

1. "Box breathing" with an anxiety at the moment of 44 or more, or in general of 40 or more (both 21 to 84).
2. "Resonance breathing" with a perceived fitness of 3 or less (1 to 7).
3. "Cyclic sighing" for everyone else.

The SOS exercise that Alice suggests follows the same order. Before someone has answered the questions, it is the last of them: "Box breathing", "Resonance breathing", "Cyclic sighing".

**Writing** (D-51). The kind with the most points wins. Personality runs from 4 to 20, wellbeing from 7 to 42.

- **"Expressive writing":** 2 points for openness of 15 or more together with neuroticism of 14 or less.
- **"Gratitude journal":** 1 point each for neuroticism of 15 or more, positive relations of 21 or less, and self-acceptance of 21 or less.
- **"Best possible self":** 1 point each for purpose in life of 21 or less and personal growth of 21 or less. It wins a tie with conscientiousness of 15 or more.
- **"Three quick prompts":** 1 point each for conscientiousness of 9 or less and openness of 9 or less. Also when nothing else has a point.

In any other tie, Alice starts with the first of these in the order above, and the user can switch to the others.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 11. The activities, and who they suit especially

| Activity | Counts as | Lengths | Especially for people with | Evidence |
|------------------------|--------------|--------------------|----------------------------|--------------|
| Just walk | Move | 10, 20 or 30 minutes | few active days, low conscientiousness | E12, E14 |
| Breathing meditation | Calm | 10 or 20 minutes |  | E15 |
| Loving-kindness meditation | Connect, calm | 10 or 20 minutes | low positive relations, loneliness | E16 |
| Box breathing | Calm | 5 minutes | higher anxiety | E17 |
| Resonance breathing | Calm | 10 or 20 minutes | lower fitness | E18 |
| Cyclic sighing | Calm | 5 minutes | high daily stress | E17 |
| Walking meditation | Move, calm | 10, 20 or 30 minutes | few active days | E14, E15 |
| Noticing nature | Calm | 10 or 20 minutes | high daily stress | E19 |
| Expressive writing | Calm | 15 or 20 minutes |  | E20 |
| Gratitude journal | Calm | 5 or 10 minutes | low positive relations, low self-acceptance | E22 |
| Best possible self | Calm | 15 or 20 minutes |  | E23 |
| Three quick prompts | Calm | 5 minutes | low conscientiousness, low openness | E20 |

The kind of writing that wins in Science 10 also counts as suiting the user especially, except for "Three quick prompts". That is why two kinds of writing have an empty fourth column.

What the words in that column mean, as far as Science 7 and 10 don't say it:

- **Low conscientiousness:** 9 or less (4 to 20).
- **Low self-acceptance:** 21 or less (7 to 42).
- **High daily stress:** 7 or more (0 to 10) on average over the last 14 days. The specification gives no number, and **one single check-in is enough** (P-36).

The full instructions are in [activities.md](activities.md).

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 12. New suggestions, and rules that wait for a later release

**In this release,** Alice checks the focus again after the questions of weeks 4 and 8, and suggests a new plan only if the result differs from the plan the user has (D-53). The user decides.

**These values change nothing yet.** They belong to the eight-week Calm Programme, but the rules are already part of Alice, so they need an answer. You can also answer "approved for now, look again before the Calm Programme".

- **Suited to a programme:** conscientiousness of 15 or more (4 to 20). The specification calls 15 an average answer of "agree". That would be 16. The user also has to say that they would follow a programme. We don't ask that yet.
- **Gentler pace:** neuroticism of 15 or more (4 to 20), or anxiety in general of 40 or more (21 to 84).
- **Sessions a week** in the programme: 5, or 3 at the gentler pace. People with 3 days a week or fewer always get the gentler pace. The weekly plan has at most 3.
- **An early new suggestion** when perceived stress changes by 5 points or more, or the average daily stress of 14 days by 2 or more. After a No, Alice waits 28 days.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 13. The daily check-in

"How is today?" with two sliders from 0 to 10:

- **Stress:** from "None at all" to "As much as it gets"
- **Mood:** from "Very low" to "Very good"

There is one check-in a day, and it can be changed until midnight. Users can't fill in earlier days (D-60). They see their own last 14 days as a curve. The website needs a connection for it (P-40). In the later mobile app, one that was made without a connection still counts if it arrives within 14 days.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 14. The tone of the texts

Users don't see their results in Alice, only in the download of their data (Legal 9). But the results decide how some texts sound. Each text varies in one respect only (D-56). Help messages never vary.

| People with | Get texts that are |
|----------------------------------------|------------------------------------------------------------|
| Conscientiousness 15 or more | Direct and structured, with clear next steps |
| Conscientiousness 9 or less | Warm and flexible, without pressure |
| Neuroticism 15 or more | Calm and reassuring, never urgent |
| Extraversion 15 or more | Energetic |
| Extraversion 9 or less | Quiet and private |
| Openness 15 or more | Curious, with a short reason why something works |
| Openness 9 or less | Concrete and practical, without explanations |
| Agreeableness 15 or more | In the "we" form |
| Agreeableness 9 or less | Matter-of-fact: "it's up to you" |
| Autonomy 21 or less | Built around one clear suggestion |
| Autonomy 35 or more | Built around options to choose from |
| Environmental mastery 21 or less | About one small step at a time |
| Environmental mastery 35 or more | About the whole week |
| Personal growth 21 or less | Pleased about small things, without a challenge |
| Personal growth 35 or more | About learning and new things to try |
| Positive relations 21 or less | Welcoming, and never assume friends or family |
| Positive relations 35 or more | Allowed to mention sharing with others |
| Purpose in life 21 or less | Linked to what matters to the person |
| Self-acceptance 21 or less | Kind to oneself: effort counts, not the result |
| Self-acceptance 35 or more | Direct about progress |
| Hypercompetitive 13 or more | Allowed to compare with others. *Off in this release* |
| Self-developmental 13 or more | About the person's own best. *Off in this release* |
| Purpose in life 35 or more | Linked to the person's own goals. *Off in this release* |

If several rules about contact with others fit, the first of these wins: low positive relations, low extraversion, high extraversion, high positive relations.

**Words that never appear in these texts.** An asterisk stands for any ending.

- **Clinical:** disorder\*, symptom\*, patient, patients, treat, treated, treats, treatment\*, therap\*, diagnos\*, clinical\*, illness\*, depress\*, anxi\*, mental health, medical\*, medicat\*, cure\*, healing, at risk, screening
- **About personality:** neurotic\*, conscientious\*, extrover\*, extraver\*, introver\*, agreeable\*, openness, personality, trait\*, competitive\*, lonely, loneliness, score\*, percentile\*, profile\*, your type
- **About failure:** fail\*, missed, behind, lazy, should have, must, give up, gave up, broke your, streak\*, disappoint\*, only managed
- **Pressure:** urgent\*, hurry, act now, start now, last chance, don't miss, immediately, right now, asap, deadline\*
- **Assumptions about others:** friend, friends, family, partner, group\*, leaderboard\*, rank\*, compet\*

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 15. The texts that depend on the answers

Each text has a neutral wording for everyone, followed by the versions for some people.

**Home, at the top.** "Hello. It’s good to see you."

- Extraversion 15 or more: "Hello! Great to have you here."
- Extraversion 9 or less: "Hello. A few quiet minutes, just for you."
- Positive relations 21 or less: "Welcome. It’s good that you’re here."

**After a longer break.** "Welcome back. Pick up wherever suits you today."

- Conscientiousness 15 or more: "Welcome back. Your plan for this week is ready."
- Conscientiousness 9 or less: "Welcome back. Life gets busy, and any day is a good day to pick this up again."

**Home, under the check-in, once it is saved.** "Thanks for checking in."

- Agreeableness 15 or more: "Thanks for checking in. We’ll keep this with your other days."
- Agreeableness 9 or less: "Checked in. What you do next is up to you."

**After finishing an activity.** "Nicely done. That’s one more for this week."

- Self-acceptance 21 or less: "You made time for yourself today. That effort counts."
- Self-acceptance 35 or more: "Done. You’re one step further into your week."

**In the week, after skipping an activity.** "That’s fine. This one is off your list for the week."

- Conscientiousness 15 or more: "Skipped. The rest of your week stays as it is."
- Conscientiousness 9 or less: "No problem at all. Some days are full, and your plan can bend with them."

**Home and week, when everything is done.** "You’ve done everything you planned this week. Enjoy it."

- Personal growth 21 or less: "You showed up for yourself this week, and every bit of it counts."
- Personal growth 35 or more: "That’s your whole week done. Next week may bring something new to try."

**Above the first plan suggestion.** "We put this together from your answers."

- Autonomy 21 or less: "Here is the plan we suggest for you. It fits the time you said you have, and you can change it later."
- Autonomy 35 or more: "Here is a starting point. Keep it, change it, or choose something else entirely."

**Home, when questions are due again.** "A few weeks have gone by, so we’d like to ask some questions again and check that your plan still suits you."

- Openness 15 or more: "A few weeks have gone by. Asking some of the same questions again shows what has shifted for you, and whether a different plan would suit you better."
- Openness 9 or less: "Time for a few questions, to check that your plan still suits you. You can stop and carry on later."

**Daily reminder.** "Ready for your check-in? It takes a few seconds."

- Neuroticism 15 or more: "Your check-in is here whenever it suits you. Take it at your own pace."

**"Your style"** stands above the suggested plan, with up to three lines. The level of need and anxiety never lead to a line (D-55).

- Conscientiousness, high: "You tend to like a clear plan and knowing what comes next."
- Conscientiousness, low: "You tend to like some freedom in how and when you do things."
- Focus Move: "You have room for a little more movement in your week."
- Focus Connect: "Feeling close to other people matters to you."
- Focus Move and Connect: "Being more active and feeling close to other people could both do you good."
- Extraversion, high: "You often get energy from being around other people."
- Extraversion, low: "You like having some quiet time to yourself."
- None of these: "You have your own mix of things that work for you."

**"Why this plan"** stands below it.

- Focus Move: "You told us that your recent days haven’t been very active, so your plan makes room for some gentle movement."
- Focus Connect: "Some of your answers were about how close you feel to other people, so your plan includes activities that build warmth and connection."
- Focus Calm: "Your answers didn’t point to movement or connection first, so your plan starts with calm."
- When the plan fits the user's days: "The number of activities and their length fit the time you said you have."
- After week 4 or 8: "We looked at your latest answers, and this is what we’d suggest today."
- Always: "This is a place to start. You can change it whenever you like."
- Only with the Calm Programme, so not yet: "You’ve had a lot on your mind lately and you like a clear plan, so a programme of eight weeks could suit you."

Please look at this point: two of the texts have no place in Alice yet (P-115), the one after a longer break and the daily reminder. Reminders come with the mobile app.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**

## Science 16. How values are changed

The specification says that all rules are data in its spreadsheet. We do it differently (D-16, D-17):

- **All values, texts and activities in these documents** are in text files that take the place of the spreadsheet. A change takes effect without a new version of the app, and every earlier state can be looked up.
- **The form of a rule** is program code. A new limit is a change of a value. A new kind of condition needs a developer.

> **Your answer** (approved, change to ..., or a comment):
>
> **Name and date:**
