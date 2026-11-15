package com.hyrrapp.modules.support.ai.evaluation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiEvaluationPolicyDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiEvaluationResponse;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiReviewRequestDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.EvaluateAiOutputRequest;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationEntity;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiEvaluationRepository;
import com.hyrrapp.modules.support.ai.evaluation.service.AiConfidencePolicyService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiEvaluationService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiFallbackOrchestrationService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiHumanReviewService;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiEvaluationServiceImpl implements AiEvaluationService {

    private final AiEvaluationRepository evaluationRepository;
    private final AiConfidencePolicyService confidencePolicyService;
    private final AiHumanReviewService humanReviewService;
    private final AiFallbackOrchestrationService fallbackService;
    private final SupportKnowledgeArticleRepository knowledgeArticleRepository;

    private static final Set<String> SUPPORTED_OPERATIONS = Set.of(
            "TICKET_CLASSIFICATION",
            "DUPLICATE_DETECTION",
            "ROUTING_RECOMMENDATION",
            "KNOWLEDGE_SEARCH",
            "CONTEXTUAL_HELP_RECOMMENDATION",
            "REPLY_ASSISTANCE",
            "CONVERSATION_SUMMARIZATION",
            "TROUBLESHOOTING_RECOMMENDATION"
    );

    @Override
    @Transactional
    public AiEvaluationResponse evaluateAiOutput(EvaluateAiOutputRequest request, UserPrincipal principal) {
        String evaluationId = "EVAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        List<String> warnings = new ArrayList<>();

        // Stage 1: Request Eligibility
        String opType = request.getOperationType() != null ? request.getOperationType().toUpperCase() : "UNKNOWN";
        if (!SUPPORTED_OPERATIONS.contains(opType)) {
            return buildFailureResponse(evaluationId, request, "Unsupported AI operation: " + opType);
        }

        // Fetch applicable active policy
        AiEvaluationPolicyDto policy = confidencePolicyService.getActivePolicyForOperation(opType, request.getCompanyId());

        // Stage 2: Structural Validation
        String structuralValidity = "PASSED";
        if (request.getProposedOutput() == null || request.getProposedOutput().trim().isEmpty()) {
            structuralValidity = "FAILED";
            warnings.add("Proposed output is empty or whitespace only");
        } else if (request.getProposedOutput().length() > 10000) {
            structuralValidity = "FAILED";
            warnings.add("Proposed output exceeds maximum length threshold (10,000 characters)");
        }

        // Stage 3: Evidence Validation
        String evidenceValidity = "NOT_APPLICABLE";
        double evidenceCoverage = 1.0;
        if (policy.isRequireEvidenceCheck()) {
            if ("KNOWLEDGE_SEARCH".equals(opType) || "CONTEXTUAL_HELP_RECOMMENDATION".equals(opType) || "TROUBLESHOOTING_RECOMMENDATION".equals(opType)) {
                if (request.getReferencedArticleIds() == null || request.getReferencedArticleIds().isEmpty()) {
                    evidenceValidity = "WARNING";
                    evidenceCoverage = 0.0;
                    warnings.add("Operation requires grounding evidence, but no knowledge article references were supplied");
                } else {
                    long validArticles = request.getReferencedArticleIds().stream()
                            .filter(id -> knowledgeArticleRepository.findByArticleId(id).isPresent())
                            .count();
                    evidenceCoverage = (double) validArticles / request.getReferencedArticleIds().size();
                    evidenceValidity = evidenceCoverage >= 0.8 ? "PASSED" : "WARNING";
                    if (evidenceCoverage < 0.8) {
                        warnings.add("Partial evidence grounding: " + validArticles + "/" + request.getReferencedArticleIds().size() + " articles verified");
                    }
                }
            } else {
                evidenceValidity = "PASSED";
            }
        }

        // Stage 4: Operation-Specific Quality Checks
        String operationCheckValidity = "PASSED";
        if ("REPLY_ASSISTANCE".equals(opType)) {
            // Guard against internal note leakage
            String lower = request.getProposedOutput().toLowerCase();
            if (lower.contains("confidential note") || lower.contains("internal only") || lower.contains("agent internal")) {
                operationCheckValidity = "FAILED";
                warnings.add("Potential internal confidential note leaked into proposed customer reply");
            }
        } else if ("TROUBLESHOOTING_RECOMMENDATION".equals(opType)) {
            // Check for autonomous destructive actions
            if (Boolean.TRUE.equals(request.getContainsDestructiveActions()) ||
                    containsDestructiveKeywords(request.getProposedOutput())) {
                operationCheckValidity = "FAILED";
                warnings.add("Proposed recommendation contains unauthorized autonomous destructive commands");
            }
        }

        // Stage 5: Confidence-Policy Evaluation
        Double providerConfidence = request.getProviderConfidence();
        Double relevanceScore = request.getRelevanceScore();

        boolean requiresHumanReview = false;
        boolean fallbackApplied = false;
        String fallbackStrategy = null;
        String fallbackReason = null;
        String disposition;

        if ("FAILED".equals(structuralValidity) || "FAILED".equals(operationCheckValidity)) {
            disposition = "REJECTED";
            if ("HUMAN_REVIEW".equalsIgnoreCase(policy.getFallbackStrategy())) {
                requiresHumanReview = true;
            } else {
                fallbackApplied = true;
                fallbackStrategy = policy.getFallbackStrategy();
                fallbackReason = "Structural or safety check failed: " + String.join(", ", warnings);
            }
        } else if (policy.isRequireHumanReview()) {
            disposition = "REQUIRES_REVIEW";
            requiresHumanReview = true;
        } else if (providerConfidence != null && providerConfidence < policy.getReviewThresholdScore()) {
            // Below review threshold: invoke fallback strategy
            fallbackApplied = true;
            fallbackStrategy = policy.getFallbackStrategy();
            fallbackReason = String.format("Confidence (%.2f) below review threshold (%.2f)",
                    providerConfidence, policy.getReviewThresholdScore());
            disposition = "FALLBACK_APPLIED";
        } else if (providerConfidence != null && providerConfidence < policy.getMinAcceptanceScore()) {
            // Between review threshold and acceptance threshold: route to human review
            disposition = "REQUIRES_REVIEW";
            requiresHumanReview = true;
        } else {
            // Meets or exceeds acceptance threshold (or confidence not applicable)
            if (warnings.isEmpty()) {
                disposition = "ACCEPTED";
            } else {
                disposition = "ACCEPTED_WITH_WARNINGS";
            }
        }

        // Stage 6: Final Disposition & Persistence
        String warningsJson = warnings.isEmpty() ? null : String.join(" | ", warnings);
        String evaluatorUserId = principal != null ? String.valueOf(principal.getId()) : "system";

        AiEvaluationEntity entity = AiEvaluationEntity.builder()
                .evaluationId(evaluationId)
                .requestId(request.getRequestId())
                .ticketReference(request.getTicketReference())
                .operationType(opType)
                .companyId(request.getCompanyId())
                .policyId(policy.getPolicyId())
                .policyVersion(policy.getPolicyVersion())
                .providerConfidence(providerConfidence)
                .relevanceScore(relevanceScore)
                .evidenceCoverage(evidenceCoverage)
                .structuralValidity(structuralValidity)
                .evidenceValidity(evidenceValidity)
                .operationCheckValidity(operationCheckValidity)
                .disposition(disposition)
                .requiresHumanReview(requiresHumanReview)
                .fallbackApplied(fallbackApplied)
                .fallbackStrategy(fallbackStrategy)
                .fallbackReason(fallbackReason)
                .validationWarnings(warningsJson)
                .evaluatedContent(truncateForEvaluationStorage(request.getProposedOutput()))
                .evaluatedByUserId(evaluatorUserId)
                .createdAt(LocalDateTime.now())
                .build();

        evaluationRepository.save(entity);

        String reviewId = null;
        if (requiresHumanReview) {
            AiReviewRequestDto reviewReq = AiReviewRequestDto.builder()
                    .evaluationId(evaluationId)
                    .ticketReference(request.getTicketReference())
                    .operationType(opType)
                    .companyId(request.getCompanyId())
                    .policyId(policy.getPolicyId())
                    .policyVersion(policy.getPolicyVersion())
                    .reviewReason("AI output requires human review under policy " + policy.getPolicyId() +
                            (fallbackReason != null ? " (" + fallbackReason + ")" : ""))
                    .priority("TROUBLESHOOTING_RECOMMENDATION".equals(opType) ? "HIGH" : "MEDIUM")
                    .confidenceScore(providerConfidence)
                    .proposedOutput(request.getProposedOutput())
                    .validationWarnings(warnings)
                    .supportingEvidence(request.getReferencedArticleIds() != null ?
                            String.join(", ", request.getReferencedArticleIds()) : null)
                    .build();

            AiReviewRequestDto createdReview = humanReviewService.createReviewRequest(reviewReq);
            reviewId = createdReview.getReviewId();
        }

        if (fallbackApplied && fallbackStrategy != null) {
            fallbackService.executeFallback(opType, request.getTicketReference(), fallbackStrategy, fallbackReason);
        }

        log.info("Evaluated AI output {} for ticket {}: disposition={}, warnings={}",
                evaluationId, request.getTicketReference(), disposition, warnings.size());

        return AiEvaluationResponse.builder()
                .evaluationId(evaluationId)
                .requestId(request.getRequestId())
                .ticketReference(request.getTicketReference())
                .operationType(opType)
                .policyId(policy.getPolicyId())
                .policyVersion(policy.getPolicyVersion())
                .providerConfidence(providerConfidence)
                .relevanceScore(relevanceScore)
                .evidenceCoverage(evidenceCoverage)
                .structuralValidity(structuralValidity)
                .evidenceValidity(evidenceValidity)
                .operationCheckValidity(operationCheckValidity)
                .disposition(disposition)
                .requiresHumanReview(requiresHumanReview)
                .fallbackApplied(fallbackApplied)
                .fallbackStrategy(fallbackStrategy)
                .fallbackReason(fallbackReason)
                .validationWarnings(warnings)
                .evaluatedContent(entity.getEvaluatedContent())
                .reviewId(reviewId)
                .createdAt(entity.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AiEvaluationResponse getEvaluation(String evaluationId) {
        AiEvaluationEntity entity = evaluationRepository.findByEvaluationId(evaluationId)
                .orElseThrow(() -> new IllegalArgumentException("Evaluation not found: " + evaluationId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiEvaluationResponse> getEvaluationsForTicket(String ticketReference) {
        return evaluationRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiEvaluationResponse> getRecentEvaluations(int limit) {
        return evaluationRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .limit(limit > 0 ? limit : 20)
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private boolean containsDestructiveKeywords(String content) {
        if (content == null) return false;
        String upper = content.toUpperCase();
        return upper.contains("DROP TABLE") || upper.contains("DELETE FROM") ||
                upper.contains("REVOKE ROOT") || upper.contains("PURGE ALL");
    }

    private String truncateForEvaluationStorage(String text) {
        if (text == null) return null;
        if (text.length() <= 1000) return text;
        return text.substring(0, 997) + "...";
    }

    private AiEvaluationResponse buildFailureResponse(String evalId, EvaluateAiOutputRequest request, String error) {
        return AiEvaluationResponse.builder()
                .evaluationId(evalId)
                .requestId(request.getRequestId())
                .ticketReference(request.getTicketReference())
                .operationType(request.getOperationType())
                .disposition("PROCESSING_FAILED")
                .structuralValidity("FAILED")
                .evidenceValidity("NOT_APPLICABLE")
                .operationCheckValidity("FAILED")
                .requiresHumanReview(false)
                .fallbackApplied(true)
                .fallbackStrategy("MANUAL_WORKFLOW")
                .fallbackReason(error)
                .validationWarnings(List.of(error))
                .createdAt(LocalDateTime.now())
                .build();
    }

    private AiEvaluationResponse toDto(AiEvaluationEntity entity) {
        List<String> warnings = entity.getValidationWarnings() != null ?
                Arrays.asList(entity.getValidationWarnings().split(" \\| ")) : Collections.emptyList();

        return AiEvaluationResponse.builder()
                .evaluationId(entity.getEvaluationId())
                .requestId(entity.getRequestId())
                .ticketReference(entity.getTicketReference())
                .operationType(entity.getOperationType())
                .policyId(entity.getPolicyId())
                .policyVersion(entity.getPolicyVersion())
                .providerConfidence(entity.getProviderConfidence())
                .relevanceScore(entity.getRelevanceScore())
                .evidenceCoverage(entity.getEvidenceCoverage())
                .structuralValidity(entity.getStructuralValidity())
                .evidenceValidity(entity.getEvidenceValidity())
                .operationCheckValidity(entity.getOperationCheckValidity())
                .disposition(entity.getDisposition())
                .requiresHumanReview(Boolean.TRUE.equals(entity.getRequiresHumanReview()))
                .fallbackApplied(Boolean.TRUE.equals(entity.getFallbackApplied()))
                .fallbackStrategy(entity.getFallbackStrategy())
                .fallbackReason(entity.getFallbackReason())
                .validationWarnings(warnings)
                .evaluatedContent(entity.getEvaluatedContent())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

