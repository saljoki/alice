package app.alice.programme.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.plan.Activity;
import app.alice.programme.internal.Programme.Session;
import app.alice.programme.internal.Variants.Chosen;
import app.alice.programme.internal.Variants.Person;
import app.alice.programme.internal.Variants.Prepared;
import app.alice.programme.internal.Variants.PreparedPart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static app.alice.programme.internal.Profiles.PLAIN;
import static org.assertj.core.api.Assertions.assertThat;

class VariantsTest {

    private final ProgrammeFiles files = new ProgrammeFiles(TestCatalogue.configFiles());
    private final TestCatalogue catalogue = new TestCatalogue(TestCatalogue.configFiles());

    @Test
    void thereAreFortyCalmSessionsAndEightInEveryAddOn() {
        List<Session> calm = sessions(files.calm());
        assertThat(calm).hasSize(40);
        for (int week = 1; week <= 8; week++) {
            for (int number = 1; number <= 5; number++) {
                Session session = calm.get((week - 1) * 5 + number - 1);
                assertThat(session.id()).isEqualTo("CP-W" + week + "-S" + number);
                assertThat(session.core()).as(session.id()).isEqualTo(number <= 3);
            }
        }
        for (LifeArea area : LifeArea.values()) {
            assertThat(sessions(files.addOn(area))).hasSize(8).allMatch(Session::core);
        }
        assertThat(sessions(files.addOn(LifeArea.MONEY))).extracting(Session::id).containsExactly("AO-M-W1-S1", "AO-W1-S2",
                "AO-W2-S1", "AO-W2-S2", "AO-W3-S1", "AO-W3-S2", "AO-M-W4-S1", "AO-W4-S2");
    }

    @Test
    void everyNewActivityHasDraftContentOfItsOwn() {
        Stream<String> ids = Stream.of(
                IntStream.rangeClosed(12, 27).mapToObj("CAL-%02d"::formatted),
                IntStream.rangeClosed(1, 12).mapToObj("LRN-%02d"::formatted),
                IntStream.rangeClosed(1, 4).mapToObj("AOM-%02d"::formatted)).flatMap(one -> one);
        assertThat(ids).allSatisfy(id -> {
            Activity activity = catalogue.find(id).orElseThrow();
            assertThat(activity.versions()).allMatch(version -> !version.steps().isEmpty() || !version.prompts().isEmpty());
            assertThat(activity.versions().toString()).as("must not be presented as the MBSR course").doesNotContain("MBSR");
        });
    }

    @Test
    void everySessionSuitsEveryProfile() {
        for (Profiles profile : everyProfile()) {
            for (boolean health : new boolean[] {false, true}) {
                for (Programme programme : files.all()) {
                    for (Session session : sessions(programme)) {
                        Prepared prepared = prepare(session, profile, health, null);
                        List<Chosen> all = everything(prepared);

                        assertThat(prepared.parts().size() + prepared.choices().size()).as(session.id()).isPositive();
                        assertThat(all).as(session.id()).allMatch(one -> profile.imagery() || !one.version().imagery())
                                .noneMatch(one -> health && one.activity().id().equals("CAL-12"));
                        if (health) {
                            assertThat(prepared.title()).doesNotContainIgnoringCase("body scan");
                        }
                        for (Chosen choice : prepared.choices()) {
                            Prepared after = prepare(session, profile, health, choice.activity().id());
                            assertThat(after.choices()).isEmpty();
                            assertThat(after.picked()).isEqualTo(choice.activity().id());
                        }
                    }
                }
            }
        }
    }

    @Test
    void someoneWithHalfAnHourNeverGetsALongerSessionUnlessTheyPickIt() {
        for (Profiles profile : everyProfile()) {
            if (profile.minutesPerDay() == 30) {
                assertThat(sessions(files.calm())).allSatisfy(session ->
                        assertThat(prepare(session, profile, false, null).minutes()).as(session.id()).isLessThanOrEqualTo(30));
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"BOX, CAL-03", "RESONANCE, CAL-04", "CYCLIC_SIGHING, CAL-05"})
    void breathingFollowsTheProfile(Breathing type, String activity) {
        assertThat(ids(prepare("CP-W4-S3", PLAIN.withBreathing(type)))).containsExactly(activity, "CAL-19");
        assertThat(ids(prepare("AO-W2-S2", PLAIN.withBreathing(type)))).containsExactly(activity, "CAL-19");
    }

    @Test
    void journallingFollowsTheProfileAndATieIsTheUsersChoice() {
        assertThat(ids(prepare("CP-W5-S5", PLAIN.withJournalling(Journalling.GRATITUDE)))).containsExactly("CAL-09");

        Prepared tie = prepare("CP-W5-S5", PLAIN.withJournalling(Journalling.EXPRESSIVE, Journalling.BEST_POSSIBLE_SELF));
        assertThat(tie.parts()).isEmpty();
        assertThat(tie.choices()).extracting(choice -> choice.activity().id()).containsExactly("CAL-08", "CAL-10");
    }

    @ParameterizedTest
    @CsvSource({"EXPRESSIVE, open", "BEST_POSSIBLE_SELF, open", "GRATITUDE, prompts", "BRIEF_PROMPTED, prompts"})
    void logsTakeTheFormatOfTheJournallingType(Journalling type, String format) {
        for (String session : List.of("CP-W2-S3", "CP-W3-S3", "AO-W2-S1")) {
            assertThat(versions(prepare(session, PLAIN.withJournalling(type)))).containsExactly(format);
        }
    }

    @Test
    void movementIsOnAChairWhenThatSuitsBetter() {
        assertThat(versions(prepare("CP-W3-S1", PLAIN))).containsExactly("standard", "standing");
        assertThat(versions(prepare("CP-W3-S1", PLAIN.withChairMovement()))).containsExactly("standard", "chair");
        assertThat(versions(prepare("CP-W4-S4", PLAIN.withChairMovement()))).containsExactly("chair-longer");
    }

    @Test
    void movementIsShortForSomeoneWithLittleTime() {
        assertThat(versions(prepare("CP-W4-S4", PLAIN.withMinutes(15)))).containsExactly("standing");
        assertThat(versions(prepare("CP-W7-S5", PLAIN.withMinutes(15).withChairMovement()))).containsExactly("chair");
        assertThat(versions(prepare("CP-W7-S5", PLAIN.withMinutes(30)))).containsExactly("standing-longer");
    }

    @Test
    void onlyWeekEightIsLightlyGuided() {
        assertThat(versions(prepare("CP-W5-S4", PLAIN))).containsExactly("longer");
        for (Profiles person : List.of(PLAIN, PLAIN.withImagery())) {
            assertThat(prepare("CP-W7-S2", person).choices()).extracting(choice -> choice.version().id())
                    .doesNotContain("light");
        }
    }

    @Test
    void higherTraitAnxietyGivesShorterEyesOpenVersions() {
        Profiles anxious = PLAIN.withShorterMeditations();
        for (String session : List.of("CP-W1-S2", "CP-W2-S2", "CP-W3-S2", "CP-W4-S2", "CP-W6-S3", "CP-W8-S2")) {
            Chosen chosen = prepare(session, anxious).parts().getLast().activity();
            assertThat(chosen.version().eyesOpen()).as(session).isTrue();
            assertThat(chosen.version().minutes()).as(session)
                    .isLessThan(prepare(session, PLAIN).parts().getLast().activity().version().minutes());
        }
    }

    @Test
    void higherTraitAnxietyComesBeforeImageryAndTheLongestVersion() {
        Profiles anxious = PLAIN.withShorterMeditations().withImagery();
        assertThat(versions(prepare("AO-W3-S2", PLAIN.withImagery()))).containsExactly("imagery");
        assertThat(versions(prepare("AO-W3-S2", anxious))).as("the one with eyes open").containsExactly("phrases");
        assertThat(versions(prepare("CP-W5-S4", anxious))).containsExactly("standard", "short");
        assertThat(prepare("CP-W6-S2", anxious).minutes()).as("no version with eyes open, but the shorter one").isEqualTo(10);
    }

    /**
     * The most minutes the programme sheets give each session. Four are longer because the shortest versions already add
     * up to more: CP-W1-S3 with resonance breathing (15 in the sheet), CP-W5-S2 (10), CP-W7-S1 (20) and AO-W2-S2 (10).
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            CP-W1 | 15, 15, 20, 15, 10
            CP-W2 | 15, 15, 10, 10, 20
            CP-W3 | 20, 20, 10, 20, 20
            CP-W4 | 20, 20, 15, 20, 30
            CP-W5 | 20, 11, 25, 20, 20
            CP-W6 | 15, 20, 25, 20, 45
            CP-W7 | 24, 25, 20, 20, 20
            CP-W8 | 25, 30, 15, 30, 20
            AO-W1 | 10, 10
            AO-W2 | 15, 13
            AO-W3 | 15, 10
            AO-W4 | 15, 10""")
    void noSessionTakesLongerThanTheSheetSays(String week, String minutes) {
        String[] most = minutes.split(", ");
        Programme programme = week.startsWith("CP") ? files.calm() : files.addOn(LifeArea.UNCERTAINTY);
        List<Session> sessions = programme.weeks().get(week.charAt(4) - '1').sessions();
        assertThat(sessions).hasSize(most.length);
        for (Breathing breathing : Breathing.values()) {
            for (int i = 0; i < most.length; i++) {
                assertThat(prepare(sessions.get(i), PLAIN.withBreathing(breathing), false, null).minutes())
                        .as(sessions.get(i).id() + " with " + breathing).isLessThanOrEqualTo(Integer.parseInt(most[i]));
            }
        }
    }

    @Test
    void theMountainIsOnlyForPeopleWhoPictureThings() {
        assertThat(prepare("CP-W5-S4", PLAIN.withImagery()).choices()).extracting(choice -> choice.activity().id())
                .containsExactly("CAL-17", "CAL-18");
        Prepared without = prepare("CP-W5-S4", PLAIN);
        assertThat(ids(without)).containsExactly("CAL-18");
        assertThat(without.title()).isEqualTo("Resting with sounds");
    }

    @Test
    void theExtendedPracticeIsSuggestedOnlyWithEnoughTimeAndLowerAnxiety() {
        assertThat(ids(prepare("CP-W6-S5", PLAIN.withMinutes(45)))).containsExactly("CAL-20");
        assertThat(prepare("CP-W6-S5", PLAIN.withMinutes(30)).choices()).extracting(choice -> choice.activity().id())
                .as("still there, but not by itself").containsExactly("CAL-06", "CAL-20");
        assertThat(prepare("CP-W6-S5", PLAIN.withMinutes(60).withShorterMeditations()).choices()).hasSize(2);
    }

    @Test
    void duringTheHealthAddOnSoundsReplaceTheBodyScan() {
        Prepared scan = prepare(session("CP-W1-S2"), PLAIN, true, null);
        assertThat(ids(scan)).containsExactly("CAL-18");
        assertThat(scan.title()).isEqualTo("Resting with sounds 1");
        assertThat(scan.minutes()).isEqualTo(prepare("CP-W1-S2", PLAIN).minutes());
    }

    @Test
    void lengthFollowsTheTimePerDay() {
        assertThat(prepare("CP-W1-S2", PLAIN.withMinutes(15)).minutes()).as("shortest below 20 minutes").isEqualTo(10);
        assertThat(prepare("CP-W1-S2", PLAIN.withMinutes(30)).minutes()).isEqualTo(15);
        assertThat(prepare("CP-W8-S2", PLAIN.withMinutes(30)).minutes()).isEqualTo(25);
    }

    private static List<Profiles> everyProfile() {
        List<Profiles> profiles = new ArrayList<>();
        for (int minutes : new int[] {15, 30, 45, 120}) {
            for (Breathing breathing : Breathing.values()) {
                for (Journalling journalling : Journalling.values()) {
                    Profiles base = PLAIN.withMinutes(minutes).withBreathing(breathing).withJournalling(journalling);
                    for (Profiles one : List.of(base, base.withImagery())) {
                        for (Profiles two : List.of(one, one.withShorterMeditations())) {
                            profiles.add(two);
                            profiles.add(two.withChairMovement());
                        }
                    }
                }
            }
        }
        return profiles;
    }

    private Prepared prepare(String sessionId, Profiles profile) {
        return prepare(session(sessionId), profile, false, null);
    }

    private Prepared prepare(Session session, Profiles profile, boolean health, String pick) {
        return files.variants().prepare(session, new Person(profile.allocation(), health),
                id -> catalogue.find(id).orElseThrow(() -> new AssertionError(id + " isn't in the catalogue")), pick);
    }

    private Session session(String id) {
        return files.all().stream().flatMap(programme -> programme.session(id).stream()).findFirst().orElseThrow();
    }

    private static List<Session> sessions(Programme programme) {
        return programme.weeks().stream().flatMap(week -> week.sessions().stream()).toList();
    }

    private static List<Chosen> everything(Prepared prepared) {
        return Stream.concat(prepared.parts().stream().map(PreparedPart::activity).filter(one -> one != null),
                prepared.choices().stream()).toList();
    }

    private static List<String> ids(Prepared prepared) {
        return everything(prepared).stream().map(Chosen::activity).map(Activity::id).toList();
    }

    private static List<String> versions(Prepared prepared) {
        return everything(prepared).stream().map(one -> one.version().id()).toList();
    }
}
