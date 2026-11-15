package com.hyrrapp.modules.support.ai.evaluation.service.impl;

import com.hyrrapp.modules.support.ai.evaluation.dto.AiFallbackPolicyDto;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationPolicyEntity;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiEvaluationPolicyRepository;
import com.hyrrapp.modules.support.ai.evaluation.service.AiFallbackOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiFallbackOrchestrationServiceImpl implements AiFallbackOrchestrationService {

    private final AiEvaluationPolicyRepository policyRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AiFallbackPolicyDto> getAllFallbackPolicies() {
        return policyRepository.findByStatusOrderByCreatedAtDesc("ACTIVE").stream()
                .map(p -> AiFallbackPolicyDto.builder()
                        .policyId(p.getPolicyId())
                        .operationType(p.getOperationType())
                        .fallbackStrategy(p.getFallbackStrategy())
                        .failClosedOnPrivacy(true)
                        .failClosedOnAuth(true)
                        .status(p.getStatus())
                        .lastUpdated(p.getUpdatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AiFallbackPolicyDto updateFallbackPolicy(String policyId, String fallbackStrategy) {
        AiEvaluationPolicyEntity policy = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        policy.setFallbackStrategy(fallbackStrategy.toUpperCase());
        policy.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(policy);

        log.info("Updated fallback strategy for policy {} to {}", policyId, fallbackStrategy);

        return AiFallbackPolicyDto.builder()
                .policyId(saved.getPolicyId())
                .operationType(saved.getOperationType())
                .fallbackStrategy(saved.getFallbackStrategy())
                .failClosedOnPrivacy(true)
                .failClosedOnAuth(true)
                .status(saved.getStatus())
                .lastUpdated(saved.getUpdatedAt())
                .build();
    }

    @Override
    public String executeFallback(String operationType, String ticketReference, String strategy, String reason) {
        log.warn("Executing fallback for operation: {} ticket: {} strategy: {} reason: {}",
                operationType, ticketReference, strategy, reason);

        switch (strategy.toUpperCase()) {
            case "DETERMINISTIC_PROCESSING":
                return "DETERMINISTIC_FALLBACK: Routed via rule-based deterministic matching for " + ticketReference;
            case "HUMAN_REVIEW":
                return "HUMAN_REVIEW_ROUTED: AI output queued for specialist human review due to: " + reason;
            case "PARTIAL_RESULT":
                return "PARTIAL_RESULT: Baseline structural template provided without autonomous predictions.";
            case "REJECT":
                return "REJECTED_UNSAFE: Output rejected under fail-closed security policy. Manual agent action required.";
            case "MANUAL_WORKFLOW":
            default:
                return "MANUAL_WORKFLOW: AI assistance unavailable. Please proceed with standard manual workflow.";
        }
    }
}

