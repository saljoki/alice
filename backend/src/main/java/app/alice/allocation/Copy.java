package app.alice.allocation;

import java.util.Map;
import java.util.UUID;

/** Interface texts in the wording that suits the user (R18). Safety texts are not here: they never vary. */
public interface Copy {

    /** Text by ID. Users without a profile get the neutral wording. */
    Map<String, String> textsFor(UUID userId);
}
