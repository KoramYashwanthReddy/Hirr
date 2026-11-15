package com.hyrrapp.modules.support.incident.communication.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentPublicationAuditRecordEntity;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentRecoveryUpdateEntity;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentPublicationAuditRecordRepository;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentRecoveryUpdateRepository;
import com.hyrrapp.modules.support.incident.communication.service.IncidentRecoveryUpdateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentRecoveryUpdateServiceImpl implements IncidentRecoveryUpdateService {

    private final IncidentRecoveryUpdateRepository recoveryUpdateRepository;
    private final IncidentPublicationAuditRecordRepository auditRecordRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public IncidentRecoveryUpdateResponse createRecoveryUpdate(CreateRecoveryUpdateRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageRecoveryUpdates(principal)) {
            throw new AccessDeniedException("User is not authorized to create recovery updates");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String ref = generateRecoveryReference();

        // If resolution time is null, enforce explicit uncertainty representation
        boolean explicitlyUnknown = req.getEstimatedResolutionTime() == null || req.isEstimateExplicitlyUnknown();

        IncidentRecoveryUpdateEntity entity = IncidentRecoveryUpdateEntity.builder()
                .recoveryUpdateReference(ref)
                .incidentId(req.getIncidentId())
                .incidentReference(req.getIncidentReference())
                .recoveryStage(req.getRecoveryStage())
                .summary(req.getSummary())
                .mitigationsConfirmed(req.getMitigationsConfirmed())
                .remainingKnownIssues(req.getRemainingKnownIssues())
                .verificationStatus(req.getVerificationStatus() != null ? req.getVerificationStatus() : "NOT_STARTED")
                .verificationDetails(req.getVerificationDetails())
                .estimatedResolutionTime(req.getEstimatedResolutionTime())
                .isEstimateExplicitlyUnknown(explicitlyUnknown)
                .uncertaintyNotes(req.getUncertaintyNotes())
                .visibility(req.getVisibility() != null ? req.getVisibility() : "INTERNAL_ONLY")
                .status("DRAFT")
                .authorUserId(actorId)
                .authorName(actorName)
                .version(0L)
                .build();

        IncidentRecoveryUpdateEntity saved = recoveryUpdateRepository.save(entity);

        // Audit log
        IncidentPublicationAuditRecordEntity audit = IncidentPublicationAuditRecordEntity.builder()
                .incidentId(saved.getIncidentId())
                .recoveryUpdateId(saved.getId())
                .actionType("RECOVERY_STAGE_UPDATED")
                .description("Recovery update " + ref + " created in stage " + saved.getRecoveryStage() + " by " + actorName)
                .previousState(null)
                .newState("DRAFT")
                .actorUserId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        auditRecordRepository.save(audit);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentRecoveryUpdateResponse getRecoveryUpdateById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view recovery updates");
        }
        IncidentRecoveryUpdateEntity entity = recoveryUpdateRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Recovery update not found with id " + id));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentRecoveryUpdateResponse> getRecoveryUpdatesByIncidentId(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view recovery updates");
        }
        return recoveryUpdateRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IncidentRecoveryUpdateResponse> searchRecoveryUpdates(
            Long incidentId, String stage, String status, String visibility, Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view recovery updates");
        }
        Page<IncidentRecoveryUpdateEntity> page = recoveryUpdateRepository.searchRecoveryUpdates(
                incidentId, stage, status, visibility, pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional
    public IncidentRecoveryUpdateResponse updateRecoveryUpdate(Long id, UpdateRecoveryUpdateRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageRecoveryUpdates(principal)) {
            throw new AccessDeniedException("User is not authorized to update recovery updates");
        }

        IncidentRecoveryUpdateEntity entity = recoveryUpdateRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Recovery update not found with id " + id));

        if (req.getRecoveryStage() != null) entity.setRecoveryStage(req.getRecoveryStage());
        if (req.getSummary() != null) entity.setSummary(req.getSummary());
        if (req.getMitigationsConfirmed() != null) entity.setMitigationsConfirmed(req.getMitigationsConfirmed());
        if (req.getRemainingKnownIssues() != null) entity.setRemainingKnownIssues(req.getRemainingKnownIssues());
        if (req.getVerificationStatus() != null) entity.setVerificationStatus(req.getVerificationStatus());
        if (req.getVerificationDetails() != null) entity.setVerificationDetails(req.getVerificationDetails());
        if (req.getEstimatedResolutionTime() != null) {
            entity.setEstimatedResolutionTime(req.getEstimatedResolutionTime());
            entity.setIsEstimateExplicitlyUnknown(false);
        }
        if (req.getEstimateExplicitlyUnknown() != null) {
            entity.setIsEstimateExplicitlyUnknown(req.getEstimateExplicitlyUnknown());
        }
        if (req.getUncertaintyNotes() != null) entity.setUncertaintyNotes(req.getUncertaintyNotes());
        if (req.getVisibility() != null) entity.setVisibility(req.getVisibility());

        IncidentRecoveryUpdateEntity saved = recoveryUpdateRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentRecoveryUpdateResponse publishRecoveryUpdate(Long id, PublishRecoveryUpdateRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canPublishIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to publish recovery updates");
        }

        IncidentRecoveryUpdateEntity entity = recoveryUpdateRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Recovery update not found with id " + id));

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String prevStatus = entity.getStatus();
        entity.setStatus("PUBLISHED");
        entity.setPublishedAt(LocalDateTime.now());
        entity.setPublishedByUserId(actorId);
        entity.setPublishedByName(actorName);
        if (req != null && req.getVisibility() != null) {
            entity.setVisibility(req.getVisibility());
        }

        IncidentRecoveryUpdateEntity saved = recoveryUpdateRepository.save(entity);

        IncidentPublicationAuditRecordEntity audit = IncidentPublicationAuditRecordEntity.builder()
                .incidentId(saved.getIncidentId())
                .recoveryUpdateId(saved.getId())
                .actionType("RECOVERY_STAGE_PUBLISHED")
                .description("Recovery update " + saved.getRecoveryUpdateReference() + " published to audience " + saved.getVisibility() + " by " + actorName)
                .previousState(prevStatus)
                .newState("PUBLISHED")
                .actorUserId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        auditRecordRepository.save(audit);

        return mapToResponse(saved);
    }

    private IncidentRecoveryUpdateResponse mapToResponse(IncidentRecoveryUpdateEntity e) {
        return IncidentRecoveryUpdateResponse.builder()
                .id(e.getId())
                .recoveryUpdateReference(e.getRecoveryUpdateReference())
                .incidentId(e.getIncidentId())
                .incidentReference(e.getIncidentReference())
                .recoveryStage(e.getRecoveryStage())
                .summary(e.getSummary())
                .mitigationsConfirmed(e.getMitigationsConfirmed())
                .remainingKnownIssues(e.getRemainingKnownIssues())
                .verificationStatus(e.getVerificationStatus())
                .verificationDetails(e.getVerificationDetails())
                .estimatedResolutionTime(e.getEstimatedResolutionTime())
                .isEstimateExplicitlyUnknown(e.getIsEstimateExplicitlyUnknown())
                .uncertaintyNotes(e.getUncertaintyNotes())
                .visibility(e.getVisibility())
                .status(e.getStatus())
                .authorUserId(e.getAuthorUserId())
                .authorName(e.getAuthorName())
                .publishedAt(e.getPublishedAt())
                .publishedByUserId(e.getPublishedByUserId())
                .publishedByName(e.getPublishedByName())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private String generateRecoveryReference() {
        int year = Year.now().getValue();
        int randomPart = 1000 + new Random().nextInt(9000);
        return String.format("REC-%d-%04d", year, randomPart);
    }

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        if (principal == null) return "System";
        String name = ((principal.getFirstName() != null ? principal.getFirstName() : "") + " " +
                (principal.getLastName() != null ? principal.getLastName() : "")).trim();
        return name.isEmpty() ? principal.getUsername() : name;
    }

    private String getActorRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_SUPPORT_AGENT";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}

