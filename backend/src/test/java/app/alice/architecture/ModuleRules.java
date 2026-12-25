package app.alice.architecture;

import java.lang.reflect.Executable;
import java.lang.reflect.Parameter;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.core.domain.properties.HasName;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Qualifier;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackages;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleName;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * The rules between modules. A module is a package directly under the root. Other modules may use the types in that
 * package, but nothing in a package below it.
 */
final class ModuleRules {

    private ModuleRules() {
    }

    static ArchRule modulesUseOnlyEachOthersPublicTypes(String root) {
        return classes().that().resideInAPackage(root + "..").should(new ArchCondition<>("not reach into another module") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass().getBaseComponentType();
                    if (isInsideAModule(root, target) && !moduleOf(root, origin).equals(moduleOf(root, target))) {
                        events.add(SimpleConditionEvent.violated(origin, dependency.getDescription()));
                    }
                }
            }
        });
    }

    static ArchRule modulesHaveNoCycles(String root) {
        return slices().matching(root + ".(*)..").should().beFreeOfCycles();
    }

    /**
     * Spring hands out identity's database beans to anyone who asks for them by name. Outside identity, nothing needs
     * to choose a bean that way yet. Narrow this rule if that changes.
     */
    static ArchRule onlyIdentityChoosesBeansByName(String root) {
        return noClasses().that().resideInAPackage(root + "..").and().resideOutsideOfPackage(root + ".identity..")
                .should().dependOnClassesThat().belongToAnyOf(Qualifier.class, Resource.class);
    }

    /** No release switch, experiment, tone or allocation can change what safety does (M0-8), because it can't see them. */
    static ArchRule safetyDependsOnNothingThatCanSwitchItOff(String root) {
        return noClasses().that().resideInAPackage(root + ".safety..")
                .should().dependOnClassesThat(resideInAPackage(root + "..")
                        .and(resideOutsideOfPackages(root + ".safety..", root + ".common.."))
                        .and(not(simpleName("ConfigFiles"))));
    }

    /**
     * Checks the names of types, fields, methods and parameters. Covers the public types of identity too, so that it
     * can't offer an email address to other modules.
     */
    static ArchRule onlyIdentityHandlesEmail(String root) {
        return classes().that().resideInAPackage(root + "..").and().resideOutsideOfPackage(root + ".identity.*..")
                .should(new ArchCondition<>("not declare anything named after an email address") {
                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        rejectEmailName(type, type.getSimpleName(), events);
                        for (JavaMember member : type.getAllMembers()) {
                            rejectEmailName(member, member.getName(), events);
                            if (member.reflect() instanceof Executable executable) {
                                for (Parameter parameter : executable.getParameters()) {
                                    rejectEmailName(member, parameter.getName(), events);
                                }
                            }
                        }
                    }
                });
    }

    private static <T extends HasName.AndFullName> void rejectEmailName(T named, String name, ConditionEvents events) {
        if (name.toLowerCase().replace("_", "").contains("email")) {
            events.add(SimpleConditionEvent.violated(named, named.getFullName() + " is outside identity's own code"));
        }
    }

    private static boolean isInsideAModule(String root, JavaClass type) {
        return type.getPackageName().startsWith(root + ".") && !type.getPackageName().equals(root + "." + moduleOf(root, type));
    }

    private static String moduleOf(String root, JavaClass type) {
        String packageName = type.getPackageName();
        if (!packageName.startsWith(root + ".")) {
            return "";
        }
        return packageName.substring(root.length() + 1).split("\\.")[0];
    }
}
