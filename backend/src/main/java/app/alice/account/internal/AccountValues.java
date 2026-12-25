package app.alice.account.internal;

import java.math.BigDecimal;

/** The values in {@code config/account.yaml}. */
record AccountValues(String status, int minimumAge, int oldestAge, Steps daysPerWeek, Steps minutesPerDay, Range heightCm,
        Range weightKg, Deletion deletion) {

    AccountValues {
        require(minimumAge >= 18, "minimumAge");
        require(oldestAge > minimumAge, "oldestAge");
    }

    record Steps(int min, int max, int step) {

        Steps {
            require(min >= 1 && step >= 1 && max >= min && (max - min) % step == 0, "daysPerWeek or minutesPerDay");
        }

        boolean allows(int value) {
            return value >= min && value <= max && (value - min) % step == 0;
        }
    }

    record Range(int min, int max) {

        Range {
            require(min >= 1 && max > min, "heightCm or weightKg");
        }

        boolean contains(BigDecimal value) {
            return value.compareTo(BigDecimal.valueOf(min)) >= 0 && value.compareTo(BigDecimal.valueOf(max)) <= 0;
        }
    }

    record Deletion(int daysAfterRequest, int daysAfterWithdrawal, int daysAfterUnfinishedSignup) {

        Deletion {
            require(daysAfterRequest >= 0 && daysAfterRequest <= 30, "deletion.daysAfterRequest");
            require(daysAfterWithdrawal >= 0 && daysAfterWithdrawal <= 30, "deletion.daysAfterWithdrawal");
            require(daysAfterUnfinishedSignup >= 1 && daysAfterUnfinishedSignup <= 30, "deletion.daysAfterUnfinishedSignup");
        }
    }

    private static void require(boolean valid, String field) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid value in config/account.yaml: " + field);
        }
    }
}
