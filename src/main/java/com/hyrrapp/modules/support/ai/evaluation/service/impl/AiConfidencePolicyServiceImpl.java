package com.hyrrapp.modules.support.ai.evaluation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiEvaluationPolicyDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.CreateEvaluationPolicyRequest;
import com.hyrrapp.modules.support.ai.evaluation.dto.UpdateEvaluationPolicyRequest;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationPolicyEntity;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiEvaluationPolicyRepository;
import com.hyrrapp.modules.support.ai.evaluation.service.AiConfidencePolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiConfidencePolicyServiceImpl implements AiConfidencePolicyService {

    private final AiEvaluationPolicyRepository policyRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AiEvaluationPolicyDto> getAllPolicies() {
        return policyRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiEvaluationPolicyDto> getPoliciesByOperation(String operationType) {
        return policyRepository.findByOperationTypeOrderByCreatedAtDesc(operationType).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AiEvaluationPolicyDto getPolicy(String policyId) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public AiEvaluationPolicyDto getActivePolicyForOperation(String operationType, String companyId) {
        List<AiEvaluationPolicyEntity> list = policyRepository.findActivePoliciesForOperation(operationType, companyId);
        if (!list.isEmpty()) {
            return toDto(list.get(0));
        }
        return policyRepository.findFirstByOperationTypeAndStatusOrderByPolicyVersionDesc(operationType, "ACTIVE")
                .map(this::toDto)
                .orElseGet(() -> createDefaultInMemoryPolicy(operationType));
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto createPolicy(CreateEvaluationPolicyRequest request, UserPrincipal principal) {
        validateThresholds(request.getMinAcceptanceScore(), request.getReviewThresholdScore());

        String policyId = "POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String creator = principal != null ? principal.getUsername() : "system_admin";

        AiEvaluationPolicyEntity entity = AiEvaluationPolicyEntity.builder()
                .policyId(policyId)
                .policyName(request.getPolicyName())
                .operationType(request.getOperationType())
                .companyId(request.getCompanyId())
                .minAcceptanceScore(request.getMinAcceptanceScore())
                .reviewThresholdScore(request.getReviewThresholdScore())
                .requireEvidenceCheck(request.getRequireEvidenceCheck() != null ? request.getRequireEvidenceCheck() : true)
                .requireStructuralCheck(request.getRequireStructuralCheck() != null ? request.getRequireStructuralCheck() : true)
                .requireHumanReview(request.getRequireHumanReview() != null ? request.getRequireHumanReview() : false)
                .fallbackStrategy(request.getFallbackStrategy() != null ? request.getFallbackStrategy() : "MANUAL_WORKFLOW")
                .policyVersion(1)
                .status("DRAFT")
                .createdBy(creator)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Created draft evaluation policy: {} for operation: {} by: {}", policyId, request.getOperationType(), creator);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto updatePolicy(String policyId, UpdateEvaluationPolicyRequest request, UserPrincipal principal) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        if ("ACTIVE".equalsIgnoreCase(entity.getStatus()) || "RETIRED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Active or retired policies cannot be directly mutated. Submit a new revision.");
        }

        if (request.getMinAcceptanceScore() != null && request.getReviewThresholdScore() != null) {
            validateThresholds(request.getMinAcceptanceScore(), request.getReviewThresholdScore());
            entity.setMinAcceptanceScore(request.getMinAcceptanceScore());
            entity.setReviewThresholdScore(request.getReviewThresholdScore());
        }

        if (request.getPolicyName() != null && !request.getPolicyName().isBlank()) {
            entity.setPolicyName(request.getPolicyName());
        }
        if (request.getRequireEvidenceCheck() != null) {
            entity.setRequireEvidenceCheck(request.getRequireEvidenceCheck());
        }
        if (request.getRequireStructuralCheck() != null) {
            entity.setRequireStructuralCheck(request.getRequireStructuralCheck());
        }
        if (request.getRequireHumanReview() != null) {
            entity.setRequireHumanReview(request.getRequireHumanReview());
        }
        if (request.getFallbackStrategy() != null) {
            entity.setFallbackStrategy(request.getFallbackStrategy());
        }

        entity.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Updated draft evaluation policy: {}", policyId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto submitForApproval(String policyId, UserPrincipal principal) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        if (!"DRAFT".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Only DRAFT policies can be submitted for approval.");
        }

        entity.setStatus("PENDING_APPROVAL");
        entity.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Policy {} submitted for approval", policyId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto approvePolicy(String policyId, UserPrincipal principal) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        if (!"PENDING_APPROVAL".equalsIgnoreCase(entity.getStatus()) && !"DRAFT".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Only policies in DRAFT or PENDING_APPROVAL can be approved.");
        }

        String approver = principal != null ? principal.getUsername() : "approver";
        // Separation of duties check
        if (entity.getCreatedBy() != null && entity.getCreatedBy().equalsIgnoreCase(approver) &&
                principal != null && !hasSuperAdminPrivilege(principal)) {
            throw new IllegalStateException("Separation of duties violation: Creator cannot approve their own policy.");
        }

        entity.setApprovedBy(approver);
        entity.setStatus("APPROVED");
        entity.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Policy {} approved by {}", policyId, approver);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto activatePolicy(String policyId, UserPrincipal principal) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        if (!"APPROVED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Only APPROVED policies can be activated.");
        }

        String activator = principal != null ? principal.getUsername() : "activator";
        if (entity.getCreatedBy() != null && entity.getCreatedBy().equalsIgnoreCase(activator) &&
                principal != null && !hasSuperAdminPrivilege(principal)) {
            throw new IllegalStateException("Separation of duties violation: Creator cannot activate their own policy.");
        }

        entity.setStatus("ACTIVE");
        entity.setActivatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Policy {} activated by {}", policyId, activator);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiEvaluationPolicyDto retirePolicy(String policyId, UserPrincipal principal) {
        AiEvaluationPolicyEntity entity = policyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyId));

        entity.setStatus("RETIRED");
        entity.setUpdatedAt(LocalDateTime.now());
        AiEvaluationPolicyEntity saved = policyRepository.save(entity);
        log.info("Policy {} retired", policyId);
        return toDto(saved);
    }

    private void validateThresholds(Double minAcceptance, Double reviewThreshold) {
        if (minAcceptance == null || minAcceptance < 0.0 || minAcceptance > 1.0) {
            throw new IllegalArgumentException("minAcceptanceScore must be between 0.0 and 1.0");
        }
        if (reviewThreshold == null || reviewThreshold < 0.0 || reviewThreshold > 1.0) {
            throw new IllegalArgumentException("reviewThresholdScore must be between 0.0 and 1.0");
        }
        if (reviewThreshold > minAcceptance) {
            throw new IllegalArgumentException("reviewThresholdScore cannot exceed minAcceptanceScore");
        }
    }

    private boolean hasSuperAdminPrivilege(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private AiEvaluationPolicyDto createDefaultInMemoryPolicy(String operationType) {
        return AiEvaluationPolicyDto.builder()
                .policyId("POL-DEFAULT-" + operationType)
                .policyName("Default Fallback Policy for " + operationType)
                .operationType(operationType)
                .minAcceptanceScore(0.80)
                .reviewThresholdScore(0.60)
                .requireEvidenceCheck(true)
                .requireStructuralCheck(true)
                .requireHumanReview(false)
                .fallbackStrategy("MANUAL_WORKFLOW")
                .policyVersion(1)
                .status("ACTIVE")
                .createdBy("system")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private AiEvaluationPolicyDto toDto(AiEvaluationPolicyEntity entity) {
        return AiEvaluationPolicyDto.builder()
                .policyId(entity.getPolicyId())
                .policyName(entity.getPolicyName())
                .operationType(entity.getOperationType())
                .companyId(entity.getCompanyId())
                .minAcceptanceScore(entity.getMinAcceptanceScore())
                .reviewThresholdScore(entity.getReviewThresholdScore())
                .requireEvidenceCheck(Boolean.TRUE.equals(entity.getRequireEvidenceCheck()))
                .requireStructuralCheck(Boolean.TRUE.equals(entity.getRequireStructuralCheck()))
                .requireHumanReview(Boolean.TRUE.equals(entity.getRequireHumanReview()))
                .fallbackStrategy(entity.getFallbackStrategy())
                .policyVersion(entity.getPolicyVersion())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .approvedBy(entity.getApprovedBy())
                .activatedAt(entity.getActivatedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

