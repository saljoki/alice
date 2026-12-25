package app.alice.safety;

/** S5 comes with group chat, which is not in this release. */
public enum Trigger {
    /** Yes to the safety question. */
    S1,
    /** Very high stress in most recent check-ins. */
    S2,
    /** A high questionnaire score. */
    S3,
    /** The user asked for more help. */
    S4
}
