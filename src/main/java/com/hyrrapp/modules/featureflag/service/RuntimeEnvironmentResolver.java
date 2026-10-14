package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
public class RuntimeEnvironmentResolver {

    private final String configuredEnvironmentKey;
    private final EnvironmentRepository environmentRepository;

    public RuntimeEnvironmentResolver(
            @Value("${app.feature.environment:production}") String configuredEnvironmentKey,
            EnvironmentRepository environmentRepository
    ) {
        this.configuredEnvironmentKey = configuredEnvironmentKey != null
                ? configuredEnvironmentKey.trim().toLowerCase()
                : "production";
        this.environmentRepository = environmentRepository;
    }

    /**
     * Returns the server-configured environment key.
     * Untrusted clients are never permitted to override this value.
     */
    public String getRuntimeEnvironmentKey() {
        return configuredEnvironmentKey;
    }

    /**
     * Resolves the active Environment entity for the current server runtime.
     * Falls back to default environment if configured one is not found or inactive.
     */
    public Optional<Environment> resolveRuntimeEnvironment() {
        Optional<Environment> env = environmentRepository.findByKey(configuredEnvironmentKey)
                .filter(e -> e.getStatus() == EnvironmentStatus.ACTIVE);

        if (env.isPresent()) {
            return env;
        }

        log.warn("Configured runtime environment '{}' not found or not ACTIVE. Falling back to default environment.", configuredEnvironmentKey);
        return environmentRepository.findByIsDefaultTrue()
                .filter(e -> e.getStatus() == EnvironmentStatus.ACTIVE);
    }
}
