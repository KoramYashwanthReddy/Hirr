package com.hyrrapp.config.docker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads key-value pairs from a local {@code .env} file without exposing secrets to logs.
 * Precedence for lookups: JVM system properties &gt; OS environment variables &gt; {@code .env} &gt; default.
 */
public final class DotEnvLoader {

    private DotEnvLoader() {}

    public static Map<String, String> load(Path envFile) {
        if (envFile == null || !Files.isRegularFile(envFile)) {
            return Collections.emptyMap();
        }
        Map<String, String> values = new LinkedHashMap<>();
        try {
            List<String> lines = Files.readAllLines(envFile, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring("export ".length()).trim();
                }
                int eqIndex = line.indexOf('=');
                if (eqIndex <= 0) {
                    continue;
                }
                String key = line.substring(0, eqIndex).trim();
                String value = stripQuotes(line.substring(eqIndex + 1).trim());
                if (!key.isEmpty()) {
                    values.put(key, value);
                }
            }
        } catch (IOException ignored) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(values);
    }

    public static String resolve(String key, Map<String, String> dotEnv, String defaultValue) {
        String sysProp = System.getProperty(key);
        if (sysProp != null && !sysProp.isBlank()) {
            return stripQuotes(sysProp.trim());
        }
        String envVar = System.getenv(key);
        if (envVar != null && !envVar.isBlank()) {
            return stripQuotes(envVar.trim());
        }
        if (dotEnv != null) {
            String dotVal = dotEnv.get(key);
            if (dotVal != null && !dotVal.isBlank()) {
                return dotVal;
            }
        }
        return defaultValue;
    }

    /**
     * Propagates non-empty {@code .env} values as JVM system properties when neither a system
     * property nor an OS environment variable is already set, ensuring Spring Boot and child
     * processes observe identical, unquoted configuration values.
     */
    public static void synchronizeSystemProperties(Map<String, String> dotEnv) {
        if (dotEnv == null || dotEnv.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : dotEnv.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (val == null || val.isEmpty()) {
                continue;
            }
            if (System.getProperty(key) == null && System.getenv(key) == null) {
                System.setProperty(key, val);
            }
        }
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
