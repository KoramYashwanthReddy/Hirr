package com.hyrrapp.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * EnvironmentPostProcessor that automatically loads environment variables from a local '.env' file
 * into the Spring Environment property sources.
 */
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "dotenvProperties";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path envPath = Paths.get(".env").toAbsolutePath().normalize();
        if (!Files.exists(envPath)) {
            envPath = Paths.get("../.env").toAbsolutePath().normalize();
        }

        if (Files.exists(envPath) && Files.isReadable(envPath)) {
            try {
                List<String> lines = Files.readAllLines(envPath, StandardCharsets.UTF_8);
                Map<String, Object> envProperties = new HashMap<>();

                for (String line : lines) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                        continue;
                    }
                    int equalsIdx = trimmed.indexOf('=');
                    if (equalsIdx > 0) {
                        String key = trimmed.substring(0, equalsIdx).trim();
                        String value = trimmed.substring(equalsIdx + 1).trim();

                        // Strip leading/trailing quote marks if present
                        if ((value.startsWith("\"") && value.endsWith("\"")) ||
                            (value.startsWith("'") && value.endsWith("'"))) {
                            value = value.substring(1, value.length() - 1);
                        }

                        if (!key.isEmpty()) {
                            envProperties.put(key, value);
                        }
                    }
                }

                if (!envProperties.isEmpty()) {
                    MutablePropertySources propertySources = environment.getPropertySources();
                    propertySources.addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, envProperties));
                }
            } catch (Exception ignored) {
                // Silently skip if .env cannot be read
            }
        }
    }
}
