package app.alice.identity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** For finding accounts that nobody uses any more. */
public interface LastUse {

    /** Users who last used Alice before this time, longest ago first. */
    List<UUID> before(Instant time);
}
