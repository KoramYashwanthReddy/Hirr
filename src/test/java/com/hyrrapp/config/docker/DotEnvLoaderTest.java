package com.hyrrapp.config.docker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DotEnvLoaderTest {

    @Test
    void loadsAndStripsQuotesAndComments(@TempDir Path tempDir) throws Exception {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, """
                # Comment line
                DB_HOST=localhost
                DB_PORT="5432"
                REDIS_ENABLED='true'
                EMPTY_KEY=
                export REDIS_USERNAME=default
                """);

        Map<String, String> loaded = DotEnvLoader.load(envFile);

        assertEquals("localhost", loaded.get("DB_HOST"));
        assertEquals("5432", loaded.get("DB_PORT"));
        assertEquals("true", loaded.get("REDIS_ENABLED"));
        assertEquals("", loaded.get("EMPTY_KEY"));
        assertEquals("default", loaded.get("REDIS_USERNAME"));
    }

    @Test
    void returnsEmptyMapWhenFileMissing(@TempDir Path tempDir) {
        Map<String, String> loaded = DotEnvLoader.load(tempDir.resolve("missing.env"));
        assertTrue(loaded.isEmpty());
    }

    @Test
    void resolvesSystemPropertyOverDotEnv() {
        String key = "HYRRAPP_TEST_DOCKER_RESOLVE_KEY";
        System.setProperty(key, "from-sysprop");
        try {
            String resolved = DotEnvLoader.resolve(key, Map.of(key, "from-dotenv"), "fallback");
            assertEquals("from-sysprop", resolved);
        } finally {
            System.clearProperty(key);
        }
    }
}
