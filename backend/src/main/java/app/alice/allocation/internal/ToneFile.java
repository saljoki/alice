package app.alice.allocation.internal;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** {@code config/tone.yaml}. */
record ToneFile(AllocationConfig.Status status, List<String> evidence, List<ToneRules.Rule> rules,
        List<ToneRules.Rule> switchedOff, Map<String, List<String>> bannedWords) {

    ToneFile {
        AllocationConfig.checkSource(status, evidence);
        Objects.requireNonNull(rules);
        Objects.requireNonNull(switchedOff);
        if (bannedWords == null || bannedWords.values().stream().allMatch(List::isEmpty)) {
            throw new IllegalArgumentException("tone.yaml needs the banned words");
        }
    }
}
