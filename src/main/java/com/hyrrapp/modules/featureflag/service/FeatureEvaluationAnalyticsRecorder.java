package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationEvent;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureEvaluationAnalyticsRecorder {

    private final FeatureEvaluationMetrics metrics;
    private final FeatureAnalyticsEventBuffer eventBuffer;
    private final FeatureFlagRepository featureFlagRepository;

    public void recordEvaluation(
            FeatureEvaluationResult result,
            FeatureEvaluationContext context,
            long latencyMs,
            int depth
    ) {
        if (result == null) {
            return;
        }

        // Only record top-level evaluations (depth == 0) to avoid double-counting recursive dependency checks
        if (depth > 0) {
            return;
        }

        try {
            String featureKey = result.getFeatureKey() != null ? result.getFeatureKey() : "UNKNOWN";
            String envKey = result.getEnvironmentKey() != null ? result.getEnvironmentKey() : "UNKNOWN";
            EvaluationOutcome outcome = result.isEnabled() ? EvaluationOutcome.ENABLED : EvaluationOutcome.DISABLED;
            EvaluationReasonCode reasonCode = result.getReasonCode();

            // 1. Record in-memory operational metrics via Micrometer
            metrics.recordEvaluation(featureKey, envKey, outcome, reasonCode, latencyMs);
            if (reasonCode != null) {
                if (reasonCode.isError()) {
                    metrics.recordError(featureKey, envKey, reasonCode);
                }
                if (reasonCode.isDependencyFailure()) {
                    metrics.recordDependencyFailure(featureKey, reasonCode);
                }
            }

            // 2. Resolve feature flag entity reference if available (safe lookup)
            FeatureFlag flag = null;
            if (result.getFeatureKey() != null) {
                Optional<FeatureFlag> flagOpt = featureFlagRepository.findByFlagKey(result.getFeatureKey());
                if (flagOpt.isPresent()) {
                    flag = flagOpt.get();
                }
            }

            // 3. Build durable evaluation event
            FeatureEvaluationEvent event = FeatureEvaluationEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .featureFlag(flag)
                    .featureKey(featureKey)
                    .environmentKey(envKey)
                    .outcome(outcome)
                    .reasonCode(reasonCode != null ? reasonCode : EvaluationReasonCode.EVALUATION_ERROR)
                    .reason(result.getReason())
                    .latencyMs(latencyMs)
                    .companyId(context != null ? context.getCompanyId() : null)
                    .userId(context != null ? context.getUserId() : null)
                    .rolloutPercentage(result.getRolloutPercentage())
                    .matchedRuleId(result.getMatchedRuleId())
                    .evaluatedAt(Instant.now())
                    .build();

            // 4. Enqueue to bounded buffer for batch persistence
            eventBuffer.enqueue(event);

        } catch (Exception ex) {
            // Analytics failures must never alter evaluation results or propagate exceptions
            log.trace("Suppressed error in analytics collection for feature {}: {}",
                    result.getFeatureKey(), ex.getMessage());
        }
    }
}
