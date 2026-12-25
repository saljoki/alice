package app.alice;

import java.net.URI;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.servlet.Filter;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

/**
 * Ready-made people for trying things out (M1-11). Each one signs up and then uses the API like the web app, day by day
 * from the past until now. So everything about them follows the rules, and nothing is put into the database by hand.
 */
@TestComponent
@RestController
@RequestMapping("/local/people")
class SamplePeople {

    /**
     * Someone with few troubles who is active enough, except for the answers named here: for a whole questionnaire or for
     * one item. Whatever isn't named gets the lowest answer.
     */
    enum Sample {
        JUST_JOINED("Has just joined. “About you” comes next.", 0, Map.of()),
        HALFWAY("Is halfway through the questionnaires.", 0, Map.of()),
        OFFER_CALM("Has answered everything and waits for the first plan. The focus is on Calm.", 0, Map.of()),
        OFFER_MOVE("The same, but isn’t active and doesn’t feel fit: Move, and resonance breathing.", 0,
                Map.of("active_days", 0, "fitness", 2)),
        OFFER_CONNECT("The same, but is lonely: Connect.", 0, Map.of("loneliness", 3)),
        OFFER_MOVE_AND_CONNECT("The same, but is lonely and not active: Move and Connect.", 0,
                Map.of("active_days", 0, "loneliness", 3)),
        OFFER_ANXIOUS("The same, but is often anxious: help shows up (S3), box breathing, shorter meditations.", 0,
                Map.of("sticsa_trait", 3)),
        OFFER_PROGRAMME("The same, but is very tense and likes order: the Calm Programme, if it is switched on.", 0,
                Map.of("sticsa_state", 3, "mini_ipip.q3", 5, "mini_ipip.q13", 5)),
        HIGH_STRESS("Had five days with very high stress in a row: help stays on Home (S2).", 5, Map.of()),
        THREE_WEEKS("Is three weeks in, with check-ins, activities and ratings.", 21, Map.of()),
        DAY_28("Is on day 28: the questions of week 4 are due.", 28, Map.of());

        private static final Map<String, Integer> USUAL = Map.of("active_days", 4, "fitness", 5);

        private final String description;
        private final int days;
        private final Map<String, Integer> answers;

        /** @param days how long ago they joined. They have used Alice since, but not yet today */
        Sample(String description, int days, Map<String, Integer> answers) {
            this.description = description;
            this.days = days;
            this.answers = answers;
        }

        private int answer(String questionnaire, String item, int lowest) {
            return answers.getOrDefault(questionnaire + "." + item,
                    answers.getOrDefault(questionnaire, USUAL.getOrDefault(questionnaire, lowest)));
        }
    }

    private static final ZoneId HOME = ZoneId.of("Europe/London");

    private final WebApplicationContext application;
    private final LocalMailConfiguration.LocalMail mail;
    private final LocalTools.ShiftedClock clock;

    SamplePeople(WebApplicationContext application, LocalMailConfiguration.LocalMail mail, LocalTools.ShiftedClock clock) {
        this.application = application;
        this.mail = mail;
        this.clock = clock;
    }

    @GetMapping(produces = "text/html;charset=UTF-8")
    String choose(CsrfToken token) {
        return Arrays.stream(Sample.values()).map(who -> "<p><button name=\"who\" value=\"%s\">%s</button> %s</p>\n"
                .formatted(who, who.name().toLowerCase().replace('_', ' '), who.description))
                .collect(Collectors.joining("", """
                        <!DOCTYPE html>
                        <html lang="en"><title>Sample people</title>
                        <h1>Who do you want to be?</h1>
                        <p>Every press makes a new person and signs this browser in as them.</p>
                        <form method="post"><input type="hidden" name="%s" value="%s">
                        """.formatted(token.getParameterName(), token.getToken()), "</form></html>"));
    }

    @PostMapping
    ResponseEntity<Void> become(@RequestParam Sample who) {
        String address = "%s-%s@example.com".formatted(who.name().toLowerCase().replace('_', '-'),
                UUID.randomUUID().toString().substring(0, 8));
        Browser theirs = browser();
        ZonedDateTime now = clock.instant().atZone(HOME);
        for (int day = 0; day <= who.days; day++) {
            int today = day;
            clock.at(now.minusDays(who.days - day).toInstant(), () -> {
                if (today == 0) {
                    join(who, theirs, address);
                }
                if (today < who.days) {
                    useAlice(who, theirs, today);
                }
            });
        }
        Browser yours = browser();
        MvcTestResult signedIn = ok(yours.verify(address, yours.requestCode(address)));
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create("/"))
                .header(HttpHeaders.SET_COOKIE, signedIn.getResponse().getHeaders(HttpHeaders.SET_COOKIE).toArray(String[]::new))
                .build();
    }

    private Browser browser() {
        Filter security = application.getBean("springSecurityFilterChain", Filter.class);
        return new Browser(MockMvcTester.from(application, builder -> builder.addFilters(security).build()), mail);
    }

    private static void join(Sample who, Browser browser, String address) {
        ok(browser.signUp(address));
        if (who == Sample.JUST_JOINED) {
            return;
        }
        ok(browser.put("/api/profile", """
                {"daysPerWeek": 5, "minutesPerDay": 30, "willingToFollowPlan": true, "heightCm": 172, "weightKg": 68}"""));
        String next = next(browser);
        for (int done = 0; next != null && !(who == Sample.HALFWAY && done == 5); done++) {
            complete(next, who, browser);
            next = next(browser);
        }
        if (who.days > 0) {
            String offer = Browser.read(ok(browser.get("/api/allocation")), "$.offer.id");
            ok(browser.post("/api/allocation/offers/" + offer + "/accept", "{}"));
        }
    }

    private static String next(Browser browser) {
        return Browser.read(ok(browser.get("/api/assessments/due")), "$.next");
    }

    private static void complete(String questionnaire, Sample who, Browser browser) {
        String path = "/api/assessments/questionnaires/" + questionnaire;
        MvcTestResult questions = ok(browser.get(path));
        int lowest = switch (Browser.<String>read(questions, "$.scale.type")) {
            case "choice" -> Browser.<Integer>read(questions, "$.scale.options[0].value");
            case "slider" -> Browser.<Integer>read(questions, "$.scale.min");
            default -> 0;
        };
        ok(browser.post(path + "/complete", Browser.<List<String>>read(questions, "$.items[*].id").stream()
                .map(item -> "\"%s\": %d".formatted(item, who.answer(questionnaire, item, lowest)))
                .collect(Collectors.joining(", ", "{\"answers\": {", "}}"))));
    }

    /** A check-in on most days, and an activity on every third. */
    private void useAlice(Sample who, Browser browser, int day) {
        boolean stressed = who == Sample.HIGH_STRESS;
        if (stressed || day % 8 != 3) {
            String today = Browser.read(ok(browser.get("/api/me")), "$.today");
            ok(browser.put("/api/checkins/" + today, "{\"stress\": %d, \"mood\": %d, \"recordedAt\": \"%s\"}"
                    .formatted(stressed ? 9 : 3 + day * 3 % 5, stressed ? 2 : 5 + day % 3, clock.instant())));
        }
        List<String> planned = Browser.read(ok(browser.get("/api/plan/week")), "$.slots[?(@.status == 'planned')].id");
        if (day % 3 == 0 && !planned.isEmpty()) {
            String slot = "/api/plan/slots/" + planned.getFirst();
            ok(browser.post(slot + "/complete", "{\"completionId\": \"%s\", \"durationSeconds\": 600, \"stoppedEarly\": false}"
                    .formatted(UUID.randomUUID())));
            ok(browser.post(slot + "/rating", "{\"rating\": %d}".formatted(3 + day / 3 % 3)));
        }
    }

    private static MvcTestResult ok(MvcTestResult result) {
        if (result.getResponse().getStatus() >= 300) {
            throw new IllegalStateException("%s %s gave %d".formatted(result.getRequest().getMethod(),
                    result.getRequest().getRequestURI(), result.getResponse().getStatus()));
        }
        return result;
    }
}
