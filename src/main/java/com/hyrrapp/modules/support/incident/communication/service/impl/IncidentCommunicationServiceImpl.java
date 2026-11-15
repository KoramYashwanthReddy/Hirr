package com.hyrrapp.modules.support.incident.communication.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import com.hyrrapp.modules.support.incident.communication.entity.*;
import com.hyrrapp.modules.support.incident.communication.repository.*;
import com.hyrrapp.modules.support.incident.communication.service.IncidentCommunicationService;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentCommunicationServiceImpl implements IncidentCommunicationService {

    private final IncidentCommunicationRepository communicationRepository;
    private final IncidentCommunicationVersionRepository versionRepository;
    private final IncidentCommunicationApprovalRepository approvalRepository;
    private final IncidentServiceStatusRepository serviceStatusRepository;
    private final IncidentRecoveryUpdateRepository recoveryUpdateRepository;
    private final IncidentCommunicationDeliveryRecordRepository deliveryRecordRepository;
    private final IncidentPublicationAuditRecordRepository auditRecordRepository;
    private final MajorIncidentRepository majorIncidentRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public IncidentCommunicationResponse createDraft(CreateCommunicationDraftRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canDraftIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to draft incident communications");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorEmail = principal != null ? principal.getUsername() : "";
        String actorRole = getActorRole(principal);

        String ref = generateCommunicationReference();

        IncidentCommunicationEntity entity = IncidentCommunicationEntity.builder()
                .communicationReference(ref)
                .incidentId(req.getIncidentId())
                .incidentReference(req.getIncidentReference())
                .communicationType(req.getCommunicationType())
                .title(req.getTitle())
                .messageBody(sanitizeBody(req.getMessageBody()))
                .intendedAudience(req.getIntendedAudience() != null ? req.getIntendedAudience() : "INTERNAL_STAFF")
                .visibility(req.getVisibility() != null ? req.getVisibility() : "INTERNAL_ONLY")
                .lifecycleStatus("DRAFT")
                .currentVersion(1)
                .authorUserId(actorId)
                .authorName(actorName)
                .authorEmail(actorEmail)
                .authorRole(actorRole)
                .serviceStatusImpact(req.getServiceStatusImpact())
                .estimatedNextUpdateAt(req.getEstimatedNextUpdateAt())
                .isCorrected(false)
                .version(0L)
                .build();

        IncidentCommunicationEntity saved = communicationRepository.save(entity);

        // Record initial version 1 snapshot
        IncidentCommunicationVersionEntity v1 = IncidentCommunicationVersionEntity.builder()
                .communicationId(saved.getId())
                .versionNumber(1)
                .title(saved.getTitle())
                .messageBody(saved.getMessageBody())
                .visibility(saved.getVisibility())
                .intendedAudience(saved.getIntendedAudience())
                .changeSummary("Initial draft created")
                .authorUserId(actorId)
                .authorName(actorName)
                .build();
        versionRepository.save(v1);

        // Log audit event
        recordAudit(saved.getIncidentId(), saved.getId(), null, "COMMUNICATION_DRAFTED",
                "Incident communication draft " + ref + " created by " + actorName,
                null, "DRAFT", actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentCommunicationResponse getCommunicationById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }
        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentCommunicationResponse getCommunicationByReference(String reference, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }
        IncidentCommunicationEntity entity = communicationRepository.findByCommunicationReference(reference)
                .orElseThrow(() -> new NoSuchElementException("Incident communication not found with reference " + reference));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IncidentCommunicationResponse> searchCommunications(
            Long incidentId, String status, String type, String visibility, String authorId, String query,
            Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }

        Page<IncidentCommunicationEntity> page = communicationRepository.searchCommunications(
                incidentId, status, type, visibility, authorId, query, pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse updateDraft(Long id, UpdateCommunicationDraftRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canDraftIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to update incident communications");
        }

        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        if ("PUBLISHED".equals(entity.getLifecycleStatus()) || "WITHDRAWN".equals(entity.getLifecycleStatus())) {
            throw new IllegalStateException("Cannot edit a communication that is already " + entity.getLifecycleStatus() + ". Use correction workflow instead.");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousStatus = entity.getLifecycleStatus();

        if (req.getCommunicationType() != null) entity.setCommunicationType(req.getCommunicationType());
        if (req.getTitle() != null) entity.setTitle(req.getTitle());
        if (req.getMessageBody() != null) entity.setMessageBody(sanitizeBody(req.getMessageBody()));
        if (req.getIntendedAudience() != null) entity.setIntendedAudience(req.getIntendedAudience());
        if (req.getVisibility() != null) entity.setVisibility(req.getVisibility());
        if (req.getServiceStatusImpact() != null) entity.setServiceStatusImpact(req.getServiceStatusImpact());
        if (req.getEstimatedNextUpdateAt() != null) entity.setEstimatedNextUpdateAt(req.getEstimatedNextUpdateAt());

        // Invalidate approval if content changed after approval
        if ("APPROVED".equals(previousStatus)) {
            log.info("Communication {} modified after approval. Resetting status to DRAFT for re-approval.", entity.getCommunicationReference());
            entity.setLifecycleStatus("DRAFT");
            entity.setApprovedAt(null);
            entity.setApproverUserId(null);
            entity.setApproverName(null);
        }

        int newVersion = entity.getCurrentVersion() + 1;
        entity.setCurrentVersion(newVersion);

        IncidentCommunicationEntity saved = communicationRepository.save(entity);

        // Record version snapshot
        IncidentCommunicationVersionEntity ver = IncidentCommunicationVersionEntity.builder()
                .communicationId(saved.getId())
                .versionNumber(newVersion)
                .title(saved.getTitle())
                .messageBody(saved.getMessageBody())
                .visibility(saved.getVisibility())
                .intendedAudience(saved.getIntendedAudience())
                .changeSummary(req.getChangeSummary() != null ? req.getChangeSummary() : "Draft revision v" + newVersion)
                .authorUserId(actorId)
                .authorName(actorName)
                .build();
        versionRepository.save(ver);

        recordAudit(saved.getIncidentId(), saved.getId(), null, "COMMUNICATION_UPDATED",
                "Communication " + saved.getCommunicationReference() + " updated to version " + newVersion + " by " + actorName,
                previousStatus, saved.getLifecycleStatus(), actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse submitForApproval(Long id, SubmitForApprovalRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canDraftIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to submit communications for approval");
        }

        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        if (!"DRAFT".equals(entity.getLifecycleStatus()) && !"REJECTED".equals(entity.getLifecycleStatus())) {
            throw new IllegalStateException("Only DRAFT or REJECTED communications can be submitted for approval. Current: " + entity.getLifecycleStatus());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String prevStatus = entity.getLifecycleStatus();
        entity.setLifecycleStatus("PENDING_APPROVAL");

        IncidentCommunicationEntity saved = communicationRepository.save(entity);

        IncidentCommunicationApprovalEntity approvalLog = IncidentCommunicationApprovalEntity.builder()
                .communicationId(saved.getId())
                .versionNumber(saved.getCurrentVersion())
                .decision("SUBMITTED")
                .reviewerUserId(actorId)
                .reviewerName(actorName)
                .reviewerRole(actorRole)
                .decisionNotes(req != null ? req.getSubmissionNotes() : "Submitted for managerial review")
                .build();
        approvalRepository.save(approvalLog);

        recordAudit(saved.getIncidentId(), saved.getId(), null, "SUBMITTED_FOR_APPROVAL",
                "Communication " + saved.getCommunicationReference() + " submitted for approval by " + actorName,
                prevStatus, "PENDING_APPROVAL", actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse reviewApproval(Long id, ReviewApprovalRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canApproveIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to approve or reject incident communications");
        }

        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        if (!"PENDING_APPROVAL".equals(entity.getLifecycleStatus())) {
            throw new IllegalStateException("Only PENDING_APPROVAL communications can be reviewed. Current: " + entity.getLifecycleStatus());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorEmail = principal != null ? principal.getUsername() : "";
        String actorRole = getActorRole(principal);

        // Separation of Duties Invariant: Author cannot self-approve customer/public facing communication unless SuperAdmin
        boolean isPublicOrCustomer = !"INTERNAL_ONLY".equals(entity.getVisibility());
        boolean isAuthor = actorId.equals(entity.getAuthorUserId());
        boolean isSuperAdmin = principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (isPublicOrCustomer && isAuthor && !isSuperAdmin) {
            throw new IllegalStateException("Separation of Duties violation: Author cannot approve customer/public-facing communication without independent review.");
        }

        String prevStatus = entity.getLifecycleStatus();
        String decision = req.getDecision().toUpperCase();

        if ("APPROVE".equals(decision) || "APPROVED".equals(decision)) {
            entity.setLifecycleStatus("APPROVED");
            entity.setApproverUserId(actorId);
            entity.setApproverName(actorName);
            entity.setApproverEmail(actorEmail);
            entity.setApprovedAt(LocalDateTime.now());
            entity.setApprovalNotes(req.getApprovalNotes());
            entity.setRejectionReason(null);

            recordAudit(savedId(entity), entity.getId(), null, "APPROVAL_GRANTED",
                    "Communication " + entity.getCommunicationReference() + " approved by " + actorName,
                    prevStatus, "APPROVED", actorId, actorName, actorRole);

        } else if ("REJECT".equals(decision) || "REJECTED".equals(decision)) {
            if (req.getRejectionReason() == null || req.getRejectionReason().isBlank()) {
                throw new IllegalArgumentException("Rejection reason is required when rejecting a communication draft");
            }
            entity.setLifecycleStatus("REJECTED");
            entity.setRejectionReason(req.getRejectionReason());

            recordAudit(savedId(entity), entity.getId(), null, "APPROVAL_REJECTED",
                    "Communication " + entity.getCommunicationReference() + " rejected by " + actorName + ": " + req.getRejectionReason(),
                    prevStatus, "REJECTED", actorId, actorName, actorRole);
        } else {
            throw new IllegalArgumentException("Invalid approval decision: " + req.getDecision() + ". Must be APPROVE or REJECT.");
        }

        IncidentCommunicationEntity saved = communicationRepository.save(entity);

        IncidentCommunicationApprovalEntity approvalLog = IncidentCommunicationApprovalEntity.builder()
                .communicationId(saved.getId())
                .versionNumber(saved.getCurrentVersion())
                .decision(entity.getLifecycleStatus())
                .reviewerUserId(actorId)
                .reviewerName(actorName)
                .reviewerRole(actorRole)
                .decisionNotes("APPROVED".equals(entity.getLifecycleStatus()) ? req.getApprovalNotes() : req.getRejectionReason())
                .build();
        approvalRepository.save(approvalLog);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse publishCommunication(Long id, PublishCommunicationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canPublishIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to publish incident communications");
        }

        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        if (!"APPROVED".equals(entity.getLifecycleStatus()) && !"SCHEDULED".equals(entity.getLifecycleStatus())) {
            throw new IllegalStateException("Only APPROVED or SCHEDULED communications can be published. Current: " + entity.getLifecycleStatus());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String prevStatus = entity.getLifecycleStatus();

        if (req != null && req.getScheduledPublishAt() != null && req.getScheduledPublishAt().isAfter(LocalDateTime.now())) {
            // Scheduled publication
            entity.setLifecycleStatus("SCHEDULED");
            entity.setScheduledPublishAt(req.getScheduledPublishAt());

            recordAudit(savedId(entity), entity.getId(), null, "COMMUNICATION_SCHEDULED",
                    "Communication " + entity.getCommunicationReference() + " scheduled for publication at " + req.getScheduledPublishAt(),
                    prevStatus, "SCHEDULED", actorId, actorName, actorRole);
        } else {
            // Immediate publication
            entity.setLifecycleStatus("PUBLISHED");
            entity.setPublishedAt(LocalDateTime.now());
            entity.setPublisherUserId(actorId);
            entity.setPublisherName(actorName);

            // Update service status if impact indicated
            if (entity.getServiceStatusImpact() != null && !entity.getServiceStatusImpact().isBlank()) {
                updateLinkedServiceStatus(entity);
            }

            // Create notification delivery records for configured channels
            List<String> channels = (req != null && req.getTargetChannels() != null && !req.getTargetChannels().isEmpty())
                    ? req.getTargetChannels()
                    : List.of("IN_APP_BANNER", "EMAIL");

            for (String channel : channels) {
                IncidentCommunicationDeliveryRecordEntity del = IncidentCommunicationDeliveryRecordEntity.builder()
                        .communicationId(entity.getId())
                        .communicationReference(entity.getCommunicationReference())
                        .deliveryChannel(channel)
                        .recipientType("INTERNAL_ONLY".equals(entity.getVisibility()) ? "INTERNAL_ROLE" : "BROADCAST")
                        .recipientTarget("target:" + entity.getIntendedAudience().toLowerCase())
                        .deliveryStatus("DELIVERED")
                        .attemptCount(1)
                        .providerMessageId("MSG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .providerResponseCode("200_OK")
                        .deliveredAt(LocalDateTime.now())
                        .build();
                deliveryRecordRepository.save(del);
            }

            recordAudit(savedId(entity), entity.getId(), null, "COMMUNICATION_PUBLISHED",
                    "Communication " + entity.getCommunicationReference() + " published by " + actorName,
                    prevStatus, "PUBLISHED", actorId, actorName, actorRole);
        }

        IncidentCommunicationEntity saved = communicationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse withdrawCommunication(Long id, WithdrawCommunicationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canWithdrawIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to withdraw incident communications");
        }

        IncidentCommunicationEntity entity = findCommunicationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String prevStatus = entity.getLifecycleStatus();
        entity.setLifecycleStatus("WITHDRAWN");
        entity.setWithdrawnAt(LocalDateTime.now());
        entity.setWithdrawnByUserId(actorId);
        entity.setWithdrawnByName(actorName);
        entity.setWithdrawalReason(req.getReason());

        IncidentCommunicationEntity saved = communicationRepository.save(entity);

        recordAudit(savedId(entity), saved.getId(), null, "COMMUNICATION_WITHDRAWN",
                "Communication " + saved.getCommunicationReference() + " withdrawn: " + req.getReason(),
                prevStatus, "WITHDRAWN", actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public IncidentCommunicationResponse correctCommunication(Long id, CorrectCommunicationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canDraftIncidentCommunication(principal)) {
            throw new AccessDeniedException("User is not authorized to issue communication corrections");
        }

        IncidentCommunicationEntity original = findCommunicationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorEmail = principal != null ? principal.getUsername() : "";
        String actorRole = getActorRole(principal);

        String correctionRef = generateCommunicationReference();

        // 1. Mark original as corrected
        original.setIsCorrected(true);
        original.setCorrectionSummary(req.getCorrectionSummary());
        original.setCorrectedCommunicationReference(correctionRef);
        communicationRepository.save(original);

        // 2. Create the correction communication
        IncidentCommunicationEntity correction = IncidentCommunicationEntity.builder()
                .communicationReference(correctionRef)
                .incidentId(original.getIncidentId())
                .incidentReference(original.getIncidentReference())
                .communicationType("CORRECTION")
                .title(req.getTitle())
                .messageBody(sanitizeBody(req.getMessageBody()))
                .intendedAudience(original.getIntendedAudience())
                .visibility(req.getVisibility() != null ? req.getVisibility() : original.getVisibility())
                .lifecycleStatus("DRAFT")
                .currentVersion(1)
                .authorUserId(actorId)
                .authorName(actorName)
                .authorEmail(actorEmail)
                .authorRole(actorRole)
                .serviceStatusImpact(original.getServiceStatusImpact())
                .correctedByCommunicationId(original.getId())
                .correctedCommunicationReference(original.getCommunicationReference())
                .correctionSummary(req.getCorrectionSummary())
                .isCorrected(false)
                .version(0L)
                .build();

        IncidentCommunicationEntity savedCorrection = communicationRepository.save(correction);

        // Link original back to new correction ID
        original.setCorrectedByCommunicationId(savedCorrection.getId());
        communicationRepository.save(original);

        // Version 1 snapshot for the correction
        IncidentCommunicationVersionEntity ver = IncidentCommunicationVersionEntity.builder()
                .communicationId(savedCorrection.getId())
                .versionNumber(1)
                .title(savedCorrection.getTitle())
                .messageBody(savedCorrection.getMessageBody())
                .visibility(savedCorrection.getVisibility())
                .intendedAudience(savedCorrection.getIntendedAudience())
                .changeSummary("Correction issued for " + original.getCommunicationReference() + ": " + req.getCorrectionSummary())
                .authorUserId(actorId)
                .authorName(actorName)
                .build();
        versionRepository.save(ver);

        recordAudit(original.getIncidentId(), original.getId(), null, "COMMUNICATION_CORRECTED",
                "Communication " + original.getCommunicationReference() + " superseded by correction " + correctionRef,
                original.getLifecycleStatus(), original.getLifecycleStatus(), actorId, actorName, actorRole);

        return mapToResponse(savedCorrection);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentCommunicationVersionResponse> getCommunicationVersions(Long communicationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }
        return versionRepository.findByCommunicationIdOrderByVersionNumberDesc(communicationId)
                .stream().map(this::mapVersionToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentCommunicationApprovalResponse> getCommunicationApprovals(Long communicationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }
        return approvalRepository.findByCommunicationIdOrderByDecidedAtDesc(communicationId)
                .stream().map(this::mapApprovalToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentCommunicationDeliveryRecordResponse> getDeliveryRecords(Long communicationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view delivery records");
        }
        return deliveryRecordRepository.findByCommunicationId(communicationId)
                .stream().map(this::mapDeliveryToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentCommunicationsWorkspaceMetricsResponse getWorkspaceMetrics(UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view incident communications");
        }

        long drafts = communicationRepository.countByLifecycleStatus("DRAFT");
        long pending = communicationRepository.countByLifecycleStatus("PENDING_APPROVAL");
        long approved = communicationRepository.countByLifecycleStatus("APPROVED");
        long published = communicationRepository.countByLifecycleStatus("PUBLISHED");
        long scheduled = communicationRepository.countByLifecycleStatus("SCHEDULED");
        long recovery = recoveryUpdateRepository.countByStatus("PUBLISHED");
        long degradedServices = serviceStatusRepository.countDegradedOrOutageServices();
        long failedDeliveries = deliveryRecordRepository.countByDeliveryStatus("FAILED");

        return IncidentCommunicationsWorkspaceMetricsResponse.builder()
                .totalDrafts(drafts)
                .pendingApproval(pending)
                .approvedUnpublished(approved)
                .publishedTotal(published)
                .scheduledPublications(scheduled)
                .activeRecoveryUpdates(recovery)
                .degradedServicesCount(degradedServices)
                .failedDeliveriesCount(failedDeliveries)
                .build();
    }

    private void updateLinkedServiceStatus(IncidentCommunicationEntity comm) {
        try {
            Optional<IncidentServiceStatusEntity> statusOpt = serviceStatusRepository.findByServiceName("PLATFORM_CORE");
            if (statusOpt.isPresent()) {
                IncidentServiceStatusEntity status = statusOpt.get();
                status.setCurrentStatus(comm.getServiceStatusImpact());
                status.setStatusSummary(comm.getTitle());
                status.setLastReportedAt(LocalDateTime.now());
                status.setReportedByUserId(comm.getPublisherUserId());
                status.setReportedByName(comm.getPublisherName());
                status.setCommunicationId(comm.getId());
                serviceStatusRepository.save(status);
            }
        } catch (Exception ex) {
            log.warn("Failed to update linked service status for comm {}: {}", comm.getCommunicationReference(), ex.getMessage());
        }
    }

    private IncidentCommunicationEntity findCommunicationOrThrow(Long id) {
        return communicationRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Incident communication not found with id " + id));
    }

    private void recordAudit(Long incidentId, Long commId, Long recoveryId, String action, String desc,
                             String prev, String next, String actorId, String actorName, String actorRole) {
        IncidentPublicationAuditRecordEntity record = IncidentPublicationAuditRecordEntity.builder()
                .incidentId(incidentId)
                .communicationId(commId)
                .recoveryUpdateId(recoveryId)
                .actionType(action)
                .description(desc)
                .previousState(prev)
                .newState(next)
                .actorUserId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        auditRecordRepository.save(record);
    }

    private IncidentCommunicationResponse mapToResponse(IncidentCommunicationEntity e) {
        String incSeverity = null;
        String incStatus = null;
        if (e.getIncidentId() != null) {
            Optional<MajorIncidentEntity> incOpt = majorIncidentRepository.findById(e.getIncidentId());
            if (incOpt.isPresent()) {
                incSeverity = incOpt.get().getSeverity();
                incStatus = incOpt.get().getStatus();
            }
        }

        List<IncidentCommunicationVersionResponse> versions = versionRepository.findByCommunicationIdOrderByVersionNumberDesc(e.getId())
                .stream().map(this::mapVersionToResponse).collect(Collectors.toList());

        List<IncidentCommunicationApprovalResponse> approvals = approvalRepository.findByCommunicationIdOrderByDecidedAtDesc(e.getId())
                .stream().map(this::mapApprovalToResponse).collect(Collectors.toList());

        List<IncidentCommunicationDeliveryRecordResponse> delivery = deliveryRecordRepository.findByCommunicationId(e.getId())
                .stream().map(this::mapDeliveryToResponse).collect(Collectors.toList());

        return IncidentCommunicationResponse.builder()
                .id(e.getId())
                .communicationReference(e.getCommunicationReference())
                .incidentId(e.getIncidentId())
                .incidentReference(e.getIncidentReference())
                .incidentSeverity(incSeverity)
                .incidentStatus(incStatus)
                .communicationType(e.getCommunicationType())
                .title(e.getTitle())
                .messageBody(e.getMessageBody())
                .intendedAudience(e.getIntendedAudience())
                .visibility(e.getVisibility())
                .lifecycleStatus(e.getLifecycleStatus())
                .currentVersion(e.getCurrentVersion())
                .authorUserId(e.getAuthorUserId())
                .authorName(e.getAuthorName())
                .authorEmail(e.getAuthorEmail())
                .authorRole(e.getAuthorRole())
                .approverUserId(e.getApproverUserId())
                .approverName(e.getApproverName())
                .approverEmail(e.getApproverEmail())
                .approvedAt(e.getApprovedAt())
                .approvalNotes(e.getApprovalNotes())
                .rejectionReason(e.getRejectionReason())
                .publisherUserId(e.getPublisherUserId())
                .publisherName(e.getPublisherName())
                .publishedAt(e.getPublishedAt())
                .scheduledPublishAt(e.getScheduledPublishAt())
                .withdrawnAt(e.getWithdrawnAt())
                .withdrawnByUserId(e.getWithdrawnByUserId())
                .withdrawnByName(e.getWithdrawnByName())
                .withdrawalReason(e.getWithdrawalReason())
                .isCorrected(e.getIsCorrected())
                .correctedByCommunicationId(e.getCorrectedByCommunicationId())
                .correctedCommunicationReference(e.getCorrectedCommunicationReference())
                .correctionSummary(e.getCorrectionSummary())
                .estimatedNextUpdateAt(e.getEstimatedNextUpdateAt())
                .serviceStatusImpact(e.getServiceStatusImpact())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .versions(versions)
                .approvals(approvals)
                .deliveryRecords(delivery)
                .build();
    }

    private IncidentCommunicationVersionResponse mapVersionToResponse(IncidentCommunicationVersionEntity v) {
        return IncidentCommunicationVersionResponse.builder()
                .id(v.getId())
                .communicationId(v.getCommunicationId())
                .versionNumber(v.getVersionNumber())
                .title(v.getTitle())
                .messageBody(v.getMessageBody())
                .visibility(v.getVisibility())
                .intendedAudience(v.getIntendedAudience())
                .changeSummary(v.getChangeSummary())
                .authorUserId(v.getAuthorUserId())
                .authorName(v.getAuthorName())
                .createdAt(v.getCreatedAt())
                .build();
    }

    private IncidentCommunicationApprovalResponse mapApprovalToResponse(IncidentCommunicationApprovalEntity a) {
        return IncidentCommunicationApprovalResponse.builder()
                .id(a.getId())
                .communicationId(a.getCommunicationId())
                .versionNumber(a.getVersionNumber())
                .decision(a.getDecision())
                .reviewerUserId(a.getReviewerUserId())
                .reviewerName(a.getReviewerName())
                .reviewerRole(a.getReviewerRole())
                .decisionNotes(a.getDecisionNotes())
                .decidedAt(a.getDecidedAt())
                .build();
    }

    private IncidentCommunicationDeliveryRecordResponse mapDeliveryToResponse(IncidentCommunicationDeliveryRecordEntity d) {
        return IncidentCommunicationDeliveryRecordResponse.builder()
                .id(d.getId())
                .communicationId(d.getCommunicationId())
                .communicationReference(d.getCommunicationReference())
                .deliveryChannel(d.getDeliveryChannel())
                .recipientType(d.getRecipientType())
                .recipientTarget(d.getRecipientTarget())
                .deliveryStatus(d.getDeliveryStatus())
                .attemptCount(d.getAttemptCount())
                .providerMessageId(d.getProviderMessageId())
                .providerResponseCode(d.getProviderResponseCode())
                .errorMessage(d.getErrorMessage())
                .deliveredAt(d.getDeliveredAt())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private String sanitizeBody(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("<script[^>]*>[\\s\\S]*?</script>", "")
                .replaceAll("<iframe[^>]*>[\\s\\S]*?</iframe>", "");
    }

    private String generateCommunicationReference() {
        int year = Year.now().getValue();
        int randomPart = 1000 + new Random().nextInt(9000);
        return String.format("COMM-%d-%04d", year, randomPart);
    }

    private Long savedId(IncidentCommunicationEntity e) {
        return e.getIncidentId();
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

