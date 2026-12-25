package app.alice.config;

import static app.alice.config.SignOffWords.known;
import static app.alice.config.SignOffWords.period;
import static app.alice.config.SignOffWords.sentence;
import static app.alice.config.SignOffWords.words;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The parts of {@link SignOffDocument} that go through a whole list of the config. */
final class SignOffTables {

    private static final String PARAGRAPH = "\n\n";
    private static final List<String> OCCASIONS = List.of("onboarding", "week_4", "week_8", "monthly");

    private final ConfigPlace config;
    private final ReleaseScope scope;
    private final EvidenceFile register;

    SignOffTables(ConfigPlace config, ReleaseScope scope, EvidenceFile register) {
        this.config = config;
        this.scope = scope;
        this.register = register;
    }

    /** Every place that this release uses and that fits, in the order of the files. */
    List<ConfigPlace> used(Predicate<ConfigPlace> fits) {
        List<ConfigPlace> found = new ArrayList<>();
        config.parts().forEach(file -> collect(file, fits, found));
        return found;
    }

    private void collect(ConfigPlace place, Predicate<ConfigPlace> fits, List<ConfigPlace> found) {
        if (place.value() instanceof Map<?, ?> map && !scope.uses(place.path(), map)) {
            return;
        }
        if (fits.test(place)) {
            found.add(place);
        }
        place.parts().forEach(part -> collect(part, fits, found));
    }

    // For the clinical reviewer

    String services() {
        List<List<String>> rows = config.at("safety.yaml > resources").parts().stream().map(service -> {
            ConfigPlace action = service.at("action");
            String number = action.text("value") + (action.has("prefill") ? ", with the word " + action.text("prefill") : "");
            return List.of(service.text("name"), service.text("description"), service.text("hours"), action.text("label"), number);
        }).toList();
        return table(List.of("Service", "What it says", "Open", "Button", "Number"), List.of(16, 32, 14, 18, 20), rows);
    }

    String rhythms() {
        return config.at("catalogue/sos.yaml > activities").each("\n", exercise -> {
            ConfigPlace activity = activity(exercise.text("rhythmFrom"));
            ConfigPlace rhythm = activity.at("rhythm");
            int seconds = rhythm.parts().stream().mapToInt(phase -> Integer.parseInt(phase.text("seconds"))).sum();
            return "- **%s:** \"%s\" One round is %s seconds, about %s rounds a minute. %s in the weekly plan, %s as SOS.".formatted(
                    exercise.text("name"), exercise.text("description"),
                    rhythm.each(", ", phase -> "\"%s\" %s".formatted(phase.text("label"), phase.text("seconds"))),
                    "%.1f".formatted(60.0 / seconds).replace(".0", ""), sentence(lengths(activity)), lengths(exercise));
        });
    }

    String scripts() {
        return config.at("catalogue/flexible-plan.yaml > activities").each(PARAGRAPH, activity -> {
            List<String> text = new ArrayList<>(List.of("## " + activity.text("name"),
                    "\"%s\" %s.".formatted(activity.text("description"), sentence(lengths(activity)))));
            if (activity.has("steps")) {
                text.add(numbered(activity.at("steps").parts()));
            }
            activity.at("versions").parts().stream().filter(version -> version.has("steps")).forEach(version -> {
                text.add("**%s minutes%s**".formatted(version.text("minutes"), version.isTrue("eyesOpen") ? ", with open eyes" : ""));
                text.add(numbered(version.at("steps").parts()));
            });
            if (activity.has("prompts")) {
                text.add("To write about:");
                text.add(numbered(activity.at("prompts").parts()));
            }
            return String.join(PARAGRAPH, text);
        });
    }

    // For the legal reviewer

    String consents() {
        return config.at("consents.yaml > consents").each(PARAGRAPH, consent -> "**%s** (%s, version `%s`)\n\n\"%s\"".formatted(
                consent.text("title"), consent.isTrue("required") ? "needed to use Alice" : "optional", consent.text("version"),
                consent.text("text")));
    }

    String retention() {
        Map<String, List<List<String>>> rows = new LinkedHashMap<>();
        for (ConfigPlace table : config.at("retention.yaml > tables").parts()) {
            String title = switch (table.text("sensitivity")) {
                case "health" -> "Health information (basis: %s)";
                case "personal" -> "Other personal data (basis: %s)";
                default -> "Nothing personal";
            };
            String after = table.isTrue("outlivesAccount")
                    ? ", and %s after".formatted(period(config.text("retention.yaml > limits > proofKeptAfterDeletion"))) : "";
            List<String> row = List.of(table.text("purpose"), period(table.text("keep")) + after, table.text("then"));
            List<List<String>> group = rows.computeIfAbsent(title.formatted(words(table.text("basis"))), any -> new ArrayList<>());
            // Both databases have a list of their changes
            if (!group.contains(row)) {
                group.add(row);
            }
        }
        return rows.entrySet().stream().sorted(Comparator.comparing(group -> group.getKey().startsWith("Nothing")))
                .map(group -> "**%s**\n\n%s".formatted(group.getKey(),
                        table(List.of("What", "Kept for", "Then"), List.of(50, 24, 26), group.getValue())))
                .collect(Collectors.joining(PARAGRAPH));
    }

    String events() {
        List<List<String>> rows = config.at("analytics.yaml > events").parts().stream().map(event -> List.of(
                known(SignOffWords.EVENTS, event.name()), event.isTrue("revealsHealth") ? "yes" : "",
                event.at("properties").each(", ", property -> known(SignOffWords.EVENT_PROPERTIES, property.name())))).toList();
        return table(List.of("What is recorded", "About health", "Stored with it"), List.of(34, 12, 54), rows);
    }

    String emails() {
        return config.at("identity.yaml > emails").each(PARAGRAPH, email -> {
            String text = email.text("text").replaceAll("(?<!\n)\n(?!\n)", " ");
            return "Subject: **%s**\n\n%s".formatted(email.text("subject"),
                    text.lines().map(line -> line.isEmpty() ? ">" : "> " + line).collect(Collectors.joining("\n")));
        });
    }

    // For science

    /** Everything that is asked in this release, in the order of the first day. */
    private List<ConfigPlace> asked() {
        return askedOn("onboarding").stream().map(id -> config.at("questionnaires/" + id + ".yaml")).toList();
    }

    private List<String> askedOn(String occasion) {
        return config.at("assessment.yaml > occasions > " + occasion).parts().stream()
                .filter(one -> !one.has("offeredWith")
                        || one.at("offeredWith").parts().stream().anyMatch(feature -> scope.isOn(feature.text())))
                .map(one -> one.text("id")).toList();
    }

    int questionsOn(String occasion) {
        return askedOn(occasion).stream().mapToInt(id -> config.at("questionnaires/" + id + ".yaml > items").parts().size()).sum();
    }

    private static boolean hasWording(ConfigPlace questionnaire) {
        return questionnaire.at("items").parts().stream().allMatch(question -> question.has("text"));
    }

    List<String> questionnairesWithoutWording() {
        return asked().stream().filter(questionnaire -> !hasWording(questionnaire)).map(one -> one.text("id")).toList();
    }

    private static String title(ConfigPlace questionnaire) {
        return known(SignOffWords.QUESTIONNAIRES, questionnaire.text("id"));
    }

    private static String size(ConfigPlace questionnaire) {
        return String.valueOf(questionnaire.at("items").parts().size());
    }

    String licences() {
        List<List<String>> rows = asked().stream().map(questionnaire -> List.of(title(questionnaire), size(questionnaire),
                // Where the wording is stored doesn't matter to the reader
                questionnaire.text("licence").replaceFirst("(,? so the exact wording is here| The wording is loaded from [^.]+)\\.$", "")
                        .replaceFirst("(?<!\\.)$", "."),
                hasWording(questionnaire) ? "there" : "**missing**")).toList();
        return table(List.of("Questionnaire", "Questions", "Permission", "Exact wording"), List.of(32, 14, 38, 16), rows);
    }

    String occasions() {
        List<List<String>> rows = new ArrayList<>();
        for (ConfigPlace questionnaire : asked()) {
            List<String> row = new ArrayList<>(List.of(title(questionnaire)));
            OCCASIONS.forEach(occasion ->
                    row.add(askedOn(occasion).contains(questionnaire.text("id")) ? size(questionnaire) : ""));
            rows.add(row);
        }
        List<String> total = new ArrayList<>(List.of("**Questions in total**"));
        OCCASIONS.forEach(occasion -> total.add("**%s**".formatted(questionsOn(occasion))));
        rows.add(total);
        return table(List.of("In this order", "At the start", "Week 4", "Week 8", "Later, every 4 weeks"),
                List.of(44, 14, 12, 12, 18), rows);
    }

    String scoring() {
        return asked().stream().filter(questionnaire -> !questionnaire.at("scores").parts().isEmpty()).map(questionnaire -> {
            List<ConfigPlace> questions = questionnaire.at("items").parts();
            String text = "### %s\n\nAbout: \"%s\". Instruction: \"%s\" Answers: %s.\n\n%s".formatted(title(questionnaire),
                    questionnaire.text("recall"), questionnaire.text("instruction"), answers(questionnaire.at("scale")),
                    table(List.of("Result", "Questions added up", "Range"), List.of(26, 42, 32), questionnaire.at("scores").parts()
                            .stream().map(score -> List.of(score.text("name"), addedUp(questions, score), range(score))).toList()));
            return hasWording(questionnaire)
                    ? text + "\n\nThe exact wording:\n\n" + numbered(questions.stream().map(one -> one.at("text")).toList()) : text;
        }).collect(Collectors.joining(PARAGRAPH));
    }

    private static String answers(ConfigPlace scale) {
        if (scale.text("type").equals("slider")) {
            return "%s (\"%s\") to %s (\"%s\")".formatted(scale.text("min"), scale.text("minLabel"), scale.text("max"),
                    scale.text("maxLabel"));
        }
        return scale.at("options").each(", ", option -> option.text("label").startsWith(option.text("value"))
                ? option.text("label") : "%s \"%s\"".formatted(option.text("value"), option.text("label")));
    }

    private static String addedUp(List<ConfigPlace> questions, ConfigPlace score) {
        if (!score.has("subscale") && questions.stream().noneMatch(question -> question.isTrue("reversed"))) {
            return "All";
        }
        return questions.stream()
                .filter(question -> !score.has("subscale") || question.text("subscale").equals(score.text("subscale")))
                .map(question -> question.text("number") + (question.isTrue("reversed") ? " R" : ""))
                .collect(Collectors.joining(", "));
    }

    private static String range(ConfigPlace score) {
        String range = "%s to %s.".formatted(score.text("lowest"), score.text("highest"));
        if (!score.text("meaning").startsWith(range)) {
            throw new IllegalArgumentException("%s doesn't start with its range, %s".formatted(score.at("meaning").path(), range));
        }
        return score.text("meaning");
    }

    /** What each study supports in this release, by its ID. */
    Map<String, Set<String>> usesOfEvidence() {
        Map<String, Set<String>> uses = new TreeMap<>();
        used(place -> place.has("evidence")).forEach(place -> place.at("evidence").parts().forEach(id ->
                uses.computeIfAbsent(id.text(), any -> new LinkedHashSet<>()).add(subject(place))));
        return uses;
    }

    private static String subject(ConfigPlace place) {
        return switch (place.path().replaceFirst(" > .*", "")) {
            case "allocation.yaml", "evidence.yaml" -> known(SignOffWords.RULES, place.name());
            case "tone.yaml" -> "tone of the texts";
            case "catalogue/sos.yaml" -> place.text("name") + " (SOS)";
            case "catalogue/flexible-plan.yaml" -> place.text("name");
            default -> title(place);
        };
    }

    String evidence() {
        return usesOfEvidence().entrySet().stream().map(use -> {
            ConfigPlace study = config.at("evidence.yaml > entries > " + use.getKey());
            String signature = register.find(use.getKey()).filter(EvidenceFile.Entry::signed)
                    .map(signed -> "Signed off by %s on %s.".formatted(signed.signedOffBy(), signed.signedOffOn()))
                    .orElse("Not signed off yet.");
            // A backslash at the end of a line starts a new one, on GitHub and in Word
            return "**%s. %s**\n\nSource: %s%s\\\nKind: %s. Fit: %s.\\\nUsed for: %s. *%s*".formatted(use.getKey(),
                    study.text("claim"), study.text("citation"), study.has("links") ? study.at("links").each("", SignOffTables::link) : "",
                    study.text("type"), study.text("directness"), String.join(", ", use.getValue()), signature);
        }).collect(Collectors.joining(PARAGRAPH));
    }

    private static String link(ConfigPlace link) {
        String address = link.text().replaceFirst("^https://(www\\.)?", "");
        return ", [%s](%s)".formatted(address.startsWith("doi.org/") ? address : address.replaceFirst("/.*", ""), link.text());
    }

    String slots() {
        List<List<String>> rows = config.at("plan.yaml > slots").parts().stream().map(week -> {
            List<String> row = new ArrayList<>(List.of(week.at("focusAreas").each(" and ", area -> sentence(area.text()))));
            week.at("order").parts().forEach(slot -> row.add(sentence(slot.text("pillar"))
                    + (slot.has("activity") ? ": " + activityName(slot.text("activity")) : "")));
            return row;
        }).toList();
        return table(List.of("Focus", "First", "Second", "Third"), List.of(28, 24, 24, 24), rows);
    }

    String activities() {
        List<List<String>> rows = config.at("catalogue/flexible-plan.yaml > activities").parts().stream().map(activity -> List.of(
                activity.text("name"), sentence(activity.list("pillars")), lengths(activity),
                activity.has("recommendedFor")
                        ? activity.at("recommendedFor").each(", ", people -> known(SignOffWords.CONDITIONS, people.text())) : "",
                activity.list("evidence"))).toList();
        return table(List.of("Activity", "Counts as", "Lengths", "Especially for people with", "Evidence"),
                List.of(24, 14, 20, 28, 14), rows);
    }

    String tone() {
        List<List<String>> rows = new ArrayList<>();
        config.at("tone.yaml > rules").parts().forEach(rule -> rows.add(List.of(who(rule), style(rule))));
        config.at("tone.yaml > switchedOff").parts().forEach(rule ->
                rows.add(List.of(who(rule), style(rule) + ". *Off in this release*")));
        return table(List.of("People with", "Get texts that are"), List.of(40, 60), rows);
    }

    private static String style(ConfigPlace rule) {
        return known(SignOffWords.STYLES, rule.text("style"));
    }

    private static String who(ConfigPlace rule) {
        return sentence(words(rule.text("score")))
                + (rule.has("atLeast") ? " %s or more".formatted(rule.text("atLeast")) : " %s or less".formatted(rule.text("atMost")));
    }

    String texts() {
        Map<String, String> people = config.at("tone.yaml > rules").parts().stream()
                .collect(Collectors.toMap(rule -> rule.text("style"), SignOffTables::who));
        return config.at("texts.yaml > texts").each(PARAGRAPH, text -> "**%s.** \"%s\"\n\n%s".formatted(
                known(SignOffWords.TEXT_PLACES, text.name()), text.text("neutral"), text.at("variants").each("\n",
                        variant -> "- %s: \"%s\"".formatted(known(people, variant.name()), variant.text()))));
    }

    // For all of them

    private ConfigPlace activity(String id) {
        return config.at("catalogue/%s.yaml > activities > %s".formatted(id.startsWith("SOS") ? "sos" : "flexible-plan", id));
    }

    String activityName(String id) {
        return activity(id).text("name");
    }

    private static String lengths(ConfigPlace activity) {
        return activity.at("versions").each(", ", version -> version.text("minutes")).replaceFirst(", (\\d+)$", " or $1") + " minutes";
    }

    private static String numbered(List<ConfigPlace> lines) {
        return IntStream.range(0, lines.size()).mapToObj(i -> "%d. %s".formatted(i + 1, lines.get(i).text()))
                .collect(Collectors.joining("\n"));
    }

    /** @param widths in per cent. Pandoc takes them from the number of dashes, GitHub ignores them */
    static String table(List<String> header, List<Integer> widths, List<List<String>> rows) {
        List<String> lines = new ArrayList<>();
        lines.add("| " + String.join(" | ", header) + " |");
        lines.add(widths.stream().map("-"::repeat).collect(Collectors.joining("|", "|", "|")));
        rows.forEach(row -> lines.add("| " + String.join(" | ", row) + " |"));
        return String.join("\n", lines);
    }
}
