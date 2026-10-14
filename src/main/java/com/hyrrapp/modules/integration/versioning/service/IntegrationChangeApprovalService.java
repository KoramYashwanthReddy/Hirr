package com.hyrrapp.modules.integration.versioning.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.ChangeApprovalDto;
import com.hyrrapp.modules.integration.versioning.dto.ReviewDecisionRequest;
import com.hyrrapp.modules.integration.versioning.dto.SubmitChangeReviewRequest;
import com.hyrrapp.modules.integration.versioning.entity.IntegrationConfigApproval;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.repository.IntegrationConfigApprovalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationChangeApprovalService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationConfigApprovalRepository approvalRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationRiskAssessmentService riskAssessmentService;
    private final IntegrationVersionComparisonService comparisonService;
    private final IntegrationConfigAuditService auditService;

    @Transactional
    public ChangeApprovalDto submitForReview(
            UserPrincipal principal,
            Long environmentId,
            Long configId,
            SubmitChangeReviewRequest request
    ) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));

        if (!config.getEnvironmentId().equals(env.getId())) {
            throw new BadRequestException("Configuration does not belong to specified environment");
        }

        if (config.isActive()) {
            throw new BadRequestException("Active configurations cannot be submitted for review directly; create a draft revision");
        }

        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instance not found: " + config.getInstanceId()));

        String checksum = calculateChecksum(config.getConfigData(), config.getCredentialReference());
        config.setConfigChecksum(checksum);

        // Find active or previous version to assess diff and risk
        Optional<IntegrationEnvironmentConfig> previousActive = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId());

        Map<String, Object> currentMap = comparisonService.parseMap(config.getConfigData());
        Map<String, Object> previousMap = previousActive
                .map(p -> comparisonService.parseMap(p.getConfigData()))
                .orElse(Collections.emptyMap());

        var diffs = comparisonService.computeFieldDifferences(previousMap, currentMap);
        var assessment = riskAssessmentService.assessRisk(
                previousActive.map(IntegrationEnvironmentConfig::getCredentialReference).orElse(null),
                config.getCredentialReference(),
                previousMap,
                currentMap,
                diffs,
                env.isProduction()
        );

        config.setRiskLevel(assessment.riskLevel());
        config.setChangeClassification(assessment.classification());
        config.setApprovalStatus(ChangeApprovalStatus.PENDING_REVIEW);
        if (request != null && request.getChangeSummary() != null && !request.getChangeSummary().isBlank()) {
            config.setChangeSummary(request.getChangeSummary());
        }
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());
        configRepository.save(config);

        IntegrationConfigApproval approval = IntegrationConfigApproval.builder()
                .configId(config.getId())
                .environmentId(env.getId())
                .instanceId(inst.getId())
                .approvalStatus(ChangeApprovalStatus.PENDING_REVIEW)
                .requestedBy(principal.getEmail())
                .requestedAt(LocalDateTime.now())
                .configChecksum(checksum)
                .riskLevel(assessment.riskLevel())
                .changeClassification(assessment.classification())
                .reviewComments(request != null ? request.getJustification() : null)
                .build();

        IntegrationConfigApproval savedApproval = approvalRepository.save(approval);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_UPDATED,
                env.getId(), inst.getId(), config.getId(), null,
                "Submitted configuration version " + config.getConfigVersion() + " for review. Risk: " + assessment.riskLevel(),
                "SUCCESS");

        return toDto(savedApproval, config, env, inst, principal);
    }

    @Transactional
    public ChangeApprovalDto reviewDecision(
            UserPrincipal principal,
            Long environmentId,
            Long configId,
            ReviewDecisionRequest request
    ) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));

        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instance not found: " + config.getInstanceId()));

        IntegrationConfigApproval latestApproval = approvalRepository.findFirstByConfigIdOrderByCreatedAtDesc(config.getId())
                .orElseThrow(() -> new BadRequestException("No pending review found for configuration " + configId));

        if (!ChangeApprovalStatus.PENDING_REVIEW.equals(latestApproval.getApprovalStatus())) {
            throw new BadRequestException("Configuration review is already finalized with status: " + latestApproval.getApprovalStatus());
        }

        // 1. Separation of duties check
        boolean isStrictApproval = env.isProduction() ||
                ChangeRiskLevel.HIGH.equals(config.getRiskLevel()) ||
                ChangeRiskLevel.CRITICAL.equals(config.getRiskLevel());

        if (isStrictApproval && principal.getEmail().equalsIgnoreCase(latestApproval.getRequestedBy())) {
            throw new BadRequestException("Separation of duties violation: The author (" + principal.getEmail() +
                    ") cannot approve their own change request for " + env.getName());
        }

        // 2. Immutability / Checksum stability check
        String currentChecksum = calculateChecksum(config.getConfigData(), config.getCredentialReference());
        if (!currentChecksum.equalsIgnoreCase(latestApproval.getConfigChecksum())) {
            throw new BadRequestException("Configuration has been modified since review submission. Checksum mismatch. Please re-submit review.");
        }

        if (request.getExpectedChecksum() != null && !request.getExpectedChecksum().equalsIgnoreCase(currentChecksum)) {
            throw new BadRequestException("Client-supplied expected checksum does not match current configuration checksum.");
        }

        // 3. Apply Decision
        latestApproval.setApprovalStatus(request.getDecision());
        latestApproval.setReviewedBy(principal.getEmail());
        latestApproval.setReviewedAt(LocalDateTime.now());
        latestApproval.setReviewComments(request.getComments());
        IntegrationConfigApproval saved = approvalRepository.save(latestApproval);

        config.setApprovalStatus(request.getDecision());
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());
        configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_UPDATED,
                env.getId(), inst.getId(), config.getId(), null,
                "Review decision for version " + config.getConfigVersion() + ": " + request.getDecision() +
                        (request.getComments() != null ? " (" + request.getComments() + ")" : ""),
                "SUCCESS");

        return toDto(saved, config, env, inst, principal);
    }

    @Transactional(readOnly = true)
    public List<ChangeApprovalDto> listPendingReviews(UserPrincipal principal, Long environmentId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        List<IntegrationConfigApproval> pending = approvalRepository
                .findByEnvironmentIdAndApprovalStatusOrderByCreatedAtDesc(env.getId(), ChangeApprovalStatus.PENDING_REVIEW);

        List<ChangeApprovalDto> result = new ArrayList<>();
        for (IntegrationConfigApproval app : pending) {
            IntegrationEnvironmentConfig config = configRepository.findById(app.getConfigId()).orElse(null);
            if (config != null) {
                IntegrationInstance inst = instanceRepository.findById(config.getInstanceId()).orElse(null);
                if (inst != null) {
                    result.add(toDto(app, config, env, inst, principal));
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<ChangeApprovalDto> getApprovalHistory(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));
        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instance not found: " + config.getInstanceId()));

        return approvalRepository.findByConfigIdOrderByCreatedAtDesc(config.getId()).stream()
                .map(app -> toDto(app, config, env, inst, principal))
                .toList();
    }

    public String calculateChecksum(String configData, String credentialReference) {
        String canonical = (configData != null ? configData.trim() : "") + "|" +
                (credentialReference != null ? credentialReference.trim() : "");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not supported", e);
        }
    }

    private ChangeApprovalDto toDto(
            IntegrationConfigApproval app,
            IntegrationEnvironmentConfig config,
            IntegrationEnvironment env,
            IntegrationInstance inst,
            UserPrincipal principal
    ) {
        boolean canApprove = true;
        boolean isStrictApproval = env.isProduction() ||
                ChangeRiskLevel.HIGH.equals(config.getRiskLevel()) ||
                ChangeRiskLevel.CRITICAL.equals(config.getRiskLevel());

        if (isStrictApproval && principal.getEmail().equalsIgnoreCase(app.getRequestedBy())) {
            canApprove = false;
        }

        return ChangeApprovalDto.builder()
                .id(app.getId())
                .configId(config.getId())
                .configVersion(config.getConfigVersion())
                .environmentId(env.getId())
                .environmentName(env.getName())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .approvalStatus(app.getApprovalStatus())
                .requestedBy(app.getRequestedBy())
                .requestedAt(app.getRequestedAt())
                .reviewedBy(app.getReviewedBy())
                .reviewedAt(app.getReviewedAt())
                .reviewComments(app.getReviewComments())
                .configChecksum(app.getConfigChecksum())
                .riskLevel(app.getRiskLevel())
                .changeClassification(app.getChangeClassification())
                .canApprove(canApprove)
                .build();
    }
}
