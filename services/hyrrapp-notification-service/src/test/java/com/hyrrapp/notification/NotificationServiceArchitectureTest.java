package com.hyrrapp.notification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Notification Service Architecture & Isolation Invariant Tests")
class NotificationServiceArchitectureTest {

    private static final String FORBIDDEN_PORT = "5432";
    private static final List<String> FORBIDDEN_MONOLITH_PACKAGES = List.of(
            "com.careertrack",
            "com.hyrrapp.modules.auth.entity.User",
            "com.hyrrapp.modules.auth.repository",
            "com.hyrrapp.modules.email",
            "com.hyrrapp.modules.automation",
            "com.hyrrapp.modules.company.entity.Company",
            "com.hyrrapp.modules.interview.entity.Interview"
    );

    @Test
    @DisplayName("Invariant 1: Absolute ban on PostgreSQL port 5432 in notification service source & configs")
    void testZeroPort5432Access() throws IOException {
        Path serviceRoot = resolveModuleRoot();
        Path srcDir = serviceRoot.resolve("src/main");

        try (Stream<Path> stream = Files.walk(srcDir)) {
            List<Path> offendingFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        try {
                            String content = Files.readString(path);
                            return content.contains(":" + FORBIDDEN_PORT) ||
                                    content.contains("localhost:" + FORBIDDEN_PORT) ||
                                    content.contains("127.0.0.1:" + FORBIDDEN_PORT);
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .toList();

            assertThat(offendingFiles)
                    .withFailMessage("PostgreSQL port 5432 reference found in Notification Service: " + offendingFiles)
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("Invariant 2: Zero monolithic package coupling in notification service main classes")
    void testZeroMonolithCoupling() throws IOException {
        Path serviceRoot = resolveModuleRoot();
        Path javaSrc = serviceRoot.resolve("src/main/java");

        try (Stream<Path> stream = Files.walk(javaSrc)) {
            List<String> violations = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .flatMap(path -> {
                        try {
                            List<String> lines = Files.readAllLines(path);
                            return lines.stream()
                                    .filter(line -> line.trim().startsWith("import "))
                                    .filter(line -> FORBIDDEN_MONOLITH_PACKAGES.stream().anyMatch(line::contains))
                                    .map(line -> path.getFileName() + ": " + line);
                        } catch (IOException e) {
                            return Stream.empty();
                        }
                    })
                    .toList();

            assertThat(violations)
                    .withFailMessage("Monolithic imports detected in Notification Service: " + violations)
                    .isEmpty();
        }
    }

    private Path resolveModuleRoot() {
        Path candidate1 = Paths.get("services/hyrrapp-notification-service");
        if (Files.isDirectory(candidate1)) {
            return candidate1;
        }
        Path candidate2 = Paths.get(".");
        if (Files.exists(candidate2.resolve("pom.xml")) &&
                Files.exists(candidate2.resolve("src/main/java/com/hyrrapp/notification"))) {
            return candidate2;
        }
        File current = new File(".").getAbsoluteFile();
        while (current != null) {
            Path target = current.toPath().resolve("services/hyrrapp-notification-service");
            if (Files.isDirectory(target)) {
                return target;
            }
            current = current.getParentFile();
        }
        return Paths.get(".");
    }
}
