package app.alice.architecture.fixture.safetyswitch.safety;

import app.alice.architecture.fixture.safetyswitch.config.ConfigFiles;
import app.alice.architecture.fixture.safetyswitch.config.Release;

class Trigger {

    private final ConfigFiles allowed = new ConfigFiles();

    boolean fires(Release release) {
        return release.offered();
    }
}
