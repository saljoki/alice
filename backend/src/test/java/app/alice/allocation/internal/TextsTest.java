package app.alice.allocation.internal;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import app.alice.allocation.internal.Decision.StyleLine;
import app.alice.allocation.internal.Decision.WhyLine;
import app.alice.allocation.internal.Texts.Text;
import app.alice.allocation.internal.Texts.TextsFile;
import app.alice.allocation.internal.ToneProfile.Dimension;
import app.alice.allocation.internal.ToneProfile.Style;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextsTest {

    private static final TextsFile FILE = Person.FILES.load("texts.yaml", TextsFile.class);
    private static final BannedWords BANNED = new BannedWords(
            Person.FILES.load("tone.yaml", ToneFile.class).bannedWords().values());
    private static final Texts TEXTS = new Texts(FILE, BANNED);

    @TestFactory
    Stream<DynamicTest> noTextContainsABannedWord() {
        return TEXTS.all().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(text -> DynamicTest.dynamicTest(text.getKey(), () -> assertThat(BANNED.firstIn(text.getValue())).isEmpty()));
    }

    /** "Your style" must not hint at need or anxiety either (D-55), which "Why this plan" may put in plain words. */
    @Test
    void styleLinesSayNothingAboutStressOrWorry() {
        assertThat(FILE.style().values()).noneMatch(line -> line.toLowerCase()
                .matches(".*(stress|worr|nervous|tense|need|support|struggl|mood|afraid|calm).*"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Your symptoms are better", "A new TREATMENT", "You\u2019re neurotic", "Don\u2019t miss today",
            "You failed", "Keep your streaks", "This cures worry", "Ask a friend", "Your anxiety", "Your\n group is waiting"})
    void findsBannedWords(String text) {
        assertThat(BANNED.firstIn(text)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Secure your place", "Friendly words", "A mustard seed", "Take your time", "Healthy food"})
    void leavesHarmlessWordsAlone(String text) {
        assertThat(BANNED.firstIn(text)).isEmpty();
    }

    @Test
    void hasTheTextsTheAppShows() {
        assertThat(TEXTS.inTone(ToneProfile.NEUTRAL)).containsOnlyKeys("home.greeting", "home.return_after_break",
                "checkin.done", "activity.done", "activity.skipped", "week.complete", "offer.intro", "reassessment.intro",
                "reminder.daily");
    }

    @Test
    void picksTheVariantOfTheTextsOwnDimensionAndFallsBackToNeutral() {
        Text greeting = new Text("a", "neutral", Dimension.VOICE, Map.of(Style.TOGETHER, "together"));
        assertThat(greeting.inTone(tone(Style.TOGETHER))).isEqualTo("together");
        assertThat(greeting.inTone(tone(Style.YOU_DECIDE))).isEqualTo("neutral");
        assertThat(greeting.inTone(tone(Style.STRUCTURED))).isEqualTo("neutral");
        assertThat(greeting.inTone(ToneProfile.NEUTRAL)).isEqualTo("neutral");
    }

    @Test
    void refusesAFileWithMistakes() {
        assertThatThrownBy(() -> new Text("a", "neutral", Dimension.VOICE, Map.of(Style.QUIET, "quiet")))
                .hasMessageContaining("QUIET");
        assertThatThrownBy(() -> withText(new Text("a", "Your patient friend", null, Map.of()))).hasMessageContaining("banned");
        assertThatThrownBy(() -> withText(new Text("a", "Hello {name}", null, Map.of()))).hasMessageContaining("placeholder");
        assertThatThrownBy(() -> withText(FILE.texts().getFirst())).hasMessageContaining("Two texts");
        assertThatThrownBy(() -> new Texts(new TextsFile(FILE.status(), FILE.texts(), Map.of(), FILE.why()), BANNED))
                .hasMessageContaining(StyleLine.CLEAR_PLAN.name());
    }

    @Test
    void everyLineHasAWording() {
        assertThat(TEXTS.style(List.of(StyleLine.values()))).doesNotContainNull().doesNotHaveDuplicates();
        assertThat(TEXTS.why(List.of(WhyLine.values()))).doesNotContainNull().doesNotHaveDuplicates();
    }

    private static void withText(Text text) {
        new Texts(new TextsFile(FILE.status(), Stream.concat(FILE.texts().stream(), Stream.of(text)).toList(), FILE.style(),
                FILE.why()), BANNED);
    }

    private static ToneProfile tone(Style style) {
        return new ToneProfile(Map.of(style.dimension(), style));
    }
}
