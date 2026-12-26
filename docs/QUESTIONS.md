# Open questions

Points that neither document answers and we can't safely choose ourselves, plus two (Q2, Q3) where we propose to change what the spec says. Everything smaller has a default in [DECISIONS.md](DECISIONS.md).

The same 18 questions, in plain language, are in the [document for Kevin](https://claude.ai/artifact/Rxq5PQzE2jvzpPjjjFex37) (25 December 2026, private until shared). Record answers here when they arrive.

| Q | Question | If nobody answers | Holds up | Answer |
|---|---|---|---|---|
| Q1 | What do we offer people who need more social connection, now that groups come later? | Loving-kindness meditation, plus gratitude journalling for some (D-44) | M3-4, L-8 | |
| Q2 | Is fitness offered as a main goal before Start to Run exists, and can we have more simple Move activities? | Goal question left out (D-43). **Changes the spec, so get a yes before M2-8** | M2-8, L-8 | |
| Q3 | Can 35 of the 160 onboarding questions wait until a feature uses them? | Left out (D-43). **Changes the spec, so get a yes before M2-8.** Adding them back is a config change, plus two more permissions | M2-8, L-3 | |
| Q4 | Is the proposed rule for building the weekly plan right? | Built as D-46 and D-47 | M3-4, M3-7 | |
| Q5 | Is R1 free to use? | Free (D-69) | R1 scope | |
| Q6 | What should AI do in Alice, and when? | None in R1 (D-12) | Privacy notice, L-5 | |
| Q7 | When do we get the questionnaire texts, scoring keys and permissions? What replaces PSS-10 if permission is refused? | **No fallback**, except for PSS-10: R1 could launch without it if the clinical reviewer accepts losing half of S3, and we accept losing the main progress measure | M2-3, M4-12 | |
| Q8 | Who writes and records the content, and by when? | **No fallback** | M3-3, R1 | |
| Q9 | Who designs the screens and writes the texts, and by when? | Placeholder design and neutral texts | M2-7, M3-5, M3-9 | |
| Q10 | Who signs off evidence, clinical safety, legal and medical device status? | **No fallback.** The release gate stays closed | M4-12, R1 | |
| Q11 | Which company publishes Alice and is responsible for user data? | **No fallback** | L-1, L-6 | |
| Q12 | Target date, budget and expected number of users? | Sized for 10,000 users (D-68), no dates | Release planning | |
| Q13 | Does the website open first, or wait for the phone apps? | The website opens first (D-04) | R1, A-1 | |
| Q14 | When do the Calm Programme and the add-ons come? | R1 opens without them (D-45). Calm is R2, the add-ons are R3 | R2, R3 | |
| Q15 | What if someone can no longer open their email account? | They lose the account, and the support page says so (P-160) | R1 | |
| Q16 | What do we do when we learn that a user is under 18? | **No fallback** (P-165) | Runbook, R1 | |
| Q17 | Do we add protection against someone close to the user before launch? | Our plan is yes, but it isn't built (P-146, P-147) | R1 | |
| Q18 | Who finds the people for the closed beta, and what has to be true before we open Alice to everyone? | **No fallback** for the people. The conditions are those in M4-12 | M4-12 | |

## For the clinical reviewer, once named

Everything that the three reviewers have to approve is in [sign-off](sign-off/README.md), one file for each.

Ask them to confirm these defaults in one session: D-35 to D-38, D-40, D-45, D-59 and D-70. The three that matter most:

1. The safety question comes last, after about 120 other questions. Should it move earlier?
2. A single very high stress or state anxiety score at onboarding triggers nothing. Is that acceptable?
3. Is the Flexible Plan plus signposting enough for people with elevated need until Calm launches?

## For the legal reviewer, once named

Ask them to confirm D-30, D-32 to D-34, D-41, D-43 (sex) and D-62 to D-66 as part of the DPIA, along with the medical device opinion. The risks that need their judgement are in [Legal 11](sign-off/legal.md#legal-11-risks-that-need-your-decision).

## For science (Eva Feredoes), before each release

- **R1:** D-16 and D-17 (rules in code, repo as the source of values), D-42 to D-53, D-55, D-56. Ground rule 1 applies to the new weekly plan rules too. Also confirm the Ryff scoring key, item 8 in particular, and the answer labels for its middle options (DECISIONS.md, section 6).
- **R2 onwards:** the defaults in DECISIONS.md section 4.
