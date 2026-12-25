package app.alice.config;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/**
 * The evidence register, {@code evidence.yaml}.
 *
 * @param others     rules and measures whose values have no evidence field next to them
 * @param exemptions agreed exceptions for a rule, measure or activity without evidence (M0-7)
 */
record EvidenceFile(List<Entry> entries, List<Other> others, List<Exemption> exemptions) {

    EvidenceFile {
        Set<String> ids = new HashSet<>();
        for (Entry entry : entries) {
            if (!ids.add(entry.id())) {
                throw new IllegalArgumentException("evidence.yaml lists " + entry.id() + " twice");
            }
        }
    }

    Optional<Entry> find(String id) {
        return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
    }

    boolean isExempt(String item) {
        return exemptions.stream().anyMatch(exemption -> exemption.item().equals(item));
    }

    record Other(String id, String name, List<String> evidence) {
    }

    /** @param item as the release gate names it, for example {@code questionnaires/fitness.yaml} */
    record Exemption(String item, String reason, String agreedBy, LocalDate agreedOn) {

        Exemption {
            if (!StringUtils.hasText(item) || !StringUtils.hasText(reason) || !StringUtils.hasText(agreedBy) || agreedOn == null) {
                throw new IllegalArgumentException("evidence.yaml: an exemption needs an item, a reason, a name and a date");
            }
        }
    }

    /** @param links where to read the source. Null if none was looked up */
    record Entry(String id, String appliesTo, String claim, String citation, @Nullable List<String> links, String type,
            String directness, @Nullable String signedOffBy, @Nullable LocalDate signedOffOn) {

        Entry {
            if (id == null || !id.matches("E\\d{2}")) {
                throw new IllegalArgumentException("Not an evidence ID: " + id);
            }
            if (!StringUtils.hasText(claim) || !StringUtils.hasText(citation)) {
                throw new IllegalArgumentException(id + " needs a claim and a citation");
            }
            if (StringUtils.hasText(signedOffBy) != (signedOffOn != null)) {
                throw new IllegalArgumentException(id + " needs both a name and a date to be signed off");
            }
        }

        boolean signed() {
            return signedOffOn != null;
        }
    }
}
