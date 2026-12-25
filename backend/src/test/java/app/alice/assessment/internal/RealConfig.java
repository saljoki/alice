package app.alice.assessment.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/** The config files as shipped, without a database or a web server. */
final class RealConfig {

    static final ConfigFiles FILES = new AnnotationConfigApplicationContext(ConfigFiles.class).getBean(ConfigFiles.class);
    static final Questionnaires QUESTIONNAIRES = new Questionnaires(FILES, "");
    static final AssessmentSettings SETTINGS = FILES.load("assessment.yaml", AssessmentSettings.class);

    private RealConfig() {
    }
}
