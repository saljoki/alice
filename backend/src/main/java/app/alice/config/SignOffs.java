package app.alice.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walks every config file as a tree, so an entry with a new shape can't slip past: wherever a {@code status} or an
 * {@code evidence} appears, it has to be in order, and every file needs a status somewhere.
 */
final class SignOffs {

    /** The version with its switches, and the register itself, whose entries each carry their own signature. */
    private static final Set<String> WITHOUT_STATUS = Set.of("release.yaml", "evidence.yaml");

    private SignOffs() {
    }

    /** @param trees each file's content by its name */
    static List<String> missing(Map<String, Object> trees, EvidenceFile evidence) {
        List<String> found = new ArrayList<>();
        trees.forEach((file, tree) -> {
            if (!WITHOUT_STATUS.contains(file) && !mentionsStatus(tree)) {
                found.add(file + ": no status, so nobody has approved it");
            }
            walk(file, tree, evidence, found);
        });
        return found;
    }

    private static boolean mentionsStatus(Object node) {
        if (node instanceof Map<?, ?> map) {
            return map.containsKey("status") || map.values().stream().anyMatch(SignOffs::mentionsStatus);
        }
        return node instanceof List<?> list && list.stream().anyMatch(SignOffs::mentionsStatus);
    }

    private static void walk(String where, Object node, EvidenceFile evidence, List<String> found) {
        if (node instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                if (key.equals("status") && !"approved".equals(value)) {
                    found.add(where + ": status is " + value);
                } else if (key.equals("evidence")) {
                    checkEvidence(where, value, evidence, found);
                } else {
                    walk(where + " > " + key, value, evidence, found);
                }
            });
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                Object name = item instanceof Map<?, ?> map && map.get("id") != null ? map.get("id") : i + 1;
                walk(where + " > " + name, item, evidence, found);
            }
        }
    }

    private static void checkEvidence(String where, Object value, EvidenceFile evidence, List<String> found) {
        List<?> ids = value instanceof List<?> list ? list : value == null ? List.of() : List.of(value);
        if (ids.isEmpty()) {
            found.add(where + ": evidence is empty");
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
