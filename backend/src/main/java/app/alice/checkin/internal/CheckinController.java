package app.alice.checkin.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import app.alice.checkin.Checkins.Checkin;
import app.alice.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkins")
class CheckinController {

    private final CheckinService checkins;

    CheckinController(CheckinService checkins) {
        this.checkins = checkins;
    }

    @PutMapping("/{date}")
    CheckinService.Saved save(@CurrentUser UUID userId, @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody Entry entry) {
        return checkins.save(userId, new Checkin(date, entry.stress(), entry.mood()), entry.recordedAt());
    }

    @GetMapping
    Trend trend(@CurrentUser UUID userId, @RequestParam(defaultValue = "14") @Min(1) @Max(366) int days) {
        CheckinService.Trend trend = checkins.trend(userId, days);
        return new Trend(trend.today(), trend.days().stream().map(Day::of).toList());
    }

    record Entry(@NotNull @Min(0) @Max(10) Integer stress, @NotNull @Min(0) @Max(10) Integer mood,
            @NotNull Instant recordedAt) {
    }

    record Trend(LocalDate today, List<Day> days) {
    }

    record Day(LocalDate date, @Nullable Values checkin) {

        static Day of(CheckinService.Day day) {
            Checkin checkin = day.checkin();
            return new Day(day.date(), checkin == null ? null : new Values(checkin.stress(), checkin.mood()));
        }
    }

    record Values(int stress, int mood) {
    }
}
