package app.alice.config;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import app.alice.config.Release.Offered;

/**
 * Which parts of the config this release uses. The drafts of a programme that is switched off don't hold up the
 * release, and count again as soon as {@code release.yaml} switches it on. Anything not known here counts as used.
 *
 * @param trees each file's content by its name
 */
record ReleaseScope(Map<String, Object> trees, Offered offered) {

    /** Files and sections that only matter with something that can be off. Never add anything from safety.yaml. */
    private static final Map<String, Predicate<Offered>> ONLY_WITH = Map.of(
            "programmes/calm.yaml", Offered::calmProgramme,
            "programmes/add-ons.yaml", Offered::addOns,
            "programmes/variants.yaml", offered -> offered.calmProgramme() || offered.addOns(),
            "allocation.yaml > addOn", Offered::addOns,
            "allocation.yaml > chairMovement", Offered::calmProgramme,
            "allocation.yaml > imagery", offered -> offered.calmProgramme() || offered.fullProfile(),
            // Only logged. Start to Run (R4) has no switch yet: name it here when it gets one.
            "allocation.yaml > startToRun", offered -> false,
            "evidence.yaml > others > M14", Offered::calmProgramme,
            "evidence.yaml > others > M16", Offered::calmProgramme);

    /** @param where the file and the way to the node, as in the gate's messages */
    boolean uses(String where, Map<?, ?> node) {
        if (!ONLY_WITH.getOrDefault(where, offered -> true).test(offered)) {
            return false;
        }
        if (where.startsWith("questionnaires/") && node.containsKey("items")) {
            return isAsked(node.get("id"));
        }
        if (where.startsWith("catalogue/")) {
            return node.get("activities") instanceof List<?> activities && !activities.isEmpty()
                    ? activities.stream().anyMatch(this::isOffered) : isOffered(node);
        }
        return true;
    }

    private boolean isOffered(Object activity) {
        return !(activity instanceof Map<?, ?> map && map.get("offeredIn") instanceof List<?> places)
                || places.stream().anyMatch(this::isOn);
    }

    /** By assessment.yaml. One that is no longer listed there counts, because people may have answered it. */
    private boolean isAsked(Object id) {
        boolean listed = false;
        if (trees.get("assessment.yaml") instanceof Map<?, ?> settings && settings.get("occasions") instanceof Map<?, ?> occasions) {
            for (Object occasion : occasions.values()) {
                for (Object entry : occasion instanceof List<?> entries ? entries : List.of()) {
                    if (entry instanceof Map<?, ?> asked && Objects.equals(asked.get("id"), id)) {
                        if (!(asked.get("offeredWith") instanceof List<?> features) || features.stream().anyMatch(this::isOn)) {
                            return true;
                        }
                        listed = true;
                    }
                }
            }
        }
        return !listed;
    }

    private boolean isOn(Object feature) {
        return switch (String.valueOf(feature).toLowerCase(Locale.ROOT)) {
            case "calm_programme" -> offered.calmProgramme();
            case "add_on", "add_ons" -> offered.addOns();
            case "full_profile" -> offered.fullProfile();
            default -> true;
        };
    }
}
