package app.alice.safety;

/** Tells the client to show signposting. The text itself is fixed, bundled with the client and never personalised. */
public record SafetyNotice(Trigger trigger, Display display) {

    public enum Display {
        /** The whole signposting screen. */
        SCREEN,
        /** A help card that doesn't interrupt. */
        CARD
    }
}
