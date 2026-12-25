package app.alice.config;

import static java.util.Map.entry;

import java.time.Period;
import java.util.Map;

/** What the codes in the config are called in {@link SignOffDocument}. */
final class SignOffWords {

    static final Map<String, String> QUESTIONNAIRES = Map.ofEntries(
            entry("active_days", "Active days (single question by Milton and others)"),
            entry("fitness", "Perceived fitness (our own question)"),
            entry("loneliness", "Three-Item Loneliness Scale"),
            entry("pss10", "Perceived stress (PSS-10)"),
            entry("sticsa_state", "Anxiety at the moment (STICSA, state form)"),
            entry("sticsa_trait", "Anxiety in general (STICSA, trait form)"),
            entry("mini_ipip", "Personality (Mini-IPIP)"),
            entry("ryff42", "Wellbeing (Ryff, 42 items)"),
            entry("safety_question", "Safety question (our own)"));

    /** What a rule is about, for "Used for" next to a study. */
    static final Map<String, String> RULES = Map.ofEntries(
            entry("needBand", "level of need"),
            entry("structureFit", "following a programme"),
            entry("gentlerPace", "gentler pace"),
            entry("focusArea", "focus of the plan"),
            entry("reallocation", "new suggestions"),
            entry("journalling", "type of journal"),
            entry("breathing", "type of breathing"),
            entry("shorterMeditations", "shorter meditation"),
            entry("catalogueConditions", "suitable activities"),
            entry("S3", "help after high scores"),
            entry("D-70", "shorter meditation"));

    static final Map<String, String> CONDITIONS = Map.ofEntries(
            entry("low_activity", "few active days"),
            entry("lonely", "loneliness"),
            entry("low_positive_relations", "low positive relations"),
            entry("low_self_acceptance", "low self-acceptance"),
            entry("low_conscientiousness", "low conscientiousness"),
            entry("low_openness", "low openness"),
            entry("higher_anxiety", "higher anxiety"),
            entry("lower_fitness", "lower fitness"),
            entry("high_daily_stress", "high daily stress"));

    static final Map<String, String> STYLES = Map.ofEntries(
            entry("structured", "Direct and structured, with clear next steps"),
            entry("understanding", "Warm and flexible, without pressure"),
            entry("reassuring", "Calm and reassuring, never urgent"),
            entry("lively", "Energetic"),
            entry("quiet", "Quiet and private"),
            entry("explaining", "Curious, with a short reason why something works"),
            entry("practical", "Concrete and practical, without explanations"),
            entry("together", "In the \"we\" form"),
            entry("you_decide", "Matter-of-fact: \"it's up to you\""),
            entry("one_suggestion", "Built around one clear suggestion"),
            entry("options", "Built around options to choose from"),
            entry("small_steps", "About one small step at a time"),
            entry("whole_week", "About the whole week"),
            entry("small_wins", "Pleased about small things, without a challenge"),
            entry("learning", "About learning and new things to try"),
            entry("welcoming", "Welcoming, and never assume friends or family"),
            entry("sharing", "Allowed to mention sharing with others"),
            entry("what_matters", "Linked to what matters to the person"),
            entry("self_kind", "Kind to oneself: effort counts, not the result"),
            entry("direct_feedback", "Direct about progress"),
            entry("comparison", "Allowed to compare with others"),
            entry("personal_best", "About the person's own best"),
            entry("own_goals", "Linked to the person's own goals"));

    static final Map<String, String> TEXT_PLACES = Map.ofEntries(
            entry("home.greeting", "Home, at the top"),
            entry("home.return_after_break", "After a longer break"),
            entry("checkin.done", "Home, under the check-in, once it is saved"),
            entry("activity.done", "After finishing an activity"),
            entry("activity.skipped", "In the week, after skipping an activity"),
            entry("week.complete", "Home and week, when everything is done"),
            entry("offer.intro", "Above the first plan suggestion"),
            entry("reassessment.intro", "Home, when questions are due again"),
            entry("reminder.daily", "Daily reminder"));

    static final Map<String, String> EVENTS = Map.ofEntries(
            entry("onboarding_started", "Started to join"),
            entry("onboarding_completed", "Finished joining"),
            entry("measure_completed", "Finished a questionnaire"),
            entry("allocation_shown", "Saw a suggested plan"),
            entry("allocation_accepted", "Accepted it"),
            entry("allocation_changed", "Changed the plan"),
            entry("tier_changed", "Changed the type of plan"),
            entry("reallocation_offered", "Got a new suggestion"),
            entry("time_commitment_changed", "Changed the days or minutes"),
            entry("checkin_completed", "Checked in"),
            entry("sos_opened", "Opened SOS"),
            entry("sos_completed", "Finished an SOS exercise"),
            entry("activity_started", "Started an activity"),
            entry("activity_completed", "Finished an activity"),
            entry("activity_rated", "Rated an activity"),
            entry("session_started", "Started a session of a programme (later releases)"),
            entry("session_completed", "Finished a session of a programme (later releases)"),
            entry("journal_entry_saved", "Finished writing. The text itself is never sent"));

    static final Map<String, String> EVENT_PROPERTIES = Map.ofEntries(
            entry("duration_s", "how long it took"),
            entry("instrument_id", "which questionnaire"),
            entry("tier", "type of plan"),
            entry("pace", "pace"),
            entry("lead_pillars", "focus"),
            entry("add_on", "extra programme"),
            entry("rule_version", "version of the rules"),
            entry("from", "before"),
            entry("to", "after"),
            entry("initiated_by", "by the user or by our suggestion"),
            entry("reason", "reason"),
            entry("days_per_week", "days a week"),
            entry("minutes_per_day", "minutes a day"),
            entry("entry_screen", "screen it was opened from"),
            entry("exercise_id", "which exercise"),
            entry("before", "stress before, if given"),
            entry("after", "stress after, if given"),
            entry("activity_id", "which activity"),
            entry("rating", "rating from 1 to 5"),
            entry("session_id", "which session"),
            entry("journal_type", "type of writing"));

    private SignOffWords() {
    }

    /** So that something new in the config can't appear in a document as a bare code. */
    static String known(Map<String, String> words, String code) {
        if (!words.containsKey(code)) {
            throw new IllegalArgumentException("SignOffWords has no words for " + code);
        }
        return words.get(code);
    }

    static String words(String code) {
        return code.replace("self_", "self-").replace('_', ' ');
    }

    static String sentence(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** @param keep as in retention.yaml */
    static String period(String keep) {
        if (!keep.startsWith("P")) {
            return keep.equals("account_life") ? "as long as the account" : "without a limit";
        }
        Period period = Period.parse(keep);
        int number = period.getYears() + period.getMonths() + period.getDays();
        String unit = period.getYears() > 0 ? "year" : period.getMonths() > 0 ? "month" : "day";
        return number + " " + unit + (number == 1 ? "" : "s");
    }
}
