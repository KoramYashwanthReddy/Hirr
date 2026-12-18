package com.hyrrapp.config.docker;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockerLifecycleBootstrapTest {

    @Test
    void resolvesProfilesFromCliArgsAndDefaults() {
        Set<String> cli = DockerLifecycleBootstrap.resolveActiveProfiles(
                new String[]{"--spring.profiles.active=microservices,dev"},
                Map.of("SPRING_PROFILES_ACTIVE", "default")
        );
        assertTrue(cli.contains("microservices"));
        assertTrue(cli.contains("dev"));

        Set<String> fromEnv = DockerLifecycleBootstrap.resolveActiveProfiles(
                new String[]{},
                Map.of("SPRING_PROFILES_ACTIVE", "prod")
        );
        assertEquals(Set.of("prod"), fromEnv);
    }

    @Test
    void skipsProdAndTestProfilesCleanly() {
        assertDoesNotThrow(() ->
                DockerLifecycleBootstrap.ensureInfrastructureReady(new String[]{"--spring.profiles.active=prod"}));
        assertDoesNotThrow(() ->
                DockerLifecycleBootstrap.ensureInfrastructureReady(new String[]{"--spring.profiles.active=test"}));
    }

    @Test
    void skipsWhenAutoStartDisabled() {
        System.setProperty("hyrrapp.docker.auto-start.enabled", "false");
        try {
            assertDoesNotThrow(() ->
                    DockerLifecycleBootstrap.ensureInfrastructureReady(new String[]{}));
        } finally {
            System.clearProperty("hyrrapp.docker.auto-start.enabled");
        }
    }

    @Test
    void concurrentCallsSerializeCleanlyWithoutErrors() throws Exception {
        System.setProperty("hyrrapp.docker.auto-start.enabled", "false");
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                tasks.add(() -> {
                    DockerLifecycleBootstrap.ensureInfrastructureReady(new String[]{});
                    return true;
                });
            }
            List<Future<Boolean>> results = pool.invokeAll(tasks);
            for (Future<Boolean> f : results) {
                assertTrue(f.get());
            }
        } finally {
            pool.shutdownNow();
            System.clearProperty("hyrrapp.docker.auto-start.enabled");
        }
    }

    @Test
    void restrictsInsecureOpenSearchToLocalDevOnly() {
        assertTrue(DockerLifecycleBootstrap.isLocalDevelopmentProfile(Set.of("default")));
        assertTrue(DockerLifecycleBootstrap.isLocalDevelopmentProfile(Set.of("dev", "microservices-full")));
        assertFalse(DockerLifecycleBootstrap.isLocalDevelopmentProfile(Set.of("prod")));
        assertFalse(DockerLifecycleBootstrap.isLocalDevelopmentProfile(Set.of("staging")));
        assertFalse(DockerLifecycleBootstrap.isLocalDevelopmentProfile(Set.of("test")));

        Map<String, String> devEnv = DockerLifecycleBootstrap.buildComposeEnvironment(Map.of(), true);
        assertEquals("true", devEnv.get("OPENSEARCH_DISABLE_SECURITY_PLUGIN"));
        assertEquals("true", devEnv.get("OPENSEARCH_DISABLE_INSTALL_DEMO_CONFIG"));

        Map<String, String> prodEnv = DockerLifecycleBootstrap.buildComposeEnvironment(Map.of(), false);
        assertEquals("false", prodEnv.get("OPENSEARCH_DISABLE_SECURITY_PLUGIN"));
        assertEquals("false", prodEnv.get("OPENSEARCH_DISABLE_INSTALL_DEMO_CONFIG"));
    }

    @Test
    void parsesPortsAndLocalHostSafely() {
        assertTrue(DockerLifecycleBootstrap.isLocalHost("localhost"));
        assertTrue(DockerLifecycleBootstrap.isLocalHost("127.0.0.1"));
        assertFalse(DockerLifecycleBootstrap.isLocalHost("redis.internal"));
        assertEquals(6379, DockerLifecycleBootstrap.parsePort("6379", 6380));
        assertEquals(5434, DockerLifecycleBootstrap.parsePort("not-a-port", 5434));
    }
}
