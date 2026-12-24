package app.alice.analytics.internal;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import app.alice.config.ConfigFiles;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Totals for the team, never about one person. There is no endpoint until there is a staff sign-in.
 *
 * <p>Results about fewer people than the minimum group size are left out. Days are UTC days, the end date is not
 * included, and an event counts on the day it reached us.
 */
@Service
class Reports {

    private final JdbcClient jdbc;
    private final int minimumGroupSize;
    private final List<String> onboardingSteps;

    Reports(JdbcClient jdbc, ConfigFiles configFiles) {
        AnalyticsFile.Reports settings = configFiles.load("analytics.yaml", AnalyticsFile.class).reports();
        this.jdbc = jdbc;
        this.minimumGroupSize = settings.minimumGroupSize();
        this.onboardingSteps = settings.onboardingSteps();
    }

    /** How many of the people who started onboarding in this period have reached each step so far. */
    List<Step> onboardingDropOff(LocalDate from, LocalDate until) {
        Map<String, Integer> peopleByStep = jdbc.sql("""
                SELECT step, COUNT(DISTINCT user_id) AS people
                FROM (SELECT e.user_id,
                             IF(e.name = 'measure_completed', e.properties ->> '$.instrument_id', e.name) AS step
                      FROM analytics_event e
                      JOIN (SELECT user_id FROM analytics_event WHERE name = 'onboarding_started'
                            GROUP BY user_id HAVING MIN(occurred_at) >= :from AND MIN(occurred_at) < :until) started
                        ON started.user_id = e.user_id) reached
                GROUP BY step
                HAVING people >= :minimum
                """)
                .param("from", from).param("until", until).param("minimum", minimumGroupSize)
                .query((row, number) -> Map.entry(row.getString("step"), row.getInt("people"))).list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return onboardingSteps.stream().map(step -> new Step(step, peopleByStep.get(step))).toList();
    }

    /**
     * Days with a check-in as a share of the days on which one was possible: those from the day a person finished
     * onboarding. Missed days are therefore counted without being stored (D-61). Each event is a day of its own, also when
     * several arrive together, but nobody counts for more days than were possible. Empty for a group that is too small.
     */
    Optional<CheckinRate> checkinRate(LocalDate from, LocalDate until) {
        return jdbc.sql("""
                SELECT COUNT(*) AS people, SUM(days) AS checkin_days, SUM(DATEDIFF(:until, first_day)) AS possible_days
                FROM (SELECT joined.user_id, joined.first_day,
                             (SELECT LEAST(COUNT(*), DATEDIFF(:until, joined.first_day)) FROM analytics_event c
                              WHERE c.user_id = joined.user_id AND c.name = 'checkin_completed'
                                AND c.occurred_at >= joined.first_day AND c.occurred_at < :until) AS days
                      FROM (SELECT user_id, GREATEST(DATE(MIN(occurred_at)), CAST(:from AS DATE)) AS first_day
                            FROM analytics_event WHERE name = 'onboarding_completed'
                            GROUP BY user_id HAVING MIN(occurred_at) < :until) joined) per_person
                HAVING people >= :minimum
                """)
                .param("from", from).param("until", until).param("minimum", minimumGroupSize)
                .query((row, number) -> new CheckinRate(row.getInt("people"), row.getLong("checkin_days"),
                        row.getLong("possible_days"))).optional();
    }

    /** Per activity, for activities completed by enough people. The rating is left out if too few people gave one. */
    List<ActivityUse> activities(LocalDate from, LocalDate until) {
        return jdbc.sql("""
                SELECT properties ->> '$.activity_id' AS activity_id,
                       SUM(name = 'activity_completed') AS completions,
                       COUNT(DISTINCT IF(name = 'activity_completed', user_id, NULL)) AS people,
                       COUNT(DISTINCT IF(name = 'activity_rated', user_id, NULL)) AS raters,
                       AVG(IF(name = 'activity_rated', CAST(properties ->> '$.rating' AS SIGNED), NULL)) AS average_rating
                FROM analytics_event
                WHERE name IN ('activity_completed', 'activity_rated') AND occurred_at >= :from AND occurred_at < :until
                GROUP BY activity_id
                HAVING people >= :minimum
                ORDER BY completions DESC, activity_id
                """)
                .param("from", from).param("until", until).param("minimum", minimumGroupSize)
                .query((row, number) -> new ActivityUse(row.getString("activity_id"), row.getInt("people"),
                        row.getInt("completions"),
                        row.getInt("raters") >= minimumGroupSize ? row.getDouble("average_rating") : null))
                .list();
    }

    /** @param people null when hidden because the group is too small, which includes nobody at all */
    record Step(String step, @Nullable Integer people) {
    }

    record CheckinRate(int people, long checkinDays, long possibleDays) {

        double rate() {
            return (double) checkinDays / possibleDays;
        }
    }

    record ActivityUse(String activityId, int people, int completions, @Nullable Double averageRating) {
    }
}
