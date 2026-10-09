package com.edutrack.arquitectura;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Fronteras entre módulos (ver docs/arquitectura/ADR-001-modularizacion.md). Si una regla falla, el build
 * falla: la corrección es pasar por la API pública del módulo (modules/x/api), un puerto (spi) o un evento,
 * no relajar la regla.
 */
class ArquitecturaTest {

    private static final Pattern MODULO = Pattern.compile("^com\\.edutrack\\.modules\\.([a-z]+)\\.");
    private static JavaClasses clases;

    @BeforeAll
    static void importar() {
        clases = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.edutrack");
    }

    private static Optional<String> modulo(JavaClass c) {
        Matcher m = MODULO.matcher(c.getName());
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    @Test
    void sinCiclosEntreModulos() {
        // Las entidades JPA y los DTO forman el modelo publicado (Solicitud referencia a Usuario, Empresa...):
        // se ignoran. Servicios, APIs, puertos y eventos no pueden formar ciclos.
        slices().matching("com.edutrack.modules.(*)..")
                .should().beFreeOfCycles()
                .ignoreDependency(alwaysTrue(), resideInAnyPackage("..entity..", "..dto.."))
                .check(clases);
    }

    @Test
    void losRepositoriosSoloLosUsaSuModulo() {
        ArchCondition<JavaClass> soloSuModulo = new ArchCondition<>("usar solo repositorios de su propio módulo") {
            @Override
            public void check(JavaClass origen, ConditionEvents eventos) {
                for (Dependency d : origen.getDirectDependenciesFromSelf()) {
                    JavaClass destino = d.getTargetClass();
                    if (!destino.getPackageName().endsWith(".repository")) continue;
                    Optional<String> modDestino = modulo(destino);
                    if (modDestino.isPresent() && !modDestino.equals(modulo(origen))) {
                        eventos.add(SimpleConditionEvent.violated(d, d.getDescription()
                                + " — usa " + modDestino.get() + "/api en lugar de su repositorio"));
                    }
                }
            }
        };
        // DataSeeder: solo en el perfil dev, carga datos de prueba de todos los módulos
        classes().that().doNotHaveSimpleName("DataSeeder")
                .should(soloSuModulo)
                .check(clases);
    }

    @Test
    void sharedNoDependeDeNegocioNiSeguridad() {
        noClasses().that().resideInAPackage("com.edutrack.shared..")
                .should().dependOnClassesThat().resideInAnyPackage("com.edutrack.modules..", "com.edutrack.security..")
                .check(clases);
    }

    @Test
    void losControllersNoUsanRepositorios() {
        noClasses().that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .check(clases);
    }

    @Test
    void losServiciosNoDependenDeControllers() {
        noClasses().that().resideInAnyPackage("..service..", "..api..", "..spi..", "..repository..")
                .should().dependOnClassesThat().resideInAPackage("..controller..")
                .check(clases);
    }

    @Test
    void losPuertosSonInterfaces() {
        classes().that().resideInAPackage("com.edutrack.modules..spi..")
                .should().beInterfaces()
                .check(clases);
    }

    @Test
    void losEventosSonInmutables() {
        classes().that().resideInAPackage("com.edutrack.modules..evento..")
                .should().beRecords()
                .check(clases);
    }
}
