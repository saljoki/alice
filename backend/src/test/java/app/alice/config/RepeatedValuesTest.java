package app.alice.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Some values are in two files, because two modules need them. Changing only one of them has to fail here (P-10). */
class RepeatedValuesTest {

    private static final Map<String, Object> CONFIG = new ConfigFiles().trees();

    @ParameterizedTest
    @CsvSource({
            // The offer of an add-on and its pace (R11, R22)
            "allocation.yaml > addOn > lifeAreaAtLeast, programmes/add-ons.yaml > offerAtRating",
            "allocation.yaml > addOn > standard > sessionsPerWeek, programmes/add-ons.yaml > sessionsPerWeek > standard",
            "allocation.yaml > addOn > gentler > sessionsPerWeek, programmes/add-ons.yaml > sessionsPerWeek > gentler",
            // The pace of the Calm Programme (R07, R23)
            "allocation.yaml > timeCommitment > calmStandardSessions, programmes/calm.yaml > sessionsPerWeek > standard",
            "allocation.yaml > timeCommitment > calmGentlerSessions, programmes/calm.yaml > sessionsPerWeek > gentler",
            // Time per day (R23)
            "allocation.yaml > timeCommitment > shortestVersionsBelowMinutes, plan.yaml > length > shortestBelowMinutes",
            "allocation.yaml > timeCommitment > shortestVersionsBelowMinutes, programmes/variants.yaml > shortestVersionsBelowMinutes",
            "allocation.yaml > timeCommitment > extendedPracticeMinutesAtLeast, programmes/variants.yaml > extendedPracticeMinutesAtLeast",
            // The offer says how many activities a week has, the plan makes them (D-46)
            "allocation.yaml > timeCommitment > flexibleSessionsAtMost, plan.yaml > week > maxSlots",
            // R17 and the catalogue's reasons for CAL-09 and CAL-11
            "allocation.yaml > journalling > briefConscientiousnessAtMost, allocation.yaml > catalogueConditions > lowConscientiousnessAtMost",
            "allocation.yaml > journalling > gratitudeSelfAcceptanceAtMost, allocation.yaml > catalogueConditions > lowSelfAcceptanceAtMost",
            "allocation.yaml > journalling > gratitudePositiveRelationsAtMost, allocation.yaml > focusArea > connectPositiveRelationsAtMost",
            // The help card stays until the next perceived stress questionnaire (D-52)
            "assessment.yaml > daysBetweenOccasions, safety.yaml > triggers > s3 > cardForDays",
            "plan.yaml > exerciseDisclaimer > text, programmes/variants.yaml > exerciseDisclaimer"})
    void bothPlacesSayTheSame(String one, String other) {
        assertThat(value(other)).isEqualTo(value(one));
    }

    @Test
    void theProgrammesUseTheSameActivitiesForEachProfile() {
        assertThat(((Map<?, ?>) value("programmes/variants.yaml > breathing")).entrySet().stream().collect(Collectors.toMap(
                entry -> snakeCase(entry.getKey()), entry -> ((Map<?, ?>) entry.getValue()).get("activity"))))
                .isEqualTo(value("plan.yaml > breathing"));
        assertThat(((Map<?, ?>) value("programmes/variants.yaml > journalling")).entrySet().stream().collect(Collectors.toMap(
                entry -> snakeCase(entry.getKey()), Map.Entry::getValue))).isEqualTo(value("plan.yaml > journalling"));
    }

    private static Object value(String path) {
        Object node = CONFIG;
        for (String key : Arrays.asList(path.split(" > "))) {
            node = ((Map<?, ?>) node).get(key);
            assertThat(node).as("%s in %s", key, path).isNotNull();
        }
        return node;
    }

    private static String snakeCase(Object camelCase) {
        return camelCase.toString().replaceAll("([A-Z])", "_$1").toLowerCase();
    }
}
