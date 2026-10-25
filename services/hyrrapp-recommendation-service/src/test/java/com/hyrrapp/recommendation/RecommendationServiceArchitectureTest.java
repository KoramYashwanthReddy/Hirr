package com.hyrrapp.recommendation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RecommendationServiceArchitectureTest {

    private static final Path SERVICE_DIR = Paths.get("").toAbsolutePath();

    @Test
    @DisplayName("Architecture Invariant: Port 5432 is NEVER referenced in recommendation service")
    void testZeroPort5432References() throws IOException {
        Path baseDir = SERVICE_DIR.endsWith("hyrrapp-recommendation-service")
                ? SERVICE_DIR
                : SERVICE_DIR.resolve("services/hyrrapp-recommendation-service");

        assertTrue(Files.exists(baseDir), "Recommendation service directory must exist: " + baseDir);

        try (Stream<Path> paths = Files.walk(baseDir)) {
            List<Path> offendingFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> !p.toString().contains("target"))
                    .filter(p -> !p.getFileName().toString().equals("RecommendationServiceArchitectureTest.java"))
                    .filter(p -> p.toString().endsWith(".java") || p.toString().endsWith(".yaml") || p.toString().endsWith(".properties") || p.toString().endsWith(".sql"))
                    .filter(p -> {
                        try {
                            String content = Files.readString(p);
                            return content.contains("5432");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .toList();

            assertTrue(offendingFiles.isEmpty(),
                    "PostgreSQL port 5432 must NEVER be referenced anywhere in recommendation service! Found in: " + offendingFiles);
        }
    }

    @Test
    @DisplayName("Architecture Invariant: Zero Monolithic Dependencies in Recommendation Service")
    void testZeroMonolithPackageImports() throws IOException {
        Path srcDir = SERVICE_DIR.endsWith("hyrrapp-recommendation-service")
                ? SERVICE_DIR.resolve("src/main/java")
                : SERVICE_DIR.resolve("services/hyrrapp-recommendation-service/src/main/java");

        assertTrue(Files.exists(srcDir), "Source directory must exist: " + srcDir);

        try (Stream<Path> paths = Files.walk(srcDir)) {
            List<Path> offendingFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            String content = Files.readString(p);
                            return content.contains("com.hyrrapp.modules.");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .toList();

            assertTrue(offendingFiles.isEmpty(),
                    "Recommendation service must have ZERO imports from com.hyrrapp.modules.*! Found in: " + offendingFiles);
        }
    }
}
