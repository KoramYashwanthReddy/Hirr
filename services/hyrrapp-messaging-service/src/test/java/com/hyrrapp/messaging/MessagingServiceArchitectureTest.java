package com.hyrrapp.messaging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

public class MessagingServiceArchitectureTest {

    @Test
    @DisplayName("Verify Zero monolithic imports in Messaging Service")
    void testNoMonolithImports() throws IOException {
        Path baseDir = Path.of("services/hyrrapp-messaging-service/src/main/java/com/hyrrapp/messaging");
        if (!Files.exists(baseDir)) {
            baseDir = Path.of("src/main/java/com/hyrrapp/messaging");
        }

        try (Stream<Path> stream = Files.walk(baseDir)) {
            List<Path> javaFiles = stream.filter(p -> p.toString().endsWith(".java")).toList();
            assertThat(javaFiles).isNotEmpty();

            for (Path path : javaFiles) {
                List<String> lines = Files.readAllLines(path);
                for (String line : lines) {
                    assertThat(line)
                            .as("File %s must not import legacy monolithic model packages", path.getFileName())
                            .doesNotContain("import com.careertrack.model")
                            .doesNotContain("import com.careertrack.repository")
                            .doesNotContain("import com.careertrack.service");
                }
            }
        }
    }

    @Test
    @DisplayName("Verify absence of port 5432 in all service configuration files")
    void testNoPort5432InConfigs() throws IOException {
        Path resourcesDir = Path.of("services/hyrrapp-messaging-service/src/main/resources");
        if (!Files.exists(resourcesDir)) {
            resourcesDir = Path.of("src/main/resources");
        }

        try (Stream<Path> stream = Files.walk(resourcesDir)) {
            List<Path> configFiles = stream.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".properties")).toList();
            assertThat(configFiles).isNotEmpty();

            for (Path path : configFiles) {
                String content = Files.readString(path);
                assertThat(content)
                        .as("Config file %s must never reference PostgreSQL port 5432", path.getFileName())
                        .doesNotContain("5432");
            }
        }
    }
}
