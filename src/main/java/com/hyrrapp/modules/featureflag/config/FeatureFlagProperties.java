package com.hyrrapp.modules.featureflag.config;

import com.hyrrapp.config.deployment.DeploymentConfigurationException;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.*;

/**
 * Externalized Spring Boot configuration model for feature flags.
 * Supports environment-specific overrides, deterministic rollout bucketing, and safe defaults.
 */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "hyrrapp.features")
public class FeatureFlagProperties {

    /**
     * Map of flag configurations keyed by feature key (kebab-case or UPPER_SNAKE_CASE).
     */
    private Map<String, FeatureFlagDefinition> flags = new HashMap<>();

    @PostConstruct
    public void initAndValidate() {
        // Ensure default configurations for core Trusted Job Search feature flags exist
        ensureDefaultFlag(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE, true, 100, "BOOLEAN");
        ensureDefaultFlag(TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, true, 100, "BOOLEAN");
        ensureDefaultFlag(TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS, true, 100, "BOOLEAN");
        ensureDefaultFlag(TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS, true, 100, "BOOLEAN");
        ensureDefaultFlag(com.hyrrapp.modules.recommendation.config.RecommendationFeatureFlagKeys.CATEGORY_JOBS_ENABLED, true, 100, "BOOLEAN");
        ensureDefaultFlag(com.hyrrapp.modules.recommendation.config.RecommendationFeatureFlagKeys.ENGINE_ENABLED, true, 100, "BOOLEAN");

        // Validate all configured flags
        for (Map.Entry<String, FeatureFlagDefinition> entry : flags.entrySet()) {
            String key = entry.getKey();
            FeatureFlagDefinition def = entry.getValue();

            if (def == null) {
                continue;
            }

            int rollout = def.getRolloutPercentage();
            if (rollout < 0 || rollout > 100) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.features." + key + ".rollout-percentage",
                        String.format("Invalid rollout-percentage '%d'. Must be between 0 and 100.", rollout)
                );
            }

            String strategy = def.getStrategy();
            if (strategy != null && !isValidStrategy(strategy)) {
                throw new DeploymentConfigurationException(
                        "hyrrapp.features." + key + ".strategy",
                        String.format("Unsupported strategy '%s'. Supported strategies: BOOLEAN, PERCENTAGE, ROLE, ALLOWLIST.", strategy)
                );
            }
        }
    }

    private void ensureDefaultFlag(String key, boolean enabled, int rollout, String strategy) {
        String normalizedKey = normalizeKey(key);
        if (!flags.containsKey(normalizedKey) && !flags.containsKey(key)) {
            FeatureFlagDefinition def = new FeatureFlagDefinition();
            def.setEnabled(enabled);
            def.setRolloutPercentage(rollout);
            def.setStrategy(strategy);
            flags.put(normalizedKey, def);
        }
    }

    private boolean isValidStrategy(String strategy) {
        String s = strategy.trim().toUpperCase();
        return s.equals("BOOLEAN") || s.equals("PERCENTAGE") || s.equals("ROLE") || s.equals("ALLOWLIST");
    }

    public FeatureFlagDefinition getFlag(String featureKey) {
        if (featureKey == null) return null;
        String normalized = normalizeKey(featureKey);
        if (flags.containsKey(normalized)) {
            return flags.get(normalized);
        }
        if (flags.containsKey(featureKey.trim().toUpperCase())) {
            return flags.get(featureKey.trim().toUpperCase());
        }
        return flags.get(featureKey.trim().toLowerCase());
    }

    public static String normalizeKey(String key) {
        if (key == null) return "";
        return key.trim().toLowerCase().replace('_', '-');
    }

    @Getter
    @Setter
    public static class FeatureFlagDefinition {
        private boolean enabled = true;
        private int rolloutPercentage = 100;
        private String strategy = "BOOLEAN";
        private List<String> allowedRoles = new ArrayList<>();
        private List<String> allowlist = new ArrayList<>();
        private boolean failClosed = true;
    }
}

