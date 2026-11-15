package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticEvidenceEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticEvidenceRepository;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionReportEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffClarificationEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffEntity;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionReportRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportEngineeringHandoffClarificationRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportEngineeringHandoffRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class EngineeringHandoffServiceImpl implements EngineeringHandoffService {

    private final SupportEngineeringHandoffRepository handoffRepository;
    private final SupportEngineeringHandoffClarificationRepository clarificationRepository;
    private final SupportBugReproductionReportRepository reportRepository;
    private final SupportDiagnosticEvidenceRepository evidenceRepository;
    private final SupportDiagnosticCaseActivityRepository activityRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public EngineeringHandoffDto createEngineeringHandoff(CreateEngineeringHandoffRequest request, UserPrincipal principal) {
        log.info("Creating engineering handoff for case: {}, report: {}", request.getCaseId(), request.getReportId());

        String sanitizedTitle = secretSanitizer.sanitize(request.getTitle());
        String sanitizedSummary = secretSanitizer.sanitize(request.getProblemSummary());
        String sanitizedImpact = secretSanitizer.sanitize(request.getUserBusinessImpact());
        String sanitizedObserved = secretSanitizer.sanitize(request.getObservedBehavior());
        String sanitizedExpected = secretSanitizer.sanitize(request.getExpectedBehavior());
        String sanitizedInstructions = secretSanitizer.sanitize(request.getReproductionInstructions());

        String handoffId = "ENG-HO-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        String creatorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String creatorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        SupportEngineeringHandoffEntity entity = SupportEngineeringHandoffEntity.builder()
                .handoffId(handoffId)
                .caseId(request.getCaseId())
                .reportId(request.getReportId())
                .title(sanitizedTitle)
                .problemSummary(sanitizedSummary)
                .userBusinessImpact(sanitizedImpact)
                .observedBehavior(sanitizedObserved)
                .expectedBehavior(sanitizedExpected)
                .reproductionStatus(request.getReproductionStatus() != null ? request.getReproductionStatus() : "NOT_ATTEMPTED")
                .reproductionInstructions(sanitizedInstructions)
                .appVersion(request.getAppVersion())
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "PRODUCTION")
                .suspectedComponent(request.getSuspectedComponent())
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .priority(request.getPriority() != null ? request.getPriority() : "P3")
                .targetEngineeringTeam(request.getTargetEngineeringTeam())
                .targetAssigneeId(request.getTargetAssigneeId())
                .targetAssigneeName(request.getTargetAssigneeName())
                .creatorId(creatorId)
                .creatorName(creatorName)
                .status("DRAFT")
                .readinessScore(0)
                .build();

        // Calculate initial readiness
        HandoffReadinessDto readiness = evaluateEntityReadiness(entity);
        entity.setReadinessScore(readiness.getScore());
        entity.setReadinessBlockers(String.join("; ", readiness.getBlockers()));

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        recordCaseActivity(request.getCaseId(), "ENGINEERING_HANDOFF_CREATED", creatorId, creatorName,
                null, handoffId, "Created engineering handoff: " + sanitizedTitle);

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EngineeringHandoffDto getEngineeringHandoffById(String handoffId) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngineeringHandoffDto> getEngineeringHandoffsForCase(String caseId) {
        List<SupportEngineeringHandoffEntity> list = handoffRepository.findByCaseIdOrderByCreatedAtDesc(caseId);
        return list.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EngineeringHandoffDto> getEngineeringHandoffsForReport(String reportId) {
        List<SupportEngineeringHandoffEntity> list = handoffRepository.findByReportIdOrderByCreatedAtDesc(reportId);
        return list.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional
    public EngineeringHandoffDto updateEngineeringHandoff(String handoffId, UpdateEngineeringHandoffRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            entity.setTitle(secretSanitizer.sanitize(request.getTitle()));
        }
        if (request.getProblemSummary() != null && !request.getProblemSummary().isBlank()) {
            entity.setProblemSummary(secretSanitizer.sanitize(request.getProblemSummary()));
        }
        if (request.getUserBusinessImpact() != null) {
            entity.setUserBusinessImpact(secretSanitizer.sanitize(request.getUserBusinessImpact()));
        }
        if (request.getObservedBehavior() != null) {
            entity.setObservedBehavior(secretSanitizer.sanitize(request.getObservedBehavior()));
        }
        if (request.getExpectedBehavior() != null) {
            entity.setExpectedBehavior(secretSanitizer.sanitize(request.getExpectedBehavior()));
        }
        if (request.getReproductionStatus() != null) {
            entity.setReproductionStatus(request.getReproductionStatus());
        }
        if (request.getReproductionInstructions() != null) {
            entity.setReproductionInstructions(secretSanitizer.sanitize(request.getReproductionInstructions()));
        }
        if (request.getAppVersion() != null) {
            entity.setAppVersion(request.getAppVersion());
        }
        if (request.getEnvironment() != null) {
            entity.setEnvironment(request.getEnvironment());
        }
        if (request.getSuspectedComponent() != null) {
            entity.setSuspectedComponent(request.getSuspectedComponent());
        }
        if (request.getSeverity() != null) {
            entity.setSeverity(request.getSeverity());
        }
        if (request.getPriority() != null) {
            entity.setPriority(request.getPriority());
        }
        if (request.getTargetEngineeringTeam() != null) {
            entity.setTargetEngineeringTeam(request.getTargetEngineeringTeam());
        }
        if (request.getTargetAssigneeId() != null) {
            entity.setTargetAssigneeId(request.getTargetAssigneeId());
        }
        if (request.getTargetAssigneeName() != null) {
            entity.setTargetAssigneeName(request.getTargetAssigneeName());
        }

        HandoffReadinessDto readiness = evaluateEntityReadiness(entity);
        entity.setReadinessScore(readiness.getScore());
        entity.setReadinessBlockers(String.join("; ", readiness.getBlockers()));

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public HandoffReadinessDto evaluateReadiness(String handoffId) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));
        return evaluateEntityReadiness(entity);
    }

    @Override
    @Transactional
    public EngineeringHandoffDto submitHandoff(String handoffId, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        HandoffReadinessDto readiness = evaluateEntityReadiness(entity);
        if (!Boolean.TRUE.equals(readiness.getIsReady())) {
            throw new IllegalStateException("Handoff readiness requirement not met (score: " +
                    readiness.getScore() + "/100). Blockers: " + String.join(", ", readiness.getBlockers()));
        }

        entity.setStatus("SUBMITTED");
        entity.setSubmittedAt(LocalDateTime.now());
        entity.setReadinessScore(readiness.getScore());
        entity.setReadinessBlockers(String.join("; ", readiness.getBlockers()));

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        recordCaseActivity(entity.getCaseId(), "ENGINEERING_HANDOFF_SUBMITTED", actorId, actorName,
                "DRAFT", "SUBMITTED", "Submitted engineering handoff with score " + readiness.getScore());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public EngineeringHandoffDto acceptHandoff(String handoffId, String targetAssigneeId, String targetAssigneeName, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        String prevStatus = entity.getStatus();
        entity.setStatus("ACCEPTED");
        entity.setAcceptedAt(LocalDateTime.now());

        if (targetAssigneeId != null) {
            entity.setTargetAssigneeId(targetAssigneeId);
        }
        if (targetAssigneeName != null) {
            entity.setTargetAssigneeName(targetAssigneeName);
        }

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "engineer";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Engineer";

        recordCaseActivity(entity.getCaseId(), "ENGINEERING_HANDOFF_ACCEPTED", actorId, actorName,
                prevStatus, "ACCEPTED", "Accepted engineering handoff: " + handoffId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public EngineeringHandoffDto rejectHandoff(String handoffId, RejectHandoffRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        String prevStatus = entity.getStatus();
        entity.setStatus("REJECTED");
        entity.setRejectionReason(secretSanitizer.sanitize(request.getRejectionReason()));

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "engineer";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Engineer";

        recordCaseActivity(entity.getCaseId(), "ENGINEERING_HANDOFF_REJECTED", actorId, actorName,
                prevStatus, "REJECTED", "Rejected engineering handoff. Reason: " + entity.getRejectionReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HandoffClarificationDto requestClarification(String handoffId, RequestClarificationRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffEntity handoff = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        String clarificationId = "CLARIF-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        String requesterId = principal != null && principal.getUsername() != null ? principal.getUsername() : "engineer";
        String requesterName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Engineer";

        SupportEngineeringHandoffClarificationEntity clarification = SupportEngineeringHandoffClarificationEntity.builder()
                .clarificationId(clarificationId)
                .handoffId(handoffId)
                .question(secretSanitizer.sanitize(request.getQuestion()))
                .requestedById(requesterId)
                .requestedByName(requesterName)
                .status("PENDING")
                .build();

        SupportEngineeringHandoffClarificationEntity saved = clarificationRepository.save(clarification);

        handoff.setStatus("AWAITING_CLARIFICATION");
        handoffRepository.save(handoff);

        recordCaseActivity(handoff.getCaseId(), "HANDOFF_CLARIFICATION_REQUESTED", requesterId, requesterName,
                null, clarificationId, "Clarification requested: " + clarification.getQuestion());

        return mapClarificationToDto(saved);
    }

    @Override
    @Transactional
    public HandoffClarificationDto respondToClarification(String clarificationId, RespondClarificationRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffClarificationEntity clarification = clarificationRepository.findByClarificationId(clarificationId)
                .orElseThrow(() -> new IllegalArgumentException("Clarification not found: " + clarificationId));

        String responderId = principal != null && principal.getUsername() != null ? principal.getUsername() : "support";
        String responderName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Support Agent";

        clarification.setResponse(secretSanitizer.sanitize(request.getResponse()));
        clarification.setRespondedById(responderId);
        clarification.setRespondedByName(responderName);
        clarification.setRespondedAt(LocalDateTime.now());
        clarification.setAttachedEvidenceId(request.getAttachedEvidenceId());
        clarification.setStatus("ANSWERED");

        SupportEngineeringHandoffClarificationEntity saved = clarificationRepository.save(clarification);

        // Check if all clarifications for this handoff are answered
        long pendingCount = clarificationRepository.countByHandoffIdAndStatus(clarification.getHandoffId(), "PENDING");
        handoffRepository.findByHandoffId(clarification.getHandoffId()).ifPresent(handoff -> {
            if (pendingCount == 0) {
                handoff.setStatus("CLARIFICATION_PROVIDED");
                handoffRepository.save(handoff);
            }
            recordCaseActivity(handoff.getCaseId(), "HANDOFF_CLARIFICATION_ANSWERED", responderId, responderName,
                    null, clarificationId, "Answered clarification: " + clarificationId);
        });

        return mapClarificationToDto(saved);
    }

    @Override
    @Transactional
    public EngineeringHandoffDto respondFromEngineering(String handoffId, EngineeringResponseRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        entity.setEngineeringResponseNotes(secretSanitizer.sanitize(request.getEngineeringResponseNotes()));
        if (request.getResolutionReference() != null) {
            entity.setResolutionReference(request.getResolutionReference());
        }
        if (request.getStatus() != null) {
            entity.setStatus(request.getStatus());
        }

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "engineer";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Engineer";

        recordCaseActivity(entity.getCaseId(), "ENGINEERING_HANDOFF_RESPONSE", actorId, actorName,
                null, entity.getStatus(), "Engineering notes recorded for: " + handoffId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public EngineeringHandoffDto completeHandoff(String handoffId, CompleteHandoffRequest request, UserPrincipal principal) {
        SupportEngineeringHandoffEntity entity = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new IllegalArgumentException("Engineering handoff not found: " + handoffId));

        String prevStatus = entity.getStatus();
        entity.setStatus("RESOLVED");
        entity.setCompletedAt(LocalDateTime.now());
        entity.setResolutionReference(request.getResolutionReference());
        if (request.getEngineeringResponseNotes() != null) {
            entity.setEngineeringResponseNotes(secretSanitizer.sanitize(request.getEngineeringResponseNotes()));
        }

        SupportEngineeringHandoffEntity saved = handoffRepository.save(entity);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "engineer";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Engineer";

        recordCaseActivity(entity.getCaseId(), "ENGINEERING_HANDOFF_COMPLETED", actorId, actorName,
                prevStatus, "RESOLVED", "Completed engineering handoff. Reference: " + request.getResolutionReference());

        return mapToDto(saved);
    }

    private HandoffReadinessDto evaluateEntityReadiness(SupportEngineeringHandoffEntity entity) {
        int score = 0;
        List<String> passingChecks = new ArrayList<>();
        List<String> blockers = new ArrayList<>();

        // 1. Problem summary (20 pts)
        if (entity.getProblemSummary() != null && !entity.getProblemSummary().trim().isEmpty()) {
            score += 20;
            passingChecks.add("Problem summary provided (+20)");
        } else {
            blockers.add("Problem summary is required");
        }

        // 2. Expected and observed behavior (20 pts)
        if (entity.getObservedBehavior() != null && !entity.getObservedBehavior().trim().isEmpty() &&
                entity.getExpectedBehavior() != null && !entity.getExpectedBehavior().trim().isEmpty()) {
            score += 20;
            passingChecks.add("Expected and observed behavior documented (+20)");
        } else {
            blockers.add("Both observed and expected behavior must be defined");
        }

        // 3. Reproduction instructions or verified report (20 pts)
        boolean hasInstructions = entity.getReproductionInstructions() != null && !entity.getReproductionInstructions().trim().isEmpty();
        boolean hasLinkedReport = false;
        if (entity.getReportId() != null && !entity.getReportId().isBlank()) {
            Optional<SupportBugReproductionReportEntity> rep = reportRepository.findByReportId(entity.getReportId());
            hasLinkedReport = rep.isPresent() && "VERIFIED".equalsIgnoreCase(rep.get().getStatus());
        }
        if (hasInstructions || hasLinkedReport) {
            score += 20;
            passingChecks.add("Reproduction instructions or verified report attached (+20)");
        } else {
            blockers.add("Reproduction instructions or a verified reproduction report is required");
        }

        // 4. Evidence attached (15 pts)
        long evidenceCount = evidenceRepository.countByCaseId(entity.getCaseId());
        if (entity.getReportId() != null && !entity.getReportId().isBlank()) {
            evidenceCount += evidenceRepository.countByReportId(entity.getReportId());
        }
        if (evidenceCount > 0) {
            score += 15;
            passingChecks.add("Diagnostic evidence attached (" + evidenceCount + " found) (+15)");
        } else {
            blockers.add("At least one diagnostic evidence item must be attached");
        }

        // 5. Target engineering team designated (15 pts)
        if (entity.getTargetEngineeringTeam() != null && !entity.getTargetEngineeringTeam().trim().isEmpty()) {
            score += 15;
            passingChecks.add("Target engineering team assigned: " + entity.getTargetEngineeringTeam() + " (+15)");
        } else {
            blockers.add("Target engineering team must be specified");
        }

        // 6. Environment & app version (10 pts)
        if (entity.getEnvironment() != null && !entity.getEnvironment().trim().isEmpty() &&
                entity.getAppVersion() != null && !entity.getAppVersion().trim().isEmpty()) {
            score += 10;
            passingChecks.add("Environment and app version specified (+10)");
        } else {
            blockers.add("Environment and application version should be specified");
        }

        boolean isReady = score >= 70 && blockers.isEmpty();
        String recommendation = isReady ?
                "Ready for engineering handoff submission." :
                "Address readiness blockers before submission (minimum score 70 required, current: " + score + ").";

        return HandoffReadinessDto.builder()
                .score(score)
                .isReady(isReady)
                .blockers(blockers)
                .passingChecks(passingChecks)
                .recommendation(recommendation)
                .build();
    }

    private void recordCaseActivity(String caseId, String type, String actorId, String actorName,
                                    String prevVal, String newVal, String details) {
        if (caseId == null || caseId.isBlank()) return;
        try {
            SupportDiagnosticCaseActivityEntity activity = SupportDiagnosticCaseActivityEntity.builder()
                    .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .caseId(caseId)
                    .activityType(type)
                    .actorId(actorId)
                    .actorName(actorName)
                    .previousValue(prevVal)
                    .newValue(newVal)
                    .details(details)
                    .build();
            activityRepository.save(activity);
        } catch (Exception e) {
            log.warn("Failed to record case activity for case {}: {}", caseId, e.getMessage());
        }
    }

    private EngineeringHandoffDto mapToDto(SupportEngineeringHandoffEntity entity) {
        List<HandoffClarificationDto> clarifications = clarificationRepository.findByHandoffIdOrderByRequestedAtAsc(entity.getHandoffId())
                .stream().map(this::mapClarificationToDto).toList();

        List<EvidenceDetailDto> evidenceList = new ArrayList<>();
        if (entity.getReportId() != null && !entity.getReportId().isBlank()) {
            evidenceList = evidenceRepository.findByReportIdOrderByCreatedAtDesc(entity.getReportId())
                    .stream().map(this::mapEvidenceToDto).toList();
        }

        return EngineeringHandoffDto.builder()
                .handoffId(entity.getHandoffId())
                .caseId(entity.getCaseId())
                .reportId(entity.getReportId())
                .title(entity.getTitle())
                .problemSummary(entity.getProblemSummary())
                .userBusinessImpact(entity.getUserBusinessImpact())
                .observedBehavior(entity.getObservedBehavior())
                .expectedBehavior(entity.getExpectedBehavior())
                .reproductionStatus(entity.getReproductionStatus())
                .reproductionInstructions(entity.getReproductionInstructions())
                .appVersion(entity.getAppVersion())
                .environment(entity.getEnvironment())
                .suspectedComponent(entity.getSuspectedComponent())
                .severity(entity.getSeverity())
                .priority(entity.getPriority())
                .targetEngineeringTeam(entity.getTargetEngineeringTeam())
                .targetAssigneeId(entity.getTargetAssigneeId())
                .targetAssigneeName(entity.getTargetAssigneeName())
                .creatorId(entity.getCreatorId())
                .creatorName(entity.getCreatorName())
                .status(entity.getStatus())
                .readinessScore(entity.getReadinessScore())
                .readinessBlockers(entity.getReadinessBlockers())
                .resolutionReference(entity.getResolutionReference())
                .engineeringResponseNotes(entity.getEngineeringResponseNotes())
                .rejectionReason(entity.getRejectionReason())
                .submittedAt(entity.getSubmittedAt())
                .acceptedAt(entity.getAcceptedAt())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .clarifications(clarifications)
                .evidenceList(evidenceList)
                .build();
    }

    private HandoffClarificationDto mapClarificationToDto(SupportEngineeringHandoffClarificationEntity c) {
        return HandoffClarificationDto.builder()
                .clarificationId(c.getClarificationId())
                .handoffId(c.getHandoffId())
                .question(c.getQuestion())
                .requestedById(c.getRequestedById())
                .requestedByName(c.getRequestedByName())
                .requestedAt(c.getRequestedAt())
                .response(c.getResponse())
                .respondedById(c.getRespondedById())
                .respondedByName(c.getRespondedByName())
                .respondedAt(c.getRespondedAt())
                .attachedEvidenceId(c.getAttachedEvidenceId())
                .status(c.getStatus())
                .build();
    }

    private EvidenceDetailDto mapEvidenceToDto(SupportDiagnosticEvidenceEntity e) {
        return EvidenceDetailDto.builder()
                .evidenceId(e.getEvidenceId())
                .caseId(e.getCaseId())
                .reportId(e.getReportId())
                .evidenceType(e.getEvidenceType())
                .title(e.getTitle())
                .description(e.getDescription())
                .contentPayload(e.getContentPayload())
                .attachmentId(e.getAttachmentId())
                .fileName(e.getFileName())
                .fileSize(e.getFileSize())
                .mediaType(e.getMediaType())
                .checksum(e.getChecksum())
                .storagePath(e.getStoragePath())
                .visibility(e.getVisibility())
                .isSensitive(e.getIsSensitive())
                .sanitizationStatus(e.getSanitizationStatus())
                .verificationStatus(e.getVerificationStatus())
                .lifecycleStatus(e.getLifecycleStatus())
                .reviewedBy(e.getReviewedBy())
                .reviewedAt(e.getReviewedAt())
                .authorId(e.getAuthorId())
                .authorName(e.getAuthorName())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .version(e.getVersion())
                .build();
    }
}
