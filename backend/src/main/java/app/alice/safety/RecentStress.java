package app.alice.safety;

import java.util.List;
import java.util.UUID;

/** Daily stress as safety needs it. The check-in module provides it, because it depends on safety and not the reverse. */
public interface RecentStress {

    /** Stress of the latest completed check-ins, newest first, whatever their age. Fewer if there are fewer. */
    List<Integer> newestFirst(UUID userId, int count);
}
