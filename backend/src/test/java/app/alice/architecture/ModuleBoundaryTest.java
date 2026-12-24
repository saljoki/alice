package app.alice.architecture;

import java.util.List;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ModuleBoundaryTest {

    private static final String ALICE = "app.alice";
    private static final String FIXTURES = "app.alice.architecture.fixture.";

    private final JavaClasses alice = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages(ALICE);

    @Test
    void aliceFollowsEveryRule() {
        ModuleRules.modulesUseOnlyEachOthersPublicTypes(ALICE).check(alice);
        ModuleRules.modulesHaveNoCycles(ALICE).check(alice);
        ModuleRules.onlyIdentityHandlesEmail(ALICE).check(alice);
    }

    @Test
    void reachingIntoAnotherModuleIsCaughtButUsingItsPublicTypesIsNot() {
        String root = FIXTURES + "reachesin";

        assertThat(violations(ModuleRules.modulesUseOnlyEachOthersPublicTypes(root), root))
                .isNotEmpty()
                .allMatch(violation -> violation.contains("ReachesIn.hidden"));
    }

    @Test
    void aCycleBetweenModulesIsCaught() {
        String root = FIXTURES + "cycle";

        assertThat(violations(ModuleRules.modulesHaveNoCycles(root), root)).hasSize(1);
    }

    @Test
    void readingAnEmailOutsideIdentityIsCaught() {
        String root = FIXTURES + "email";

        assertThat(violations(ModuleRules.onlyIdentityHandlesEmail(root), root))
                .anyMatch(violation -> violation.contains("IdentityApi.emailOf"))
                .anyMatch(violation -> violation.contains("PlanReminder.user_email"))
                .noneMatch(violation -> violation.contains("StoredIdentity"));
    }

    private static List<String> violations(ArchRule rule, String root) {
        return rule.evaluate(new ClassFileImporter().importPackages(root)).getFailureReport().getDetails();
    }
}
