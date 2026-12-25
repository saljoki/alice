package app.alice.safety;

import app.alice.allocation.Copy;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.type;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nothing can switch safety off, test it on some users or personalise it. Safety may use only what is listed here, so
 * the release switches, tone, usage events, Spring profiles and settings from the environment are all out of reach.
 */
class SafetyIndependenceTest {

    private static final DescribedPredicate<JavaClass> ALLOWED = resideInAnyPackage(
            "app.alice.safety..", "app.alice.common..", "java..", "jakarta.validation..", "org.jspecify..",
            "com.fasterxml.jackson.annotation..", "org.springframework.http..", "org.springframework.jdbc..",
            "org.springframework.stereotype..", "org.springframework.transaction.annotation..",
            "org.springframework.web.bind.annotation..")
            .or(type(ConfigFiles.class));

    private static final ArchRule RULE = classes().should().onlyDependOnClassesThat(ALLOWED);

    @Test
    void safetyUsesNothingThatCouldSwitchItOff() {
        RULE.check(new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("app.alice.safety"));
    }

    @ParameterizedTest
    @ValueSource(classes = {UsesTheRelease.class, UsesTone.class, UsesAProfile.class, UsesACondition.class, ReadsTheEnvironment.class})
    void eachWayOfDoingSoIsCaught(Class<?> offender) {
        assertThat(RULE.evaluate(new ClassFileImporter().importClasses(offender)).hasViolation()).isTrue();
    }

    record UsesTheRelease(Release release) {
    }

    record UsesTone(Copy copy) {
    }

    @Profile("test")
    record UsesAProfile() {
    }

    @ConditionalOnProperty("off")
    record UsesACondition() {
    }

    record ReadsTheEnvironment(Environment environment) {
    }
}
