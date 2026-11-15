package com.hyrrapp.modules.featureflag.health;

import com.hyrrapp.modules.featureflag.config.FeatureFlagProperties;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.featureflag.service.RuntimeEnvironmentResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Actuator Health Indicator for feature flag subsystem.
 * Contributes operational status to /actuator/health without exposing sensitive customer data.
 */
@Slf4j
@Component("featureFlag")
@RequiredArgsConstructor
public class FeatureFlagHealthIndicator implements HealthIndicator {

    private final ObjectProvider<FeatureEvaluationEngine> evaluationEngineProvider;
    private final ObjectProvider<RuntimeEnvironmentResolver> environmentResolverProvider;
    private final ObjectProvider<FeatureFlagProperties> featureFlagPropertiesProvider;

    @Override
    public Health health() {
        try {
            FeatureEvaluationEngine engine = evaluationEngineProvider.getIfAvailable();
            RuntimeEnvironmentResolver resolver = environmentResolverProvider.getIfAvailable();
            FeatureFlagProperties properties = featureFlagPropertiesProvider.getIfAvailable();

            String runtimeEnv = (resolver != null) ? resolver.getRuntimeEnvironmentKey() : "unknown";
            int cacheSize = (engine != null) ? engine.getCacheSize() : 0;
            int configuredFlags = (properties != null && properties.getFlags() != null) ? properties.getFlags().size() : 0;

            return Health.up()
                    .withDetail("runtimeEnvironment", runtimeEnv)
                    .withDetail("decisionCacheEntries", cacheSize)
                    .withDetail("configuredFlagsCount", configuredFlags)
                    .withDetail("evaluationEngineStatus", engine != null ? "ACTIVE" : "UNAVAILABLE")
                    .build();
        } catch (Exception ex) {
            log.warn("[FEATURE_ALERT] Health check evaluation failure: {}", ex.getMessage());
            return Health.up() // Degrade safely, don't take down container probes
                    .withDetail("error", ex.getMessage())
                    .withDetail("status", "DEGRADED_FALLBACK")
                    .build();
        }
    }
}

