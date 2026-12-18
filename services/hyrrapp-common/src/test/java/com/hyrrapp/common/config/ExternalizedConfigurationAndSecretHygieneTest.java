package com.hyrrapp.common.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 07 Specification Test: Externalized Configuration, Secret Hygiene,
 * Profile Precedence, and Git Secret Safety Verification.
 */
@DisplayName("Module 07: Externalized Configuration and Secret Hygiene Verification")
public class ExternalizedConfigurationAndSecretHygieneTest {

    private static Path repositoryRoot() {
        for (Path candidate = Paths.get("").toAbsolutePath().normalize(); candidate != null;
             candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("AGENTS.md"))
                    && Files.isRegularFile(candidate.resolve("services/pom.xml"))) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot locate the HirrApp repository root");
    }

    private static final Pattern SENSITIVE_KEYWORD_PATTERN = Pattern.compile(
            "(?i)(password|secret|private[_-]?key|token)\\s*:\\s*(?!\\$\\{|'\\$\\{|\"\\$\\{|sa|\"\"|''|null)[A-Za-z0-9_!@#$%^&*()+\\-=\\[\\]{};':\",.<>/?]{8,}"
    );

    @Nested
    @DisplayName("1. Committed Configuration File Hygiene")
    class ConfigFileHygieneTests {

        @Test
        @DisplayName("Committed application.yaml and profile YAMLs do not contain hardcoded production secrets")
        void testCommittedYamlFilesHaveNoHardcodedProductionSecrets() throws IOException {
            Path rootDir = repositoryRoot();
            // Search inside services and src/main/resources
            List<Path> searchDirs = List.of(
                    rootDir.resolve("src/main/resources"),
                    rootDir.resolve("services")
            );

            for (Path dir : searchDirs) {
                if (Files.exists(dir)) {
                    try (Stream<Path> stream = Files.walk(dir)) {
                        List<Path> yamlFiles = stream
                                .filter(Files::isRegularFile)
                                .filter(p -> p.getFileName().toString().endsWith(".yaml") || p.getFileName().toString().endsWith(".yml"))
                                .filter(p -> !p.toString().contains("target"))
                                .toList();

                        for (Path yamlFile : yamlFiles) {
                            List<String> lines = Files.readAllLines(yamlFile);
                            for (int i = 0; i < lines.size(); i++) {
                                String line = lines.get(i).trim();
                                if (line.startsWith("#") || line.isEmpty()) {
                                    continue;
                                }
                                // Ensure prod files don't embed credentials
                                if (yamlFile.getFileName().toString().contains("prod")) {
                                    assertThat(line)
                                            .withFailMessage("Production YAML file %s line %d contains suspicious unparameterized credential: %s",
                                                    yamlFile, i + 1, line)
                                            .doesNotContain("jdbc:postgresql://localhost:5432/hyrrapp:secret")
                                            .doesNotContain("password: root")
                                            .doesNotContain("password: admin");
                                }
                            }
                        }
                    }
                }
            }
        }

        @Test
        @DisplayName(".env.example template exists and contains only safe placeholders")
        void testEnvExampleContainsOnlyPlaceholders() throws IOException {
            Path envExamplePath = repositoryRoot().resolve(".env.example");

            assertThat(Files.exists(envExamplePath))
                    .withFailMessage(".env.example file must exist in project root")
                    .isTrue();

            List<String> lines = Files.readAllLines(envExamplePath);
            assertThat(lines).isNotEmpty();

            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("=", 2);
                if (parts.length == 2) {
                    String key = parts[0].trim();
                    String value = parts[1].trim();
                    if (!value.isEmpty()) {
                        // Sensitive secret keys must strictly use template placeholders starting with 'your_'
                        if (key.contains("PASSWORD") || key.contains("SECRET") || key.contains("KEY")) {
                            assertThat(value)
                                    .withFailMessage("Sensitive variable %s must use safe placeholder syntax starting with 'your_'", key)
                                    .startsWith("your_");
                        } else {
                            // Operational properties must be safe non-secrets
                            assertThat(value)
                                    .withFailMessage("Template line %s contains suspicious credentials", line)
                                    .doesNotContain("password")
                                    .doesNotContain("root");
                        }
                    }
                }
            }
        }

        @Test
        @DisplayName(".gitignore strictly ignores .env and private key files")
        void testGitIgnoreCoversSensitiveFiles() throws IOException {
            Path gitIgnorePath = repositoryRoot().resolve(".gitignore");

            assertThat(Files.exists(gitIgnorePath))
                    .withFailMessage(".gitignore file must exist in repository")
                    .isTrue();

            String content = Files.readString(gitIgnorePath);
            assertThat(content).contains(".env");
            assertThat(content).contains("*.key");
            assertThat(content).contains("*.pem");
        }
    }

    @Nested
    @DisplayName("2. Spring Environment Precedence Hierarchy")
    class PrecedenceHierarchyTests {

        @Test
        @DisplayName("StandardEnvironment enforces higher precedence for environment variables over defaults")
        void testEnvironmentVariableOverridesApplicationDefault() {
            StandardEnvironment env = new StandardEnvironment();
            MutablePropertySources sources = env.getPropertySources();

            // Default property source (simulating application.yaml)
            sources.addLast(new MapPropertySource("applicationConfig: [classpath:/application.yaml]",
                    Map.of(
                            "hyrrapp.services.default-connect-timeout-ms", 3000,
                            "hyrrapp.services.internal-service-key", "default-dev-key"
                    )));

            // Profile specific property source (simulating application-prod.yaml)
            sources.addBefore("applicationConfig: [classpath:/application.yaml]",
                    new MapPropertySource("applicationConfig: [classpath:/application-prod.yaml]",
                            Map.of(
                                    "hyrrapp.services.internal-service-key", "profile-injected-key"
                            )));

            // System environment variable source (highest operational precedence)
            sources.addFirst(new MapPropertySource("systemEnvironment",
                    Map.of(
                            "hyrrapp.services.internal-service-key", "env-var-production-vault-key"
                    )));

            // Assert that highest precedence wins
            assertThat(env.getProperty("hyrrapp.services.internal-service-key"))
                    .isEqualTo("env-var-production-vault-key");
            assertThat(env.getProperty("hyrrapp.services.default-connect-timeout-ms", Integer.class))
                    .isEqualTo(3000);
        }
    }

    @Nested
    @DisplayName("3. Secret Masking and Categorization")
    class SecretMaskingSafetyTests {

        @Test
        @DisplayName("Masking sanitizes credential lengths and never reveals key contents")
        void testMaskingSanitizesCleartext() {
            String candidateSecret = "my-super-secret-jwt-signing-key-production";
            String masked = mask(candidateSecret);

            assertThat(masked).doesNotContain(candidateSecret);
            assertThat(masked).contains("[PROTECTED - ");
            assertThat(masked).endsWith(" chars]");
        }

        @Test
        @DisplayName("Null or empty secrets mask as [EMPTY]")
        void testMaskingEmpty() {
            assertThat(mask(null)).isEqualTo("[EMPTY]");
            assertThat(mask("")).isEqualTo("[EMPTY]");
            assertThat(mask("   ")).isEqualTo("[EMPTY]");
        }

        private String mask(String value) {
            if (value == null || value.trim().isEmpty()) {
                return "[EMPTY]";
            }
            return "[PROTECTED - " + value.trim().length() + " chars]";
        }
    }
}
