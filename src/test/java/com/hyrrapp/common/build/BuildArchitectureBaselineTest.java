package com.hyrrapp.common.build;

import com.hyrrapp.HyrrAppApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 06: Maven Build Architecture and Package Structure Test")
class BuildArchitectureBaselineTest {

    @Test
    @DisplayName("Runtime environment is Java 21 LTS")
    void testJavaVersionBaseline() {
        String javaVersion = System.getProperty("java.version");
        assertThat(javaVersion).startsWith("21");
    }

    @Test
    @DisplayName("HyrrAppApplication is the single authoritative @SpringBootApplication entry point")
    void testApplicationEntryPointIntegrity() {
        Class<HyrrAppApplication> appClass = HyrrAppApplication.class;
        assertTrue(appClass.isAnnotationPresent(SpringBootApplication.class),
                "HyrrAppApplication must be annotated with @SpringBootApplication");
        assertThat(appClass.getPackageName()).isEqualTo("com.hyrrapp");
    }

    @Test
    @DisplayName("Business domain modules reside within com.hyrrapp.modules hierarchy")
    void testDomainModuleDirectoryStructure() {
        File modulesDir = new File("src/main/java/com/hyrrapp/modules");
        assertTrue(modulesDir.exists() && modulesDir.isDirectory(),
                "src/main/java/com/hyrrapp/modules directory must exist");

        String[] subdirs = modulesDir.list((current, name) -> new File(current, name).isDirectory());
        assertNotNull(subdirs);
        List<String> moduleNames = Arrays.asList(subdirs);

        // Verify key bounded context packages exist
        assertThat(moduleNames).contains(
                "auth",
                "billing",
                "company",
                "jobs",
                "application",
                "interview",
                "notification",
                "recommendation",
                "search",
                "automation",
                "webhook",
                "integration"
        );
    }
}
