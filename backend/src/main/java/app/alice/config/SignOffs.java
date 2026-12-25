package app.alice.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import app.alice.config.Release.Offered;

/**
 * Walks every config file as a tree, so an entry with a new shape can't slip past: wherever a {@code status} or an
 * {@code evidence} appears, it has to be in order, every value needs a status above it, and every rule, measure and
 * activity needs its evidence (principle P1). Leaves out what the release doesn't offer, see {@link ReleaseScope}.
 */
final class SignOffs {

    /** The version with its switches, and the register itself, whose entries each carry their own signature. */
    private static final Set<String> WITHOUT_STATUS = Set.of("release.yaml", "evidence.yaml");

    /** Each rule, measure and activity. Sessions of a programme are found by their parts. */
    private static final Pattern NEEDS_EVIDENCE = Pattern.compile("questionnaires/[^>]+|allocation\\.yaml > [^>]+|tone\\.yaml"
            + "|catalogue/[^>]+ > activities > [^>]+|evidence\\.yaml > others > [^>]+");

    private final EvidenceFile evidence;
    private final ReleaseScope scope;
    private final List<String> found = new ArrayList<>();

    private SignOffs(EvidenceFile evidence, ReleaseScope scope) {
        this.evidence = evidence;
        this.scope = scope;
    }

    /** @param trees each file's content by its name */
    static List<String> missing(Map<String, Object> trees, EvidenceFile evidence, Offered offered) {
        SignOffs signOffs = new SignOffs(evidence, new ReleaseScope(trees, offered));
        trees.forEach(signOffs::checkFile);
        return signOffs.found;
    }

    private void checkFile(String file, Object tree) {
        boolean used = !(tree instanceof Map<?, ?> map) || scope.uses(file, map);
        if (used && !WITHOUT_STATUS.contains(file) && !hasStatus(tree)) {
            found.add(file + ": no status, so nobody has approved it");
        }
        walk(file, tree);
    }

    /** One approved part says nothing about the rest, so every value needs a status above it. */
    private static boolean hasStatus(Object node) {
        return switch (node) {
            case Map<?, ?> map -> map.containsKey("status")
                    || !map.isEmpty() && map.values().stream().allMatch(SignOffs::hasStatus);
            case List<?> list -> !list.isEmpty() && list.stream().allMatch(SignOffs::hasStatus);
            case null, default -> false;
        };
    }

    private void walk(String where, Object node) {
        if (node instanceof Map<?, ?> map) {
            if (!scope.uses(where, map)) {
                return;
            }
            if (map.containsKey("evidence") || needsEvidence(where, map)) {
                checkEvidence(where, map.get("evidence"));
            }
            map.forEach((key, value) -> {
                if (key.equals("status") && !"approved".equals(value)) {
                    found.add(where + ": status is " + value);
                } else if (!key.equals("evidence")) {
                    walk(where + " > " + key, value);
                }
            });
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                Object name = item instanceof Map<?, ?> map && map.get("id") != null ? map.get("id") : i + 1;
                walk(where + " > " + name, item);
            }
        }
    }

    private static boolean needsEvidence(String where, Map<?, ?> node) {
        return NEEDS_EVIDENCE.matcher(where).matches() || where.startsWith("programmes/") && node.containsKey("parts");
    }

    private void checkEvidence(String where, Object value) {
        List<?> ids = value instanceof List<?> list ? list : value == null ? List.of() : List.of(value);
        if (ids.isEmpty() && !evidence.isExempt(where)) {
            found.add(where + ": no evidence and no agreed exemption");
        }
        for (Object id : ids) {
            evidence.find(String.valueOf(id)).ifPresentOrElse(entry -> {
                if (!entry.signed()) {
                    found.add(where + ": evidence " + id + " isn't signed off");
                }
            }, () -> found.add(where + ": evidence " + id + " isn't in evidence.yaml"));
        }
    }
}
