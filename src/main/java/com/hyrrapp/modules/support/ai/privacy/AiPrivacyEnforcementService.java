package com.hyrrapp.modules.support.ai.privacy;

import com.hyrrapp.modules.support.ai.entity.AiPrivacyPolicyEntity;
import com.hyrrapp.modules.support.ai.repository.AiPrivacyPolicyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiPrivacyEnforcementService {

    private final AiPrivacyPolicyRepository policyRepository;
    private final DataMinimizationSanitizer sanitizer;

    public PrivacyEvaluationResult evaluate(String operationType, String dataClassification, boolean isExternalProvider) {
        log.debug("Evaluating AI privacy policy for op: {}, classification: {}, isExternal: {}",
                operationType, dataClassification, isExternalProvider);

        if (dataClassification == null || dataClassification.trim().isEmpty()) {
            dataClassification = "INTERNAL";
        }
        String cleanClassification = dataClassification.trim().toUpperCase();

        // 1. Invariant: RESTRICTED classification is NEVER permitted for external model processing
        if ("RESTRICTED".equals(cleanClassification) && isExternalProvider) {
            log.warn("Fail-Closed Privacy Violation: RESTRICTED data cannot be processed by external provider!");
            return PrivacyEvaluationResult.builder()
                    .isAllowed(false)
                    .denialReason("Data classification RESTRICTED strictly prohibits external AI provider dispatch.")
                    .build();
        }

        // 2. Lookup policy
        Optional<AiPrivacyPolicyEntity> policyOpt = policyRepository.findByOperationTypeAndDataClassificationAndIsActiveTrue(
                operationType, cleanClassification
        );

        if (policyOpt.isEmpty()) {
            // Invariant: Missing policy fails closed for external processing
            if (isExternalProvider) {
                log.warn("Fail-Closed Privacy Guard: No active privacy policy for op: {} and classification: {}. Denying external dispatch.",
                        operationType, cleanClassification);
                return PrivacyEvaluationResult.builder()
                        .isAllowed(false)
                        .denialReason("No active privacy policy registered for operation: " + operationType +
                                " with classification: " + cleanClassification + ". Request denied by fail-closed guard.")
                        .build();
            } else {
                // Internal mock provider is allowed with internal default redaction
                return PrivacyEvaluationResult.builder()
                        .isAllowed(true)
                        .policyCode("DEFAULT-INTERNAL-FAILSAFE")
                        .requiresRedaction(true)
                        .redactEmails(true)
                        .redactPhones(true)
                        .redactIdentifiers(true)
                        .allowExternalProcessing(false)
                        .build();
            }
        }

        AiPrivacyPolicyEntity policy = policyOpt.get();

        if (isExternalProvider && !Boolean.TRUE.equals(policy.getAllowExternalProcessing())) {
            return PrivacyEvaluationResult.builder()
                    .isAllowed(false)
                    .policyCode(policy.getPolicyCode())
                    .denialReason("Privacy policy " + policy.getPolicyCode() + " explicitly disallows external processing.")
                    .build();
        }

        return PrivacyEvaluationResult.builder()
                .isAllowed(true)
                .policyCode(policy.getPolicyCode())
                .requiresRedaction(Boolean.TRUE.equals(policy.getRedactionRequired()))
                .redactEmails(Boolean.TRUE.equals(policy.getRedactEmails()))
                .redactPhones(Boolean.TRUE.equals(policy.getRedactPhones()))
                .redactIdentifiers(Boolean.TRUE.equals(policy.getRedactIdentifiers()))
                .allowExternalProcessing(Boolean.TRUE.equals(policy.getAllowExternalProcessing()))
                .build();
    }

    public String applyMinimization(String content, PrivacyEvaluationResult evalResult) {
        if (content == null || !evalResult.isRequiresRedaction()) {
            return content;
        }
        return sanitizer.sanitize(
                content,
                evalResult.isRedactEmails(),
                evalResult.isRedactPhones(),
                evalResult.isRedactIdentifiers()
        );
    }
}

