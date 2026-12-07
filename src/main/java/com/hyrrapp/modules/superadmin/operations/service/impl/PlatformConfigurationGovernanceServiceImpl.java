package com.hyrrapp.modules.superadmin.operations.service.impl;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.entity.PlatformConfigurationChangeEntity;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import com.hyrrapp.modules.superadmin.operations.repository.PlatformConfigurationChangeRepository;
import com.hyrrapp.modules.superadmin.operations.service.PlatformConfigurationGovernanceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformConfigurationGovernanceServiceImpl implements PlatformConfigurationGovernanceService {

    private final PlatformConfigurationChangeRepository configRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional
    public PlatformConfigurationChangeDto proposeConfiguration(ProposeConfigurationRequest request, String requesterEmail, String correlationId) {
        String key = request.getConfigKey().trim();
        validateConfigKeySafety(key);

        // Disallow embedding plaintext passwords, jwt secrets, or private keys
        String proposedVal = request.getProposedValue().trim();
        if (proposedVal.toLowerCase().contains("password") || proposedVal.toLowerCase().contains("secret") || proposedVal.startsWith("ey")) {
            throw new IllegalArgumentException("Direct secret or private key embedding in configuration values is prohibited by security policy.");
        }

        List<PlatformConfigurationChangeEntity> existing = configRepository.findByConfigKeyOrderByVersionDesc(key);
        int nextVersion = existing.isEmpty() ? 1 : existing.get(0).getVersion() + 1;
        String currentVal = existing.isEmpty() ? null : existing.get(0).getProposedValue();

        String changeRef = "CFG-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String safeJustification = SensitiveDataRedactor.redact(request.getJustification());

        PlatformConfigurationChangeEntity entity = PlatformConfigurationChangeEntity.builder()
                .changeRef(changeRef)
                .configKey(key)
                .category(request.getCategory())
                .currentValue(currentVal)
                .proposedValue(proposedVal)
                .status(ConfigurationChangeStatus.DRAFT)
                .version(nextVersion)
                .requestedBy(requesterEmail != null ? requesterEmail : "admin@hyrrapp.com")
                .justification(safeJustification)
                .correlationId(correlationId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        PlatformConfigurationChangeEntity saved = configRepository.save(entity);

        auditLogService.logAction(
                null,
                saved.getRequestedBy(),
                null,
                null,
                "CONFIG_PROPOSAL_CREATED",
                "Configuration proposal created for key: " + key + " (v" + nextVersion + ")",
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + changeRef + "\",\"configKey\":\"" + key + "\",\"version\":" + nextVersion + "}"
        );

        log.info("[CONFIG-PROPOSAL] Created change {} for key {} (v{}) by {}", changeRef, key, nextVersion, saved.getRequestedBy());
        return toDto(saved);
    }

    @Override
    @Transactional
    public PlatformConfigurationChangeDto submitForApproval(String changeRef, String actorEmail) {
        PlatformConfigurationChangeEntity change = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));

        if (change.getStatus() != ConfigurationChangeStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT configurations can be submitted for approval. Current status: " + change.getStatus());
        }

        change.setStatus(ConfigurationChangeStatus.PENDING_APPROVAL);
        change.setUpdatedAt(LocalDateTime.now());
        PlatformConfigurationChangeEntity saved = configRepository.save(change);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONFIG_SUBMITTED_FOR_APPROVAL",
                "Configuration change " + changeRef + " submitted for approval",
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + changeRef + "\",\"configKey\":\"" + change.getConfigKey() + "\"}"
        );

        log.info("[CONFIG-SUBMITTED] Change {} submitted for approval by {}", changeRef, actorEmail);
        return toDto(saved);
    }

    @Override
    @Transactional
    public PlatformConfigurationChangeDto approveConfiguration(String changeRef, ApproveConfigurationRequest request, String approverEmail) {
        PlatformConfigurationChangeEntity change = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));

        if (change.getStatus() != ConfigurationChangeStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Only PENDING_APPROVAL configurations can be approved. Current status: " + change.getStatus());
        }

        // STRICT SEPARATION OF DUTIES ENFORCEMENT
        if (change.getRequestedBy() != null && change.getRequestedBy().equalsIgnoreCase(approverEmail)) {
            auditLogService.logAction(
                    null,
                    approverEmail,
                    null,
                    null,
                    "CONFIG_APPROVAL_DENIED_SELF_APPROVAL",
                    "Self-approval rejected for change " + changeRef + " (Separation of Duties)",
                    "SECURITY_INCIDENT",
                    AuditSeverity.HIGH,
                    "FAILURE",
                    null,
                    "{\"changeRef\":\"" + changeRef + "\",\"violation\":\"SEPARATION_OF_DUTIES\"}"
            );
            throw new SecurityException("Separation of duties violation: Requester (" + change.getRequestedBy() + ") cannot approve their own configuration change.");
        }

        change.setStatus(ConfigurationChangeStatus.APPROVED);
        change.setApprovedBy(approverEmail);
        change.setUpdatedAt(LocalDateTime.now());
        PlatformConfigurationChangeEntity saved = configRepository.save(change);

        auditLogService.logAction(
                null,
                approverEmail,
                null,
                null,
                "CONFIG_APPROVED",
                "Configuration change " + changeRef + " approved by " + approverEmail,
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.HIGH,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + changeRef + "\",\"approvedBy\":\"" + approverEmail + "\"}"
        );

        log.info("[CONFIG-APPROVED] Change {} approved by {}", changeRef, approverEmail);
        return toDto(saved);
    }

    @Override
    @Transactional
    public PlatformConfigurationChangeDto rejectConfiguration(String changeRef, RejectConfigurationRequest request, String actorEmail) {
        PlatformConfigurationChangeEntity change = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));

        if (change.getStatus() != ConfigurationChangeStatus.PENDING_APPROVAL && change.getStatus() != ConfigurationChangeStatus.DRAFT) {
            throw new IllegalStateException("Configuration cannot be rejected in state: " + change.getStatus());
        }

        change.setStatus(ConfigurationChangeStatus.REJECTED);
        change.setRejectionReason(request.getRejectionReason());
        change.setUpdatedAt(LocalDateTime.now());
        PlatformConfigurationChangeEntity saved = configRepository.save(change);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONFIG_REJECTED",
                "Configuration change " + changeRef + " rejected: " + request.getRejectionReason(),
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + changeRef + "\",\"reason\":\"" + request.getRejectionReason() + "\"}"
        );

        log.info("[CONFIG-REJECTED] Change {} rejected by {}: {}", changeRef, actorEmail, request.getRejectionReason());
        return toDto(saved);
    }

    @Override
    @Transactional
    public PlatformConfigurationChangeDto publishConfiguration(String changeRef, String actorEmail) {
        PlatformConfigurationChangeEntity change = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));

        if (change.getStatus() != ConfigurationChangeStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED configurations can be published. Current status: " + change.getStatus());
        }

        change.setStatus(ConfigurationChangeStatus.PUBLISHED);
        change.setPublishedAt(LocalDateTime.now());
        change.setUpdatedAt(LocalDateTime.now());
        PlatformConfigurationChangeEntity saved = configRepository.save(change);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONFIG_PUBLISHED",
                "Configuration published for key " + change.getConfigKey() + " (v" + change.getVersion() + ")",
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.CRITICAL,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + changeRef + "\",\"configKey\":\"" + change.getConfigKey() + "\",\"version\":" + change.getVersion() + "}"
        );

        log.info("[CONFIG-PUBLISHED] Change {} (key: {}) published by {}", changeRef, change.getConfigKey(), actorEmail);
        return toDto(saved);
    }

    @Override
    @Transactional
    public PlatformConfigurationChangeDto rollbackConfiguration(String changeRef, RollbackConfigurationRequest request, String actorEmail) {
        PlatformConfigurationChangeEntity currentChange = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));

        if (currentChange.getStatus() != ConfigurationChangeStatus.PUBLISHED) {
            throw new IllegalStateException("Only PUBLISHED configurations can be rolled back. Current status: " + currentChange.getStatus());
        }

        String key = currentChange.getConfigKey();
        List<PlatformConfigurationChangeEntity> allVersions = configRepository.findByConfigKeyOrderByVersionDesc(key);

        PlatformConfigurationChangeEntity targetVersion = allVersions.stream()
                .filter(v -> v.getVersion().equals(request.getTargetVersion()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Target version " + request.getTargetVersion() + " not found for key: " + key));

        if (targetVersion.getStatus() != ConfigurationChangeStatus.PUBLISHED
                && targetVersion.getStatus() != ConfigurationChangeStatus.ROLLED_BACK) {
            throw new IllegalStateException("Rollback target must be a previously published version");
        }

        int nextVersion = allVersions.get(0).getVersion() + 1;
        String newChangeRef = "CFG-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        PlatformConfigurationChangeEntity rollbackRecord = PlatformConfigurationChangeEntity.builder()
                .changeRef(newChangeRef)
                .configKey(key)
                .category(currentChange.getCategory())
                .currentValue(currentChange.getProposedValue())
                .proposedValue(targetVersion.getProposedValue())
                .status(ConfigurationChangeStatus.PENDING_APPROVAL)
                .version(nextVersion)
                .requestedBy(actorEmail)
                .justification("ROLLBACK to v" + request.getTargetVersion() + ": "
                        + SensitiveDataRedactor.redact(request.getJustification()))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        PlatformConfigurationChangeEntity saved = configRepository.save(rollbackRecord);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONFIG_ROLLBACK_REQUESTED",
                "Rollback approval requested for " + key + " from v" + currentChange.getVersion()
                        + " to v" + targetVersion.getVersion() + " (as v" + nextVersion + ")",
                "PLATFORM_ADMINISTRATION",
                AuditSeverity.HIGH,
                "SUCCESS",
                null,
                "{\"changeRef\":\"" + newChangeRef + "\",\"rolledBackFrom\":\"" + changeRef + "\",\"targetVersion\":" + request.getTargetVersion() + "}"
        );

        log.info("[CONFIG-ROLLBACK] Approval requested for key {} to v{} (new ref {}) by {}",
                key, request.getTargetVersion(), newChangeRef, actorEmail);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformConfigurationChangeDto getConfigurationByRef(String changeRef) {
        PlatformConfigurationChangeEntity change = configRepository.findByChangeRef(changeRef)
                .orElseThrow(() -> new IllegalArgumentException("Configuration change not found: " + changeRef));
        return toDto(change);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlatformConfigurationChangeDto> listConfigurations(ConfigurationChangeStatus status, ConfigurationCategory category, Pageable pageable) {
        if (status != null) {
            return configRepository.findByStatusOrderByCreatedAtDesc(status, pageable).map(this::toDto);
        } else if (category != null) {
            return configRepository.findByCategoryOrderByCreatedAtDesc(category, pageable).map(this::toDto);
        }
        return configRepository.findAll(pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public long countPendingApprovals() {
        return configRepository.countByStatus(ConfigurationChangeStatus.PENDING_APPROVAL);
    }

    private void validateConfigKeySafety(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Configuration key cannot be empty");
        }
        if (key.contains(";") || key.contains("--") || key.contains("/*") || key.contains("exec") || key.contains("drop")) {
            throw new IllegalArgumentException("Illegal characters or commands detected in configuration key");
        }
    }

    private PlatformConfigurationChangeDto toDto(PlatformConfigurationChangeEntity e) {
        return PlatformConfigurationChangeDto.builder()
                .id(e.getId())
                .changeRef(e.getChangeRef())
                .configKey(e.getConfigKey())
                .category(e.getCategory())
                .currentValue(e.getCurrentValue())
                .proposedValue(e.getProposedValue())
                .status(e.getStatus())
                .version(e.getVersion())
                .requestedBy(e.getRequestedBy())
                .approvedBy(e.getApprovedBy())
                .justification(e.getJustification())
                .rejectionReason(e.getRejectionReason())
                .correlationId(e.getCorrelationId())
                .publishedAt(e.getPublishedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

