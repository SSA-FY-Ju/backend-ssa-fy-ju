package ssafy.SSAju;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.NamedInterface;
import org.springframework.modulith.core.ApplicationModules;

class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("ssafy.SSAju");

    @Test
    void 도메인은_허용된_도메인만_참조한다() {
        ApplicationModules.of(SsAjuApplication.class).verify();
    }

    @Test
    void 안쪽_계층은_바깥쪽_계층을_참조하지_않는다() {
        layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .withOptionalLayers(true)
                .layer("config")
                .definedBy("ssafy.SSAju.*.config")
                .layer("inbound")
                .definedBy("ssafy.SSAju.*.adapter.inbound..")
                .layer("outbound")
                .definedBy("ssafy.SSAju.*.adapter.outbound")
                .layer("infrastructure")
                .definedBy("ssafy.SSAju.*.infrastructure")
                .layer("application")
                .definedBy("ssafy.SSAju.*.application")
                .layer("provided")
                .definedBy("ssafy.SSAju.*.application.provided")
                .layer("required")
                .definedBy("ssafy.SSAju.*.application.required")
                .layer("domain")
                .definedBy("ssafy.SSAju.*.domain")
                .whereLayer("inbound")
                .mayOnlyAccessLayers("provided", "domain")
                .whereLayer("outbound")
                .mayOnlyAccessLayers("required", "domain", "provided")
                .whereLayer("infrastructure")
                .mayOnlyAccessLayers("required", "domain")
                .whereLayer("application")
                .mayOnlyAccessLayers("provided", "required", "domain")
                .whereLayer("provided")
                .mayOnlyAccessLayers("domain")
                .whereLayer("required")
                .mayOnlyAccessLayers("domain")
                .whereLayer("domain")
                .mayNotAccessAnyLayer()
                .check(CLASSES);
    }

    @Test
    void 도메인의_클래스는_정해진_패키지에만_둔다() {
        classes()
                .that()
                .resideOutsideOfPackages("ssafy.SSAju", "ssafy.SSAju.shared")
                .and()
                .doNotHaveSimpleName("package-info")
                .should()
                .resideInAnyPackage(
                        "ssafy.SSAju.*.config",
                        "ssafy.SSAju.*.adapter.inbound..",
                        "ssafy.SSAju.*.adapter.outbound",
                        "ssafy.SSAju.*.infrastructure",
                        "ssafy.SSAju.*.application",
                        "ssafy.SSAju.*.application.provided",
                        "ssafy.SSAju.*.application.required",
                        "ssafy.SSAju.*.domain")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void application에는_공개하지_않은_Facade와_Service만_둔다() {
        classes()
                .that()
                .resideInAPackage("ssafy.SSAju.*.application")
                .and()
                .areTopLevelClasses()
                .should()
                .haveNameMatching(".*(Facade|Service)")
                .andShould()
                .notBePublic()
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void provided에는_UseCase_인터페이스만_둔다() {
        classes()
                .that()
                .resideInAPackage("ssafy.SSAju.*.application.provided")
                .and()
                .areTopLevelClasses()
                .and()
                .doNotHaveSimpleName("package-info")
                .should()
                .haveSimpleNameEndingWith("UseCase")
                .andShould()
                .beInterfaces()
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void required에는_인터페이스만_둔다() {
        classes()
                .that()
                .resideInAPackage("ssafy.SSAju.*.application.required")
                .and()
                .areTopLevelClasses()
                .should()
                .beInterfaces()
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void 다른_도메인은_outbound의_Gateway로만_부른다() {
        List<String> violations = CLASSES.stream()
                .flatMap(origin -> origin.getDirectDependenciesFromSelf().stream())
                .filter(dependency ->
                        dependency.getTargetClass().getPackageName().endsWith(".application.provided"))
                .filter(dependency -> {
                    JavaClass origin = dependency.getOriginClass();
                    boolean gateway = origin.getPackageName().endsWith(".adapter.outbound")
                            && origin.getSimpleName().endsWith("Gateway");
                    boolean otherDomain = !domainOf(origin).equals(domainOf(dependency.getTargetClass()));
                    return gateway != otherDomain;
                })
                .map(Dependency::getDescription)
                .toList();

        assertThat(violations).isEmpty();
    }

    @Test
    void 다른_도메인의_이벤트는_inbound에서만_받는다() {
        List<String> violations = CLASSES.stream()
                .flatMap(origin -> origin.getDirectDependenciesFromSelf().stream())
                .filter(dependency -> dependency.getTargetClass().isAnnotatedWith(NamedInterface.class))
                .filter(dependency ->
                        !domainOf(dependency.getOriginClass()).equals(domainOf(dependency.getTargetClass())))
                .filter(dependency ->
                        !dependency.getOriginClass().getPackageName().contains(".adapter.inbound"))
                .map(Dependency::getDescription)
                .toList();

        assertThat(violations).isEmpty();
    }

    private static String domainOf(JavaClass javaClass) {
        return javaClass.getPackageName().replaceFirst("^ssafy\\.SSAju\\.?", "").split("\\.")[0];
    }

    @Test
    void Mapper_클래스를_만들지_않는다() {
        noClasses().should().haveSimpleNameEndingWith("Mapper").check(CLASSES);
    }
}
