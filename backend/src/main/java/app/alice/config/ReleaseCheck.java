package app.alice.config;

import java.util.List;

/**
 * Something only one module can judge that must be right before real people use this release, such as licensed
 * questionnaire wording. Implement it as a component; {@link ReleaseGate} asks every one.
 */
public interface ReleaseCheck {

    /** What still stands in the way, one plain sentence each. Empty when nothing does. */
    List<String> blockers();
}
