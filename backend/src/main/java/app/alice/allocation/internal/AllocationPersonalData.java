package app.alice.allocation.internal;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import org.springframework.stereotype.Component;

@Component
class AllocationPersonalData implements PersonalData {

    private static final String ABOUT = """
            How your plan was worked out. Each decision shows the answers it used (inputs), the rules that applied (rules), \
            what they recommended (result), and what you did with it (offerStatus). Choices are the plans you chose, \
            oldest first. The last one is the plan you have now.""";

    private final AllocationStore store;

    AllocationPersonalData(AllocationStore store) {
        this.store = store;
    }

    @Override
    public Set<String> tables() {
        return Set.of("allocation", "allocation_choice");
    }

    @Override
    public String section() {
        return "plan_decisions";
    }

    @Override
    public Object export(UUID userId) {
        return new Export(ABOUT, store.all(userId), store.allChoices(userId));
    }

    @Override
    public void delete(UUID userId) {
        store.deleteAll(userId);
    }

    record Export(String about, List<AllocationStore.Stored> decisions, List<AllocationStore.Choice> choices) {
    }
}
