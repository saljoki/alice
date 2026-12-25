package app.alice.checkin.internal;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import org.springframework.stereotype.Component;

@Component
class CheckinPersonalData implements PersonalData {

    private final CheckinRepository repository;

    CheckinPersonalData(CheckinRepository repository) {
        this.repository = repository;
    }

    @Override
    public Set<String> tables() {
        return Set.of("checkin", "checkin_week");
    }

    @Override
    public String section() {
        return "checkins";
    }

    @Override
    public Object export(UUID userId) {
        return new Exported(repository.all(userId), repository.weeks(userId));
    }

    @Override
    public void delete(UUID userId) {
        repository.deleteAll(userId);
    }

    /** @param weeklyAverages what is left of check-ins older than the retention period */
    record Exported(List<CheckinRepository.Stored> days, List<CheckinRepository.Week> weeklyAverages) {
    }
}
