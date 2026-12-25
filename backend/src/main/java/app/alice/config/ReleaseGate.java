package app.alice.config;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Keeps drafts away from real people (M0-7): the application doesn't start while anything in {@code config} that this
 * release uses is unapproved. Local runs, tests and staging set {@code alice.release.allow-draft=true} and get a warning instead.
 */
@Component
class ReleaseGate {

    private static final Logger log = LoggerFactory.getLogger(ReleaseGate.class);

    ReleaseGate(ConfigFiles files, List<ReleaseCheck> checks,
            @Value("${alice.release.allow-draft:false}") boolean allowDraft) {
        List<String> blockers = new ArrayList<>(SignOffs.missing(files.trees(), files.load("evidence.yaml", EvidenceFile.class),
                files.load("release.yaml", ConfigFiles.ReleaseFile.class).offered()));
        checks.forEach(check -> blockers.addAll(check.blockers()));

        if (blockers.isEmpty()) {
            return;
        }
        if (!allowDraft) {
            throw new IllegalStateException("Release %s isn't ready for real people. %d blockers:%n- %s"
                    .formatted(files.releaseId(), blockers.size(), String.join(System.lineSeparator() + "- ", blockers)));
        }
        log.warn("Release {} contains drafts: {} blockers would stop it in production", files.releaseId(), blockers.size());
    }
}
