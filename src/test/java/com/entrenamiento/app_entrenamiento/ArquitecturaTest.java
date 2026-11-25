package com.entrenamiento.app_entrenamiento;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import jakarta.persistence.Entity;

// Dependencias permitidas: api -> service -> repository (PROJECT_MAP).
@AnalyzeClasses(packages = "com.entrenamiento.app_entrenamiento", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule apiNoDependeDeRepository = noClasses()
            .that().resideInAPackage("com.entrenamiento.app_entrenamiento.api..")
            .should().dependOnClassesThat().resideInAPackage("com.entrenamiento.app_entrenamiento.repository..");

    @ArchTest
    static final ArchRule apiNoDependeDeEntidades = noClasses()
            .that().resideInAPackage("com.entrenamiento.app_entrenamiento.api..")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class);
}
