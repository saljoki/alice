package app.alice.config;

import org.springframework.stereotype.Component;

/** What this release offers. Safety is deliberately not here: it can't be switched off. */
@Component
public class Release {

    private final Offered offered;

    Release(ConfigFiles files) {
        this.offered = files.load("release.yaml", ConfigFiles.ReleaseFile.class).offered();
    }

    public Offered offered() {
        return offered;
    }

    /**
     * @param calmProgramme  recommend the Calm Programme to people it fits, and ask the questions it needs
     * @param addOns         offer add-ons for a stressful life area, and ask the life-area questions
     * @param fullProfile    also ask the questionnaires that this release makes little or no use of (Q3)
     */
    public record Offered(boolean calmProgramme, boolean addOns, boolean fullProfile) {
    }
}
