package com.hyrrapp.common.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 06: Zero-Persistence Architectural Boundary Invariant Tests")
class ZeroPersistenceArchitectureTest {

    private static final String COMMON_BASE_PACKAGE = "com.hyrrapp.common";

    private static final List<String> FORBIDDEN_ANNOTATION_NAMES = List.of(
            "jakarta.persistence.Entity",
            "jakarta.persistence.Table",
            "jakarta.persistence.Id",
            "jakarta.persistence.EmbeddedId",
            "jakarta.persistence.Embeddable",
            "jakarta.persistence.MappedSuperclass",
            "jakarta.persistence.OneToMany",
            "jakarta.persistence.ManyToOne",
            "jakarta.persistence.ManyToMany",
            "jakarta.persistence.OneToOne",
            "javax.persistence.Entity",
            "javax.persistence.Table",
            "org.springframework.stereotype.Repository",
            "org.springframework.data.repository.Repository"
    );

    private static final List<String> FORBIDDEN_CLASS_NAME_SUFFIXES = List.of(
            "Repository",
            "JpaRepository",
            "CrudRepository",
            "Entity",
            "DataSourceConfig",
            "FlywayConfig",
            "LiquibaseConfig"
    );

    @Test
    @DisplayName("Invar-1: Zero JPA/Hibernate entity annotations must exist in shared contracts module")
    void verifyZeroEntityAnnotationsInCommonModule() throws Exception {
        List<Class<?>> classes = getClassesForPackage(COMMON_BASE_PACKAGE);
        assertThat(classes).isNotEmpty();

        List<String> violations = new ArrayList<>();
        for (Class<?> clazz : classes) {
            for (Annotation annotation : clazz.getAnnotations()) {
                String annotationName = annotation.annotationType().getName();
                if (FORBIDDEN_ANNOTATION_NAMES.contains(annotationName)) {
                    violations.add("Class " + clazz.getName() + " violates zero-persistence rule with annotation: @" + annotationName);
                }
            }
        }

        assertThat(violations)
                .withFailMessage("Zero-persistence violation detected! Found forbidden annotations in shared contracts: %s", violations)
                .isEmpty();
    }

    @Test
    @DisplayName("Invar-2: Zero Spring Data repository interfaces must exist in shared contracts module")
    void verifyZeroRepositoriesInCommonModule() throws Exception {
        List<Class<?>> classes = getClassesForPackage(COMMON_BASE_PACKAGE);

        List<String> violations = new ArrayList<>();
        for (Class<?> clazz : classes) {
            String simpleName = clazz.getSimpleName();
            for (String suffix : FORBIDDEN_CLASS_NAME_SUFFIXES) {
                if (simpleName.endsWith(suffix) && clazz.isInterface()) {
                    violations.add("Interface " + clazz.getName() + " violates repository boundary rule with suffix: " + suffix);
                }
            }
            for (Class<?> iface : clazz.getInterfaces()) {
                if (iface.getName().startsWith("org.springframework.data.repository") ||
                        iface.getName().startsWith("org.springframework.data.jpa")) {
                    violations.add("Class " + clazz.getName() + " extends Spring Data repository: " + iface.getName());
                }
            }
        }

        assertThat(violations)
                .withFailMessage("Zero-persistence violation detected! Found repository interfaces in shared contracts: %s", violations)
                .isEmpty();
    }

    @Test
    @DisplayName("Invar-3: Shared contracts module must not declare or require database datasource configuration")
    void verifyZeroDatasourceConfiguration() {
        assertThat(isClassPresent("org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")).isFalse();
        assertThat(isClassPresent("org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration")).isFalse();
        assertThat(isClassPresent("org.postgresql.Driver")).isFalse();
    }

    @Test
    @DisplayName("Invar-4: Classpath verification proves contract schemas are successfully bundled")
    void verifyContractSchemasBundledInResources() {
        assertThat(getClass().getResource("/contracts/schemas/events/job-published-v1.json")).isNotNull();
        assertThat(getClass().getResource("/contracts/schemas/events/application-submitted-v1.json")).isNotNull();
        assertThat(getClass().getResource("/contracts/schemas/events/job-form-version-published-v1.json")).isNotNull();
        assertThat(getClass().getResource("/contracts/schemas/events/interview-scheduled-v1.json")).isNotNull();
        assertThat(getClass().getResource("/contracts/schemas/events/user-registered-v1.json")).isNotNull();
        assertThat(getClass().getResource("/contracts/schemas/openapi/internal-api-v1.yaml")).isNotNull();
    }

    private boolean isClassPresent(String className) {
        try {
            Class.forName(className, false, getClass().getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private List<Class<?>> getClassesForPackage(String packageName) throws IOException, ClassNotFoundException {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        String path = packageName.replace('.', '/');
        Enumeration<URL> resources = classLoader.getResources(path);
        List<File> dirs = new ArrayList<>();
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            dirs.add(new File(resource.getFile().replace("%20", " ")));
        }
        List<Class<?>> classes = new ArrayList<>();
        for (File directory : dirs) {
            classes.addAll(findClasses(directory, packageName));
        }
        return classes;
    }

    private List<Class<?>> findClasses(File directory, String packageName) throws ClassNotFoundException {
        List<Class<?>> classes = new ArrayList<>();
        if (!directory.exists()) {
            return classes;
        }
        File[] files = directory.listFiles();
        if (files == null) {
            return classes;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                classes.addAll(findClasses(file, packageName + "." + file.getName()));
            } else if (file.getName().endsWith(".class")) {
                String className = packageName + '.' + file.getName().substring(0, file.getName().length() - 6);
                classes.add(Class.forName(className));
            }
        }
        return classes;
    }
}
