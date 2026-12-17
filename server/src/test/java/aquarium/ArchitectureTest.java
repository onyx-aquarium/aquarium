package aquarium;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Правила приложения не знают ни про HTTP, ни про SQL, ни про конкретную базу. */
@AnalyzeClasses(packages = "aquarium", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    private static final String[] CORE = {
        "aquarium.account", "aquarium.feed", "aquarium.media", "aquarium.post"
    };

    @ArchTest
    static final ArchRule coreIsIndependent = noClasses()
            .that().resideInAnyPackage(CORE)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "aquarium", "..adapter..", "org.springframework..", "jakarta..", "java.sql..", "javax.sql..");

    @ArchTest
    static final ArchRule jdbcStaysInPersistence = noClasses()
            .that().resideOutsideOfPackage("..adapter.persistence..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.jdbc..", "java.sql..", "javax.sql..");

    @ArchTest
    static final ArchRule webUsesNoDatabase = noClasses()
            .that().resideInAPackage("..adapter.web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..adapter.persistence..", "org.springframework.jdbc..", "java.sql..");
}
