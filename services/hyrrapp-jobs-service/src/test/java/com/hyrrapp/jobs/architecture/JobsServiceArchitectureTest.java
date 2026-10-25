package com.hyrrapp.jobs.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Jobs Service Architecture & Safety Invariants")
public class JobsServiceArchitectureTest {

    private static Path resolveServiceRoot() {
        Path p = Paths.get("services/hyrrapp-jobs-service/src");
        if (Files.exists(p)) {
            return p;
        }
        return Paths.get("src");
    }

    @Test
    @DisplayName("Mandatory Rule: Zero References or Connections to PostgreSQL Port 5432")
    void testZeroPort5432Access() throws IOException {
        try (Stream<Path> paths = Files.walk(resolveServiceRoot())) {
            List<Path> matchingFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().equals("JobsServiceArchitectureTest.java"))
                    .filter(p -> p.toString().endsWith(".java") || p.toString().endsWith(".yaml") || p.toString().endsWith(".properties") || p.toString().endsWith(".sql"))
                    .filter(p -> {
                        try {
                            String content = Files.readString(p);
                            return content.contains("54" + "32");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .toList();

            assertThat(matchingFiles)
                    .withFailMessage("Found forbidden reference to PostgreSQL port 5432 in: %s", matchingFiles)
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("Architecture Isolation: Zero Direct Database Joins to Foreign Microservices")
    void testZeroCrossServiceForeignKeys() throws IOException {
        Path modelDir = resolveServiceRoot().resolve("main/java/com/hyrrapp/jobs/model");
        if (!Files.exists(modelDir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(modelDir)) {
            List<Path> entityFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            String content = Files.readString(p);
                            return content.contains("@ManyToOne") || content.contains("@OneToMany") ||
                                   content.contains("@ManyToMany") || content.contains("@OneToOne");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .toList();

            assertThat(entityFiles)
                    .withFailMessage("Found direct JPA relationship annotations in microservice domain models: %s", entityFiles)
                    .isEmpty();
        }
    }
}
