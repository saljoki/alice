package app.alice.plan.internal;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

import org.jspecify.annotations.Nullable;

/** The days of one plan week, both included, in the user's own calendar. It always ends on a Sunday (D-46). */
record WeekDates(LocalDate start, LocalDate end) {

    /**
     * The week that a user who has none yet should have now.
     *
     * @param acceptedOn  the day the plan was accepted. The first week starts then
     * @param previousEnd last day of the user's latest week, if there was one. Weeks missed since then are left out
     */
    static WeekDates current(LocalDate today, LocalDate acceptedOn, @Nullable LocalDate previousEnd, int firstWeekMinDays) {
        boolean firstSinceAccepting = previousEnd == null || acceptedOn.isAfter(previousEnd);
        WeekDates first = startingOn(acceptedOn, firstWeekMinDays);
        if (firstSinceAccepting && !first.end.isBefore(today)) {
            return first;
        }
        return new WeekDates(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), sunday(today));
    }

    private static WeekDates startingOn(LocalDate day, int minDays) {
        LocalDate sunday = sunday(day);
        long daysLeft = ChronoUnit.DAYS.between(day, sunday) + 1;
        return new WeekDates(day, daysLeft < minDays ? sunday.plusWeeks(1) : sunday);
    }

    private static LocalDate sunday(LocalDate day) {
        return day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }
}
