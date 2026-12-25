package app.alice.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes {@code docs/sign-off}: the values and texts of this release in plain words, for the people who approve them
 * (M0-6). The prose is in {@code src/test/resources/sign-off}. What stands between {{ and }} there is replaced by what
 * {@code config} says today. It is either the way to a value, as in the messages of the release gate, or one of the
 * words in {@link Page#fill}.
 */
final class SignOffDocument {

    /** README.md comes last, because it lists what the others cover. */
    static final List<String> FILES = List.of("clinical.md", "legal.md", "science.md", "activities.md", "README.md");

    private static final Path TEMPLATES = Path.of("src/test/resources/sign-off");
    private static final Path WEB_APP = Path.of("../web/src");
    private static final String NOTE = "<!-- Generated from config/. Don't edit it here, README.md says how to change it. -->\n\n";
    private static final Pattern EXPRESSION = Pattern.compile("\\{\\{(.+?)}}");
    /** Clinical 2 comes before Clinical 10. */
    private static final Comparator<String> BY_NUMBER = Comparator.comparing((String item) -> item.replaceFirst(" .*", ""))
            .thenComparing(item -> Integer.valueOf(item.replaceFirst(".* ", "")));
    private static final Pattern ITEM = Pattern.compile("## ((?:Clinical|Legal|Science) \\d+)\\. .+");

    private final EvidenceFile evidence;
    private final ConfigPlace config;
    private final SignOffTables tables;
    private final List<String> blockers;
    private final Set<String> open = new TreeSet<>();
    private final Map<String, Set<String>> itemsByKey = new TreeMap<>();
    private final Map<String, String> documents = new LinkedHashMap<>();

    SignOffDocument(ConfigFiles files) {
        Map<String, Object> trees = files.trees();
        this.evidence = files.load("evidence.yaml", EvidenceFile.class);
        Release.Offered offered = files.load("release.yaml", ConfigFiles.ReleaseFile.class).offered();
        this.config = new ConfigPlace("", trees, new TreeSet<>());
        this.tables = new SignOffTables(config, new ReleaseScope(trees, offered), evidence);
        this.blockers = SignOffs.missing(trees, evidence, offered);
        blockers.forEach(blocker -> open.add(keyOf(blocker)));
        tables.questionnairesWithoutWording().forEach(id -> open.add("wording " + id));
        FILES.forEach(file -> documents.put(file, NOTE + new Page().filled(file) + "\n"));
    }

    /** Each document by its file name. */
    Map<String, String> documents() {
        return documents;
    }

    /** What the release gate finds in the config today. */
    List<String> blockers() {
        return blockers;
    }

    /** Which items decide what, by the key that {@link #keyOf} gives a blocker. */
    Map<String, Set<String>> itemsByKey() {
        return itemsByKey;
    }

    /** The values that this release uses and no document shows. */
    List<String> notShown() {
        return usedValues().stream().filter(path -> !config.shown().contains(path)).toList();
    }

    /** Values that a document shows although this release doesn't use them. */
    List<String> shownButNotUsed() {
        List<String> used = usedValues();
        return config.shown().stream().filter(path -> !used.contains(path)).toList();
    }

    private List<String> usedValues() {
        return tables.used(ConfigPlace::isSingleValue).stream().map(ConfigPlace::path).toList();
    }

    /**
     * What has to be settled to remove a blocker: a place that needs approval, an entry of the evidence register, a place
     * that needs evidence or an exemption, or the wording of a questionnaire.
     */
    static String keyOf(String blocker) {
        return blocker.replaceFirst("^.*: evidence (E\\d\\d) isn't signed off$", "$1")
                .replaceFirst("^(.*): no evidence and no agreed exemption$", "exemption $1")
                .replaceFirst("^(.*): (status is .*|no status, so nobody has approved it)$", "$1")
                .replaceFirst("^The exact wording of questionnaire (\\w+) is missing .*$", "wording $1");
    }

    /** One template, filled from top to bottom, so that everything belongs to the item it stands in. */
    private final class Page {

        private String item = "";

        String filled(String file) {
            StringBuilder filled = new StringBuilder();
            for (String line : read(TEMPLATES.resolve(file)).lines().toList()) {
                Matcher heading = ITEM.matcher(line);
                if (heading.matches()) {
                    item = heading.group(1);
                }
                String content = EXPRESSION.matcher(line).replaceAll(found -> Matcher.quoteReplacement(fill(found.group(1))));
                filled.append(content).append('\n');
            }
            return filled.toString().strip();
        }

        private String fill(String expression) {
            String[] words = expression.split(" ", 2);
            String rest = words.length > 1 ? words[1] : "";
            return switch (words[0]) {
                case "include" -> filled(rest);
                case "answer" -> answer(rest);
                case "exemption" -> exemption(rest);
                case "web" -> fromWebApp(rest);
                case "activity" -> tables.activityName(config.text(rest));
                case "period" -> SignOffWords.period(config.text(rest));
                case "words" -> SignOffWords.words(config.text(rest));
                case "Words" -> SignOffWords.sentence(SignOffWords.words(config.text(rest)));
                case "list" -> config.list(rest).replace("*", "\\*");
                case "questions" -> String.valueOf(tables.questionsOn(rest));
                case "services" -> tables.services();
                case "rhythms" -> tables.rhythms();
                case "scripts" -> tables.scripts();
                case "consents" -> tables.consents();
                case "retention" -> tables.retention();
                case "events" -> tables.events();
                case "emails" -> tables.emails();
                case "licences" -> {
                    tables.questionnairesWithoutWording().forEach(id -> decides("wording " + id));
                    yield tables.licences();
                }
                case "scoring" -> tables.scoring();
                case "evidence" -> {
                    tables.usesOfEvidence().keySet().forEach(this::decides);
                    yield tables.evidence();
                }
                case "slots" -> tables.slots();
                case "activities" -> tables.activities();
                case "occasions" -> tables.occasions();
                case "tone" -> tables.tone();
                case "texts" -> tables.texts();
                case "open" -> String.valueOf(open.size());
                case "places" -> places();
                default -> config.text(expression);
            };
        }

        private void decides(String key) {
            itemsByKey.computeIfAbsent(key, any -> new TreeSet<>(BY_NUMBER)).add(item);
        }

        /** @param places what the answer decides, with semicolons between them. Empty if the config has no place for it */
        private String answer(String places) {
            Arrays.stream(places.split("; ")).filter(place -> !place.isEmpty()).forEach(place -> {
                config.at(place.matches("E\\d\\d") ? "evidence.yaml > entries > " + place : place + " > status");
                decides(place);
            });
            List<String> decided = itemsByKey.keySet().stream().filter(key -> itemsByKey.get(key).contains(item)).toList();
            if (!decided.isEmpty() && decided.stream().noneMatch(open::contains)) {
                return "> **Approved.**";
            }
            return "> **Your answer** (approved, change to ..., or a comment):\n>\n> **Name and date:**";
        }

        private String exemption(String place) {
            String studies = config.at(place).has("evidence") ? config.at(place).list("evidence") : "";
            decides("exemption " + place);
            return evidence.exemptions().stream().filter(one -> one.item().equals(place)).findFirst()
                    .map(one -> "*Agreed by %s on %s: %s*".formatted(one.agreedBy(), one.agreedOn(), one.reason()))
                    .orElse(studies.isEmpty() ? "*Not agreed yet.*" : "*Evidence: %s.*".formatted(studies));
        }
    }

    /** A text that the config doesn't have, such as a button. Fails as soon as the web app says something else. */
    private static String fromWebApp(String fileAndText) {
        String[] parts = fileAndText.split(": ", 2);
        if (!read(WEB_APP.resolve(parts[0])).contains(parts[1])) {
            throw new IllegalArgumentException("web/src/%s doesn't say \"%s\" any more. Correct it in %s, too"
                    .formatted(parts[0], parts[1], TEMPLATES));
        }
        return parts[1];
    }

    /** For the developer who enters the answers: what each place in the config is waiting for. */
    private String places() {
        List<List<String>> rows = new ArrayList<>();
        for (ConfigPlace place : tables.used(place -> place.has("status"))) {
            rows.add(List.of("`" + place.path().replace(" > ", "`, `") + "`", itemsFor(place.path()::equals), place.text("status")));
        }
        Map<String, Predicate<String>> others = new LinkedHashMap<>();
        others.put("`evidence.yaml`, `entries`", key -> key.matches("E\\d\\d"));
        others.put("`evidence.yaml`, `exemptions`", key -> key.startsWith("exemption "));
        others.put("Private file with the licensed wording", key -> key.startsWith("wording "));
        others.forEach((name, keys) -> rows.add(List.of(name, itemsFor(keys), open.stream().filter(keys).count() + " open")));
        return SignOffTables.table(List.of("Place in `config/`", "Waits for", "Now"), List.of(45, 40, 15), rows);
    }

    private String itemsFor(Predicate<String> keys) {
        Set<String> items = new TreeSet<>(BY_NUMBER);
        itemsByKey.keySet().stream().filter(keys).map(itemsByKey::get).forEach(items::addAll);
        return String.join(", ", items);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
