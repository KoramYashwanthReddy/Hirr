package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.DeterministicRolloutBucketService;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationAnalyticsRecorder;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.featureflag.service.RuntimeEnvironmentResolver;
import com.hyrrapp.modules.featureflag.config.FeatureFlagProperties;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureEvaluationEngineImpl implements FeatureEvaluationEngine {

    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagEnvironmentConfigRepository configRepository;
    private final FeatureFlagTargetingRuleRepository ruleRepository;
    private final FeatureFlagRolloutRepository rolloutRepository;
    private final DeterministicRolloutBucketService rolloutBucketService;
    private final RuntimeEnvironmentResolver runtimeEnvironmentResolver;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final FeatureFlagCompanyOverrideRepository companyOverrideRepository;
    private final FeatureFlagDependencyRepository dependencyRepository;
    private final FeatureEvaluationAnalyticsRecorder analyticsRecorder;

    @Autowired(required = false)
    private FeatureFlagProperties featureFlagProperties;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    // Fast in-memory cache to bound latency on high-frequency search/matching requests
    private static final long CACHE_TTL_MS = 30_000L;
    private final Map<String, CachedDecision> evaluationCache = new ConcurrentHashMap<>();

    private static class CachedDecision {
        final FeatureEvaluationResult result;
        final long timestamp;

        CachedDecision(FeatureEvaluationResult result) {
            this.result = result;
            this.timestamp = System.currentTimeMillis();
        }

        boolean isExpired(long ttlMs) {
            return (System.currentTimeMillis() - timestamp) > ttlMs;
        }
    }

    @Override
    public void clearCache() {
        evaluationCache.clear();
        log.info("FeatureEvaluationEngine evaluation cache cleared.");
    }

    @Override
    public int getCacheSize() {
        return evaluationCache.size();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEnabled(String featureKey) {
        FeatureEvaluationContext context = buildContextFromSecurityContext(null);
        return evaluate(featureKey, context).isEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEnabled(String featureKey, FeatureEvaluationContext context) {
        FeatureEvaluationContext merged = buildContextFromSecurityContext(context);
        return evaluate(featureKey, merged).isEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureEvaluationResult evaluate(String featureKey, FeatureEvaluationContext context) {
        if (featureKey == null || featureKey.trim().isEmpty()) {
            return FeatureEvaluationResult.disabled(
                    null, null,
                    EvaluationReasonCode.INVALID_EVALUATION_CONTEXT,
                    "Feature key must not be null or blank"
            );
        }

        String normalizedKey = featureKey.trim().toUpperCase();
        String envKey = (context != null && context.getEnvironmentKey() != null && !context.getEnvironmentKey().isBlank())
                ? context.getEnvironmentKey().trim().toLowerCase()
                : runtimeEnvironmentResolver.getRuntimeEnvironmentKey();

        String cacheKey = normalizedKey + ":" + envKey + ":" + (context != null ? (context.getUserId() + ":" + context.getCompanyId() + ":" + context.getRole()) : "ANON");

        CachedDecision cached = evaluationCache.get(cacheKey);
        if (cached != null && !cached.isExpired(CACHE_TTL_MS)) {
            return cached.result;
        }

        long startTime = System.currentTimeMillis();
        FeatureEvaluationResult result = evaluateInternal(featureKey, context, new java.util.HashSet<>(), 0);
        long latencyMs = System.currentTimeMillis() - startTime;

        // Populate in-memory decision cache
        evaluationCache.put(cacheKey, new CachedDecision(result));

        // Operational metrics tracking with strictly bounded label cardinality
        if (meterRegistry != null) {
            try {
                meterRegistry.counter("feature.evaluation.count",
                        "feature_key", normalizedKey,
                        "result", result.isEnabled() ? "ENABLED" : "DISABLED",
                        "strategy", result.getReasonCode() != null ? result.getReasonCode().name() : "UNKNOWN"
                ).increment();
            } catch (Throwable ignored) {}
        }

        if (analyticsRecorder != null) {
            try {
                analyticsRecorder.recordEvaluation(result, context, latencyMs, 0);
            } catch (Throwable t) {
                log.warn("Failed to record feature evaluation analytics for '{}': {}", featureKey, t.getMessage());
            }
        }
        return result;
    }

    private FeatureEvaluationResult evaluateInternal(
            String featureKey,
            FeatureEvaluationContext context,
            java.util.Set<String> visitedChain,
            int depth
    ) {
        long startTime = System.currentTimeMillis();
        try {
            // STEP 1 — VALIDATE CONTEXT
            if (featureKey == null || featureKey.trim().isEmpty()) {
                return FeatureEvaluationResult.disabled(
                        null, null,
                        EvaluationReasonCode.INVALID_EVALUATION_CONTEXT,
                        "Feature key must not be null or blank"
                );
            }

            String normalizedKey = featureKey.trim().toUpperCase();

            // CYCLE & DEPTH PROTECTION
            if (visitedChain.contains(normalizedKey)) {
                log.warn("Circular dependency detected at runtime for feature key '{}': chain={}", normalizedKey, visitedChain);
                return FeatureEvaluationResult.disabled(
                        normalizedKey, null,
                        EvaluationReasonCode.DEPENDENCY_CYCLE_DETECTED,
                        String.format("Circular dependency detected involving feature '%s'", normalizedKey)
                );
            }

            if (depth > 10) {
                log.warn("Maximum dependency traversal depth (10) exceeded for feature key '{}'", normalizedKey);
                return FeatureEvaluationResult.disabled(
                        normalizedKey, null,
                        EvaluationReasonCode.DEPENDENCY_DEPTH_EXCEEDED,
                        String.format("Maximum dependency evaluation depth exceeded for feature '%s'", normalizedKey)
                );
            }

            // STEP 2 — RESOLVE ENVIRONMENT
            // If explicit environmentKey is provided in context (e.g. admin diagnostic/preview), resolve it;
            // otherwise use trusted server runtime environment key
            String envKey = (context != null && context.getEnvironmentKey() != null && !context.getEnvironmentKey().isBlank())
                    ? context.getEnvironmentKey().trim().toLowerCase()
                    : runtimeEnvironmentResolver.getRuntimeEnvironmentKey();

            Optional<Environment> envOpt = Optional.empty();
            try {
                envOpt = environmentRepository.findByKey(envKey)
                        .filter(e -> e.getStatus() == EnvironmentStatus.ACTIVE);
            } catch (Exception ex) {
                log.warn("[FEATURE_ALERT] Database lookup failed for environment '{}': {}", envKey, ex.getMessage());
            }

            if (envOpt.isEmpty()) {
                if (featureFlagProperties != null) {
                    if (featureFlagProperties.getFlag(normalizedKey) != null) {
                        return evaluateFromProperties(normalizedKey, envKey, featureFlagProperties.getFlag(normalizedKey), context);
                    } else {
                        return FeatureEvaluationResult.disabled(
                                normalizedKey, envKey,
                                EvaluationReasonCode.FEATURE_NOT_FOUND,
                                String.format("Feature flag '%s' does not exist", normalizedKey)
                        );
                    }
                }
                log.warn("Target environment '{}' is unavailable or inactive", envKey);
                return FeatureEvaluationResult.disabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.ENVIRONMENT_UNAVAILABLE,
                        String.format("Environment '%s' is not found or not active", envKey)
                );
            }
            Environment env = envOpt.get();

            // STEP 3 — RESOLVE FEATURE
            Optional<FeatureFlag> flagOpt = Optional.empty();
            try {
                flagOpt = featureFlagRepository.findByFlagKey(normalizedKey);
            } catch (Exception ex) {
                log.warn("[FEATURE_ALERT] Database lookup failed for flag '{}': {}", normalizedKey, ex.getMessage());
            }

            if (flagOpt.isEmpty()) {
                if (featureFlagProperties != null && featureFlagProperties.getFlag(normalizedKey) != null) {
                    return evaluateFromProperties(normalizedKey, env.getKey(), featureFlagProperties.getFlag(normalizedKey), context);
                }
                return FeatureEvaluationResult.disabled(
                        normalizedKey, env.getKey(),
                        EvaluationReasonCode.FEATURE_NOT_FOUND,
                        String.format("Feature flag '%s' does not exist", normalizedKey)
                );
            }
            FeatureFlag flag = flagOpt.get();
            if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
                return FeatureEvaluationResult.disabled(
                        normalizedKey, env.getKey(),
                        EvaluationReasonCode.FEATURE_ARCHIVED,
                        String.format("Feature flag '%s' is archived", normalizedKey)
                );
            }
            if (!flag.isEnabled() || flag.getStatus() == FeatureFlagStatus.DISABLED) {
                return FeatureEvaluationResult.disabled(
                        normalizedKey, env.getKey(),
                        EvaluationReasonCode.FEATURE_DISABLED,
                        String.format("Feature flag '%s' is disabled globally", normalizedKey)
                );
            }

            // STEP 4 & 5 — LOAD ENVIRONMENT CONFIGURATION & CHECK FEATURE STATE
            Optional<FeatureFlagEnvironmentConfig> envConfigOpt = configRepository
                    .findByFeatureFlagFlagKeyAndEnvironmentKey(normalizedKey, env.getKey());

            boolean envConfigEnabled = envConfigOpt.map(FeatureFlagEnvironmentConfig::isEnabled).orElse(false);
            if (!envConfigEnabled) {
                return FeatureEvaluationResult.disabled(
                        normalizedKey, env.getKey(),
                        EvaluationReasonCode.FEATURE_DISABLED,
                        String.format("Feature '%s' is disabled in environment '%s'", normalizedKey, env.getKey())
                );
            }

            // STEP 6 — PRESERVE SUBSCRIPTION & TENANT BOUNDARIES
            if (context != null && context.getCompanyId() != null && context.getRequiredEntitlement() != null) {
                boolean hasActiveSub = subscriptionRepository
                        .findByCompanyIdAndStatus(context.getCompanyId(), SubscriptionStatus.ACTIVE)
                        .isPresent();

                if ("PAID_FEATURE".equalsIgnoreCase(context.getRequiredEntitlement()) && !hasActiveSub) {
                    return FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.ENTITLEMENT_REQUIRED,
                            String.format("Company %d lacks the required active subscription entitlement", context.getCompanyId())
                    );
                }
            }

            // STEP 7 — APPLY TARGETING RULES (EXCLUSIONS FIRST)
            List<FeatureFlagTargetingRule> activeRules = ruleRepository
                    .findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                            normalizedKey, env.getKey(), TargetingRuleStatus.ACTIVE
                    );

            Long matchedRuleId = null;
            String matchedRuleName = null;

            if (!activeRules.isEmpty()) {
                // Check EXCLUDE rules first: explicit exclusions strictly override inclusions and overrides
                for (FeatureFlagTargetingRule rule : activeRules) {
                    if (rule.getEffect() == TargetingEffect.EXCLUDE && matchesSubject(rule, context)) {
                        FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                                normalizedKey, env.getKey(),
                                EvaluationReasonCode.TARGETING_EXCLUDED,
                                String.format("Subject explicitly excluded by targeting rule '%s'", rule.getName())
                        );
                        res.setMatchedRuleId(rule.getId());
                        res.setMatchedRuleName(rule.getName());
                        return res;
                    }
                }
            }

            // STEP 7.5 — APPLY COMPANY OVERRIDES (HIGHER PRECEDENCE THAN INCLUSION RULES AND DEFAULT ROLLOUT)
            FeatureFlagCompanyOverride activeOverride = null;
            if (context != null && context.getCompanyId() != null) {
                java.time.Instant now = java.time.Instant.now();
                List<FeatureFlagCompanyOverride> applicableOverrides = companyOverrideRepository
                        .findApplicableOverrides(context.getCompanyId(), flag.getId(), env.getId());
                for (FeatureFlagCompanyOverride o : applicableOverrides) {
                    if (o.isCurrentlyEffective(now)) {
                        activeOverride = o;
                        break;
                    }
                }
            }

            if (activeOverride != null) {
                if (activeOverride.getOverrideType() == CompanyOverrideType.DISABLE) {
                    return FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.COMPANY_OVERRIDE_DISABLED,
                            String.format("Feature is explicitly disabled for company %d by override '%s'",
                                    context.getCompanyId(), activeOverride.getReason())
                    );
                } else if (activeOverride.getOverrideType() == CompanyOverrideType.ENABLE) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.enabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.COMPANY_OVERRIDE_ENABLED,
                            String.format("Feature is explicitly enabled for company %d by override '%s'",
                                    context.getCompanyId(), activeOverride.getReason())
                    );
                    return checkRequiredDependencies(flag, env, context, visitedChain, depth, res);
                }
                // If ROLLOUT_PERCENTAGE, we proceed to rollout bucketing with the override's percentage
            }

            if (!activeRules.isEmpty()) {
                // Check INCLUDE rules second
                boolean includedByRule = false;
                for (FeatureFlagTargetingRule rule : activeRules) {
                    if (rule.getEffect() == TargetingEffect.INCLUDE && matchesSubject(rule, context)) {
                        includedByRule = true;
                        matchedRuleId = rule.getId();
                        matchedRuleName = rule.getName();
                        break;
                    }
                }

                if (!includedByRule && activeOverride == null) {
                    return FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.TARGETING_NOT_MATCHED,
                            String.format("Subject does not match any active targeting inclusion rules for '%s'", normalizedKey)
                    );
                }
            }

            // STEP 8 — APPLY ROLLOUT DETERMINISTIC ASSIGNMENT
            List<FeatureFlagRollout> rollouts = rolloutRepository.findByFeatureFlagIdAndEnvironmentId(flag.getId(), env.getId());
            Optional<FeatureFlagRollout> activeRolloutOpt = rollouts.stream()
                    .filter(r -> r.getStatus() == RolloutStatus.ACTIVE)
                    .findFirst();

            if (activeRolloutOpt.isEmpty() && activeOverride == null) {
                // If the latest/only rollout for this feature and env is PAUSED or STOPPED, it must not be treated as active
                Optional<FeatureFlagRollout> pausedRolloutOpt = rollouts.stream()
                        .filter(r -> r.getStatus() == RolloutStatus.PAUSED)
                        .findFirst();
                if (pausedRolloutOpt.isPresent()) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.ROLLOUT_PAUSED,
                            String.format("Rollout '%s' is PAUSED", pausedRolloutOpt.get().getName())
                    );
                    res.setRolloutName(pausedRolloutOpt.get().getName());
                    res.setRolloutPercentage(pausedRolloutOpt.get().getRolloutPercentage());
                    return res;
                }

                Optional<FeatureFlagRollout> stoppedRolloutOpt = rollouts.stream()
                        .filter(r -> r.getStatus() == RolloutStatus.STOPPED)
                        .findFirst();
                if (stoppedRolloutOpt.isPresent()) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.ROLLOUT_STOPPED,
                            String.format("Rollout '%s' is STOPPED", stoppedRolloutOpt.get().getName())
                    );
                    res.setRolloutName(stoppedRolloutOpt.get().getName());
                    res.setRolloutPercentage(stoppedRolloutOpt.get().getRolloutPercentage());
                    return res;
                }
            }

            // Determine if rollout bucketing applies (either standard rollout or company override rollout)
            if (activeOverride != null && activeOverride.getOverrideType() == CompanyOverrideType.ROLLOUT_PERCENTAGE) {
                int overridePercentage = activeOverride.getRolloutPercentage() != null ? activeOverride.getRolloutPercentage() : 0;
                String subjectId = context != null && context.getUserId() != null ? String.valueOf(context.getUserId())
                        : (context != null && context.getCompanyId() != null ? String.valueOf(context.getCompanyId()) : null);

                if (subjectId == null) {
                    return FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.INVALID_EVALUATION_CONTEXT,
                            "Company rollout override requires subject identifier (userId or companyId) in context"
                    );
                }

                int bucket = rolloutBucketService.calculateBucket("company-override-" + flag.getId(), "USER", subjectId);
                boolean isBucketEligible = rolloutBucketService.isBucketEligible(bucket, overridePercentage);

                if (!isBucketEligible) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED,
                            String.format("Subject excluded by company rollout override (%d%%, bucket %d/10000)", overridePercentage, bucket)
                    );
                    res.setRolloutPercentage(overridePercentage);
                    res.setRolloutBucket(bucket);
                    return res;
                } else {
                    FeatureEvaluationResult res = FeatureEvaluationResult.enabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.COMPANY_OVERRIDE_ROLLOUT,
                            String.format("Subject qualified under company rollout override (%d%%, bucket %d/10000)", overridePercentage, bucket)
                    );
                    res.setRolloutPercentage(overridePercentage);
                    res.setRolloutBucket(bucket);
                    return checkRequiredDependencies(flag, env, context, visitedChain, depth, res);
                }
            }

            if (activeRolloutOpt.isPresent()) {
                FeatureFlagRollout rollout = activeRolloutOpt.get();
                String subjectId = resolveSubjectIdForUnit(rollout.getRolloutUnit(), context);

                if (subjectId == null) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.INVALID_EVALUATION_CONTEXT,
                            String.format("Active rollout '%s' requires %s identifier but none is available in context",
                                    rollout.getName(), rollout.getRolloutUnit())
                    );
                    res.setRolloutName(rollout.getName());
                    res.setRolloutPercentage(rollout.getRolloutPercentage());
                    return res;
                }

                int bucket = rolloutBucketService.calculateBucket(
                        rollout.getAssignmentSalt(),
                        rollout.getRolloutUnit().name(),
                        subjectId
                );
                boolean isBucketEligible = rolloutBucketService.isBucketEligible(bucket, rollout.getRolloutPercentage());

                if (!isBucketEligible) {
                    FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                            normalizedKey, env.getKey(),
                            EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED,
                            String.format("Subject excluded by rollout '%s' (%d%%, bucket %d/10000)",
                                    rollout.getName(), rollout.getRolloutPercentage(), bucket)
                    );
                    res.setMatchedRuleId(matchedRuleId);
                    res.setMatchedRuleName(matchedRuleName);
                    res.setRolloutName(rollout.getName());
                    res.setRolloutBucket(bucket);
                    res.setRolloutPercentage(rollout.getRolloutPercentage());
                    return res;
                } else {
                    FeatureEvaluationResult res = FeatureEvaluationResult.enabled(
                            normalizedKey, env.getKey(),
                            String.format("Subject qualified under rollout '%s' (%d%%, bucket %d/10000)",
                                    rollout.getName(), rollout.getRolloutPercentage(), bucket)
                    );
                    res.setMatchedRuleId(matchedRuleId);
                    res.setMatchedRuleName(matchedRuleName);
                    res.setRolloutName(rollout.getName());
                    res.setRolloutBucket(bucket);
                    res.setRolloutPercentage(rollout.getRolloutPercentage());
                    return checkRequiredDependencies(flag, env, context, visitedChain, depth, res);
                }
            }

            // STEP 9 — DEFAULT ENABLED (CHECK TARGETING RULE OR DEFAULT CONFIG)
            String reason = matchedRuleName != null
                    ? String.format("Enabled by targeting rule '%s'", matchedRuleName)
                    : "Enabled by default environment configuration (no restrictive targeting or active rollout)";

            FeatureEvaluationResult res = FeatureEvaluationResult.enabled(normalizedKey, env.getKey(), reason);
            res.setMatchedRuleId(matchedRuleId);
            res.setMatchedRuleName(matchedRuleName);
            return checkRequiredDependencies(flag, env, context, visitedChain, depth, res);

        } catch (Exception ex) {
            log.warn("[FEATURE_ALERT] Error during feature evaluation for key '{}': {}", featureKey, ex.getMessage(), ex);
            if (meterRegistry != null) {
                try {
                    meterRegistry.counter("feature.evaluation.failures", "feature_key", featureKey != null ? featureKey : "UNKNOWN").increment();
                } catch (Throwable ignored) {}
            }
            if (featureKey != null && featureFlagProperties != null && featureFlagProperties.getFlag(featureKey) != null) {
                return evaluateFromProperties(featureKey.trim().toUpperCase(), "fallback", featureFlagProperties.getFlag(featureKey), context);
            }
            return FeatureEvaluationResult.disabled(
                    featureKey, null,
                    EvaluationReasonCode.EVALUATION_ERROR,
                    "An internal error occurred during feature evaluation. Defaulting safely to disabled."
            );
        } finally {
            long latency = System.currentTimeMillis() - startTime;
            if (latency > 50) {
                log.warn("Feature evaluation for '{}' took {} ms", featureKey, latency);
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureEvaluationResult evaluateDiagnostic(DiagnosticEvaluationRequest request) {
        if (request == null || request.getFeatureKey() == null || request.getFeatureKey().isBlank()) {
            throw new BadRequestException("Feature key is required for diagnostic evaluation.");
        }

        String normalizedKey = request.getFeatureKey().trim().toUpperCase();
        String targetEnvKey = request.getEnvironmentKey() != null && !request.getEnvironmentKey().isBlank()
                ? request.getEnvironmentKey().trim().toLowerCase()
                : runtimeEnvironmentResolver.getRuntimeEnvironmentKey();

        Map<String, Object> diagnostics = new HashMap<>();
        diagnostics.put("requestedEnvironment", targetEnvKey);
        diagnostics.put("serverConfiguredEnvironment", runtimeEnvironmentResolver.getRuntimeEnvironmentKey());

        Optional<Environment> envOpt = environmentRepository.findByKey(targetEnvKey);
        if (envOpt.isEmpty() || envOpt.get().getStatus() != EnvironmentStatus.ACTIVE) {
            diagnostics.put("environmentStatus", envOpt.map(e -> e.getStatus().name()).orElse("NOT_FOUND"));
            FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                    normalizedKey, targetEnvKey,
                    EvaluationReasonCode.ENVIRONMENT_UNAVAILABLE,
                    String.format("Environment '%s' is not found or not active.", targetEnvKey)
            );
            res.setDiagnosticDetails(diagnostics);
            return res;
        }
        Environment env = envOpt.get();
        diagnostics.put("environmentStatus", env.getStatus().name());

        Optional<FeatureFlag> flagOpt = featureFlagRepository.findByFlagKey(normalizedKey);
        if (flagOpt.isEmpty()) {
            diagnostics.put("featureStatus", "NOT_FOUND");
            FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                    normalizedKey, env.getKey(),
                    EvaluationReasonCode.FEATURE_NOT_FOUND,
                    String.format("Feature flag '%s' does not exist.", normalizedKey)
            );
            res.setDiagnosticDetails(diagnostics);
            return res;
        }
        FeatureFlag flag = flagOpt.get();
        diagnostics.put("featureStatus", flag.getStatus().name());
        diagnostics.put("featureMasterEnabled", flag.isEnabled());

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                    normalizedKey, env.getKey(),
                    EvaluationReasonCode.FEATURE_ARCHIVED,
                    String.format("Feature '%s' is archived.", normalizedKey)
            );
            res.setDiagnosticDetails(diagnostics);
            return res;
        }

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .featureKey(normalizedKey)
                .environmentKey(env.getKey())
                .userId(request.getUserId())
                .companyId(request.getCompanyId())
                .role(request.getRole())
                .requiredEntitlement(request.getRequiredEntitlement())
                .attributes(request.getAttributes())
                .build();

        FeatureEvaluationResult result = evaluate(normalizedKey, context);
        result.setDiagnosticDetails(diagnostics);
        return result;
    }

    private FeatureEvaluationContext buildContextFromSecurityContext(FeatureEvaluationContext provided) {
        FeatureEvaluationContext.FeatureEvaluationContextBuilder builder = FeatureEvaluationContext.builder();

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            builder.userId(principal.getId());
            if (principal.getRole() != null) {
                builder.role(principal.getRole().name());
            }

            // Derive verified company membership from backend relationships
            List<com.hyrrapp.modules.company.entity.CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId());
            if (!memberships.isEmpty()) {
                builder.companyId(memberships.get(0).getCompany().getId());
            }
        }

        if (provided != null) {
            // Provided context can specify required entitlement or supplemental non-identity attributes
            builder.requiredEntitlement(provided.getRequiredEntitlement());
            builder.attributes(provided.getAttributes());

            // If security context had no company but authenticated user belongs to provided company, verify it
            if (provided.getCompanyId() != null && auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
                boolean isMember = companyMemberRepository.existsByUserIdAndCompanyId(principal.getId(), provided.getCompanyId());
                if (isMember || principal.getRole() == Role.SUPER_ADMIN) {
                    builder.companyId(provided.getCompanyId());
                } else {
                    log.warn("Authenticated user {} attempted to evaluate context for unverified company {}",
                            principal.getId(), provided.getCompanyId());
                }
            }
        }

        return builder.build();
    }

    private String resolveSubjectIdForUnit(RolloutUnit unit, FeatureEvaluationContext context) {
        if (context == null) return null;
        if (unit == RolloutUnit.USER && context.getUserId() != null) {
            return String.valueOf(context.getUserId());
        }
        if (unit == RolloutUnit.COMPANY && context.getCompanyId() != null) {
            return String.valueOf(context.getCompanyId());
        }
        return null;
    }

    private boolean matchesSubject(FeatureFlagTargetingRule rule, FeatureEvaluationContext context) {
        if (rule == null || context == null) return false;

        TargetingSubjectType type = rule.getSubjectType();
        String ref = rule.getSubjectReference();

        return switch (type) {
            case ALL_ELIGIBLE_USERS -> true;
            case COMPANY -> context.getCompanyId() != null && String.valueOf(context.getCompanyId()).equals(ref);
            case USER -> context.getUserId() != null && String.valueOf(context.getUserId()).equals(ref);
            case ROLE -> context.getRole() != null && context.getRole().equalsIgnoreCase(ref);
        };
    }

    private FeatureEvaluationResult checkRequiredDependencies(
            FeatureFlag flag,
            Environment env,
            FeatureEvaluationContext context,
            java.util.Set<String> visitedChain,
            int depth,
            FeatureEvaluationResult candidateResult
    ) {
        List<FeatureFlagDependency> activeDeps = dependencyRepository
                .findActiveDependenciesWithRequiredFlag(flag.getId(), DependencyStatus.ACTIVE);

        if (activeDeps == null || activeDeps.isEmpty()) {
            return candidateResult;
        }

        java.util.Set<String> nextChain = new java.util.HashSet<>(visitedChain);
        nextChain.add(flag.getFlagKey());

        for (FeatureFlagDependency dep : activeDeps) {
            FeatureFlag required = dep.getRequiredFlag();
            if (required == null) {
                return FeatureEvaluationResult.disabled(
                        flag.getFlagKey(), env.getKey(),
                        EvaluationReasonCode.DEPENDENCY_CONFIGURATION_INVALID,
                        String.format("Feature '%s' requires dependency ID %d which is unresolvable", flag.getFlagKey(), dep.getId())
                );
            }

            if (required.getStatus() == FeatureFlagStatus.ARCHIVED) {
                return FeatureEvaluationResult.disabled(
                        flag.getFlagKey(), env.getKey(),
                        EvaluationReasonCode.DEPENDENCY_DISABLED,
                        String.format("Feature '%s' requires '%s' which is archived", flag.getFlagKey(), required.getFlagKey())
                );
            }

            FeatureEvaluationResult depResult = evaluateInternal(required.getFlagKey(), context, nextChain, depth + 1);

            if (!depResult.isEnabled()) {
                return FeatureEvaluationResult.disabled(
                        flag.getFlagKey(), env.getKey(),
                        EvaluationReasonCode.DEPENDENCY_DISABLED,
                        String.format("Feature '%s' requires feature '%s' which is currently disabled (%s: %s)",
                                flag.getFlagKey(), required.getFlagKey(), depResult.getReasonCode(), depResult.getReason())
                );
            }
        }

        return candidateResult;
    }

    private FeatureEvaluationResult evaluateFromProperties(
            String normalizedKey,
            String envKey,
            FeatureFlagProperties.FeatureFlagDefinition def,
            FeatureEvaluationContext context
    ) {
        if (!def.isEnabled()) {
            return FeatureEvaluationResult.disabled(
                    normalizedKey, envKey,
                    EvaluationReasonCode.FEATURE_DISABLED,
                    String.format("Feature '%s' is disabled in configuration", normalizedKey)
            );
        }

        String strategy = def.getStrategy() != null ? def.getStrategy().trim().toUpperCase() : "BOOLEAN";

        if ("ROLE".equals(strategy)) {
            String role = (context != null && context.getRole() != null) ? context.getRole() : null;
            if (role != null && def.getAllowedRoles() != null && def.getAllowedRoles().contains(role)) {
                return FeatureEvaluationResult.enabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.FEATURE_ENABLED,
                        String.format("Role '%s' matched allowed roles for '%s'", role, normalizedKey)
                );
            }
            return FeatureEvaluationResult.disabled(
                    normalizedKey, envKey,
                    EvaluationReasonCode.TARGETING_NOT_MATCHED,
                    String.format("Role '%s' does not match allowed roles for '%s'", role, normalizedKey)
            );
        }

        if ("PERCENTAGE".equals(strategy)) {
            int pct = def.getRolloutPercentage();
            if (pct <= 0) {
                return FeatureEvaluationResult.disabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED,
                        String.format("Rollout percentage is 0%% for '%s'", normalizedKey)
                );
            }
            if (pct >= 100) {
                return FeatureEvaluationResult.enabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.FEATURE_ENABLED,
                        String.format("Rollout percentage is 100%% for '%s'", normalizedKey)
                );
            }

            String subjectId = resolveSubjectIdForContext(context);
            if (subjectId == null) {
                return FeatureEvaluationResult.disabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED,
                        "Unauthenticated subject not assigned to rollout percentage"
                );
            }

            int bucket = rolloutBucketService.calculateBucket("prop-" + normalizedKey, "USER", subjectId);
            boolean eligible = rolloutBucketService.isBucketEligible(bucket, pct);
            if (eligible) {
                FeatureEvaluationResult res = FeatureEvaluationResult.enabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.FEATURE_ENABLED,
                        String.format("Subject '%s' qualified in rollout bucket %d/10000 (%d%%)", subjectId, bucket, pct)
                );
                res.setRolloutPercentage(pct);
                res.setRolloutBucket(bucket);
                return res;
            } else {
                FeatureEvaluationResult res = FeatureEvaluationResult.disabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED,
                        String.format("Subject excluded by rollout bucket %d/10000 (%d%%)", bucket, pct)
                );
                res.setRolloutPercentage(pct);
                res.setRolloutBucket(bucket);
                return res;
            }
        }

        if ("ALLOWLIST".equals(strategy)) {
            String subjectId = resolveSubjectIdForContext(context);
            if (subjectId != null && def.getAllowlist() != null && def.getAllowlist().contains(subjectId)) {
                return FeatureEvaluationResult.enabled(
                        normalizedKey, envKey,
                        EvaluationReasonCode.FEATURE_ENABLED,
                        String.format("Subject '%s' is in allowlist for '%s'", subjectId, normalizedKey)
                );
            }
            return FeatureEvaluationResult.disabled(
                    normalizedKey, envKey,
                    EvaluationReasonCode.TARGETING_NOT_MATCHED,
                    String.format("Subject '%s' not in allowlist for '%s'", subjectId, normalizedKey)
            );
        }

        return FeatureEvaluationResult.enabled(
                normalizedKey, envKey,
                EvaluationReasonCode.FEATURE_ENABLED,
                String.format("Feature '%s' enabled via configuration", normalizedKey)
        );
    }

    private String resolveSubjectIdForContext(FeatureEvaluationContext context) {
        if (context == null) return null;
        if (context.getUserId() != null) return String.valueOf(context.getUserId());
        if (context.getCompanyId() != null) return String.valueOf(context.getCompanyId());
        return null;
    }
}
