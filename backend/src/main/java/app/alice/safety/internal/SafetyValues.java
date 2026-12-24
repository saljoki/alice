package app.alice.safety.internal;

import app.alice.config.ConfigFiles;
import org.springframework.stereotype.Component;

/** The thresholds and texts in force. Reading them at start-up is what checks their bounds. */
@Component
class SafetyValues {

    private final SafetyFile file;
    private final SafetyRules rules;
    private final String releaseId;

    SafetyValues(ConfigFiles configFiles) {
        this.file = configFiles.load("safety.yaml", SafetyFile.class);
        this.rules = new SafetyRules(file.triggers().s2(), file.triggers().s3());
        this.releaseId = configFiles.releaseId();
    }

    SafetyFile file() {
        return file;
    }

    SafetyRules rules() {
        return rules;
    }

    String releaseId() {
        return releaseId;
    }
}
