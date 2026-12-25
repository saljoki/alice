package app.alice.account.internal;

import org.jspecify.annotations.Nullable;

/** The 18+ check on a birth year (D-30). Only the year is known, so someone who turns 18 this year has to be asked. */
final class AgeCheck {

    private AgeCheck() {
    }

    static boolean isOldEnough(int minimumAge, int currentYear, int birthYear, @Nullable Boolean alreadyHadBirthday) {
        int ageAtEndOfYear = currentYear - birthYear;
        if (ageAtEndOfYear == minimumAge) {
            return Boolean.TRUE.equals(alreadyHadBirthday);
        }
        return ageAtEndOfYear > minimumAge;
    }
}
