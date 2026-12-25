package app.alice.assessment;

/** Every number the scoring engine produces. The ID in brackets is the measure in the specification. */
public enum ScoreKey {
    /** 0 to 40 (M03). */
    PSS10,
    /** 21 to 84 (M04). */
    STICSA_STATE, STICSA_STATE_COGNITIVE, STICSA_STATE_SOMATIC,
    /** 21 to 84 (M05). */
    STICSA_TRAIT, STICSA_TRAIT_COGNITIVE, STICSA_TRAIT_SOMATIC,
    /** 4 to 20 each (M06). */
    EXTRAVERSION, AGREEABLENESS, CONSCIENTIOUSNESS, NEUROTICISM, OPENNESS,
    /** 7 to 42 each, higher is better (M07). */
    AUTONOMY, ENVIRONMENTAL_MASTERY, PERSONAL_GROWTH, POSITIVE_RELATIONS, PURPOSE_IN_LIFE, SELF_ACCEPTANCE,
    /** Subscales of the MCOI (M08). */
    HYPERCOMPETITIVE, SELF_DEVELOPMENTAL, ANXIETY_DRIVEN_AVOIDANCE, LACK_OF_INTEREST,
    /** 16 to 80, higher means more vivid imagery (M09). */
    IMAGERY,
    /** 0 to 10 each (M10). */
    LIFE_MONEY, LIFE_WORK, LIFE_UNCERTAINTY, LIFE_HEALTH, LIFE_OTHER,
    /** Days in the past week, 0 to 7 (M12). */
    ACTIVE_DAYS,
    /** 3 to 9 (M13). */
    LONELINESS,
    /** 1 to 7 (M15). */
    PERCEIVED_FITNESS
}
