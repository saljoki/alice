package app.alice.checkin.internal;

/** {@code config/checkin.yaml}. */
record CheckinFile(String status, int lateSyncDays, int clockToleranceMinutes) {

    CheckinFile {
        if (lateSyncDays < 0 || clockToleranceMinutes < 0) {
            throw new IllegalArgumentException("checkin.yaml: a period can't be negative");
        }
    }
}
