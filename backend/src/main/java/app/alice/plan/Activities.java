package app.alice.plan;

import java.util.List;
import java.util.Optional;

public interface Activities {

    Optional<Activity> find(String activityId);

    List<Activity> offeredIn(Activity.OfferedIn place);
}
