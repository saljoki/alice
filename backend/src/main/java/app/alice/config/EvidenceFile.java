package app.alice.config;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/** The evidence register, {@code evidence.yaml}. */
record EvidenceFile(List<Entry> entries) {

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

    record Entry(String id, String appliesTo, String claim, String citation, String type, String directness,
            @Nullable String signedOffBy, @Nullable LocalDate signedOffOn) {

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
