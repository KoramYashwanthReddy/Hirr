package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.VerificationDraftConflictException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
import com.hyrrapp.modules.company.service.WorkflowApplicabilityEvaluator;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationStateMachineServiceImpl implements VerificationStateMachineService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final VerificationWorkflowVersionRepository workflowVersionRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final VerificationWorkflowConfigService workflowConfigService;
    private final CompanyWorkflowEngineService workflowEngineService;
    private final VerificationAuditEventRepository auditEventRepository;
    private final VerificationReviewRepository reviewRepository;
    private final VerificationChangeRequestRepository changeRequestRepository;
    private final VerificationDocumentRepository documentRepository;
    private final ObjectMapper objectMapper;
    private final WorkflowApplicabilityEvaluator applicabilityEvaluator;
    private final NotificationService notificationService;
    private final com.hyrrapp.modules.company.service.CompanyVerificationNotificationService verificationNotificationService;
    private final com.hyrrapp.modules.company.service.CompanyVerificationStatusSynchronizationService synchronizationService;

    @Override
    @Transactional
    public ActiveWorkflowCaseDto getActiveWorkflowForCompany(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, true);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        return sanitizeCompanyCase(mapToActiveCaseDto(vCase));
    }

    @Override
    @Transactional
    public ActiveWorkflowCaseDto getActiveWorkflowForUser(String userEmail) {
        User user = getUserByEmail(userEmail);
        CompanyMember member = companyMemberRepository.findByUserId(user.getId()).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No company association found for user: " + userEmail));

        return getActiveWorkflowForCompany(member.getCompany().getId(), userEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public StageExecutionDto getStageDetails(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, true);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + companyId));

        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);
        List<VerificationStage> allStages = getStagesForCase(vCase);

        return sanitizeCompanyStage(mapToStageDto(stage, version, allStages));
    }

    @Override
    @Transactional
    public StageExecutionDto startStage(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, false);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);
        List<VerificationStage> allStages = getStagesForCase(vCase);

        ensureStageApplicable(stage);

        // Check prerequisites
        checkStagePrerequisites(stage, version, allStages);

        // Validate state transition
        VerificationStageStatus current = stage.getStatus();
        if (current == VerificationStageStatus.APPROVED || current == VerificationStageStatus.COMPLETED) {
            log.info("Stage {} is already completed for case {}", stageKey, vCase.getId());
            return sanitizeCompanyStage(mapToStageDto(stage, version, allStages));
        }

        if (current == VerificationStageStatus.SUBMITTED || current == VerificationStageStatus.UNDER_REVIEW) {
            throw new BadRequestException("Stage " + stageKey + " is already submitted and under review.");
        }
        if (current != VerificationStageStatus.LOCKED
                && current != VerificationStageStatus.NOT_STARTED
                && current != VerificationStageStatus.AVAILABLE
                && current != VerificationStageStatus.IN_PROGRESS) {
            throw new BadRequestException("This stage cannot be started in its current status.");
        }

        stage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage.setUpdatedAt(LocalDateTime.now());
        stageRepository.save(stage);

        vCase.setCurrentStage(stage.getStageType());
        caseRepository.save(vCase);

        logAuditEvent(vCase, user.getEmail(), "STAGE_STARTED", stageKey, "Started stage: " + stageKey);

        List<VerificationStage> updatedStages = getStagesForCase(vCase);
        return sanitizeCompanyStage(mapToStageDto(stage, version, updatedStages));
    }

    @Override
    @Transactional
    public StageExecutionDto saveStageData(Long companyId, String stageKey, String stageData, String userEmail) {
        return saveStageData(companyId, stageKey, stageData, null, userEmail);
    }

    @Override
    @Transactional
    public StageExecutionDto saveStageData(Long companyId, String stageKey, String stageData, Long expectedVersion, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, false);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        ensureStageApplicable(stage);

        VerificationStageStatus current = stage.getStatus();
        if (current == VerificationStageStatus.APPROVED || current == VerificationStageStatus.COMPLETED) {
            throw new BadRequestException("Drafts cannot be saved for stage '" + stageKey + "' because it is already approved.");
        }
        if (current == VerificationStageStatus.SUBMITTED || current == VerificationStageStatus.UNDER_REVIEW || current == VerificationStageStatus.RESUBMITTED) {
            throw new BadRequestException("Drafts cannot be saved for stage '" + stageKey + "' because it is currently awaiting review.");
        }
        if (current != VerificationStageStatus.IN_PROGRESS
                && current != VerificationStageStatus.READY_FOR_SUBMISSION
                && current != VerificationStageStatus.ACTION_REQUIRED
                && current != VerificationStageStatus.CHANGES_REQUESTED) {
            throw new BadRequestException("Start this stage before saving a draft. The current stage status does not allow editing.");
        }

        // Optimistic Concurrency Check: verify that client revision matches current server version
        if (expectedVersion != null && stage.getVersion() != null && !Objects.equals(expectedVersion, stage.getVersion())) {
            log.warn("Optimistic lock conflict on draft save for case {} stage {}: client expected rev {}, server rev is {}",
                    vCase.getId(), stageKey, expectedVersion, stage.getVersion());
            throw new VerificationDraftConflictException(
                    stageKey,
                    stage.getVersion(),
                    expectedVersion,
                    stage.getUpdatedAt(),
                    "Draft conflict detected: Stage '" + stageKey + "' was modified elsewhere. Your draft revision ("
                            + expectedVersion + ") is stale. The server revision is " + stage.getVersion()
                            + " (saved at " + stage.getUpdatedAt() + "). Reload the stage before saving."
            );
        }

        // Auto-transition NOT_STARTED, LOCKED, or AVAILABLE stage to IN_PROGRESS upon saving draft
        if (current == VerificationStageStatus.NOT_STARTED
                || current == VerificationStageStatus.LOCKED
                || current == VerificationStageStatus.AVAILABLE) {
            stage.setStatus(VerificationStageStatus.IN_PROGRESS);
            vCase.setCurrentStage(stage.getStageType());
            caseRepository.save(vCase);
        }

        // Smart JSON merging: preserve previously saved optional fields when omitted in partial update
        String mergedData = mergeStageData(stage.getStageData(), stageData);
        stage.setStageData(mergedData);
        stage.setUpdatedAt(LocalDateTime.now());
        stageRepository.save(stage);

        logAuditEvent(vCase, stage, user.getEmail(), user.getId(), "USER", "STAGE_DRAFT_SAVED", stageKey,
                current.name(), stage.getStatus().name(), null, "Draft saved for stage: " + stageKey + " (rev " + stage.getVersion() + ")");

        List<VerificationStage> allStages = getStagesForCase(vCase);
        return sanitizeCompanyStage(mapToStageDto(stage, version, allStages));
    }

    @Override
    @Transactional
    public StageExecutionDto submitStage(Long companyId, String stageKey, String submissionNotes, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, false);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        ensureStageApplicable(stage);

        List<VerificationStage> allStages = getStagesForCase(vCase);

        // Validate prerequisites
        checkStagePrerequisites(stage, version, allStages);

        // Validate state transitions
        VerificationStageStatus current = stage.getStatus();
        if (current == VerificationStageStatus.APPROVED || current == VerificationStageStatus.COMPLETED) {
            throw new BadRequestException("Stage " + stageKey + " is already approved.");
        }
        if (current == VerificationStageStatus.SUBMITTED || current == VerificationStageStatus.UNDER_REVIEW) {
            throw new BadRequestException("Stage " + stageKey + " has already been submitted.");
        }
        if (current != VerificationStageStatus.IN_PROGRESS
                && current != VerificationStageStatus.READY_FOR_SUBMISSION
                && current != VerificationStageStatus.ACTION_REQUIRED
                && current != VerificationStageStatus.CHANGES_REQUESTED) {
            throw new BadRequestException("Start this stage before submitting it.");
        }

        // Validate required fields
        validateStageRequiredFields(stage, version);

        // Validate evidence integrity (no quarantined documents)
        List<VerificationDocument> existingDocs = documentRepository.findByVerificationStageId(stage.getId());
        boolean hasQuarantinedDoc = existingDocs.stream()
                .anyMatch(d -> !d.isArchived() && d.getDeletedAt() == null && "QUARANTINED".equalsIgnoreCase(d.getValidationStatus()));
        if (hasQuarantinedDoc) {
            throw new BadRequestException("Stage contains quarantined or prohibited documents. Replace them before resubmitting.");
        }

        boolean isResubmission = (current == VerificationStageStatus.ACTION_REQUIRED || current == VerificationStageStatus.CHANGES_REQUESTED);
        if (isResubmission) {
            stage.setStatus(VerificationStageStatus.RESUBMITTED);
            // Mark open change requests as RESUBMITTED with company response notes
            List<VerificationChangeRequest> stageChanges = changeRequestRepository.findByVerificationCaseIdAndStageTypeOrderByCreatedAtDesc(vCase.getId(), stage.getStageType());
            for (VerificationChangeRequest cr : stageChanges) {
                if ("OPEN".equalsIgnoreCase(cr.getStatus())) {
                    cr.setStatus("RESUBMITTED");
                    if (StringUtils.hasText(submissionNotes)) {
                        cr.setCompanyResponse(submissionNotes);
                        cr.setCompanyResponseAt(LocalDateTime.now());
                    }
                    changeRequestRepository.save(cr);
                }
            }
        } else {
            stage.setStatus(VerificationStageStatus.SUBMITTED);
        }
        stage.setSubmittedAt(LocalDateTime.now());
        stage.setReviewNotes(submissionNotes);
        stage.setUpdatedAt(LocalDateTime.now());
        stageRepository.save(stage);

        // Auto review check
        Optional<VerificationWorkflowStageDefinition> defOpt = version.getStages().stream()
                .filter(d -> d.getStageKey().equalsIgnoreCase(stageKey))
                .findFirst();

        VerificationAuditEvent notificationEvent;
        if (defOpt.isPresent() && defOpt.get().isAutoReview()) {
            stage.setStatus(VerificationStageStatus.COMPLETED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewNotes("Automated rule-based verification passed.");
            stageRepository.save(stage);
            notificationEvent = logAuditEvent(vCase, "system", "STAGE_AUTO_APPROVED", stageKey, "Stage auto-approved based on configuration rules.");
            notifyVerificationUser(vCase.getOwnerUser(), NotificationType.VERIFICATION_STAGE_APPROVED,
                    "Verification stage approved", "A verification stage has been approved.", vCase, notificationEvent);
        } else {
            String auditAction = isResubmission ? "STAGE_RESUBMITTED" : "STAGE_SUBMITTED";
            notificationEvent = logAuditEvent(vCase, user.getEmail(), auditAction, stageKey, (isResubmission ? "Resubmitted stage after corrections. Notes: " : "Submitted stage for review. Notes: ") + submissionNotes);
            if (isResubmission) {
                verificationNotificationService.notifyApplicationResubmitted(vCase, stageKey, submissionNotes, user);
            } else {
                verificationNotificationService.notifyApplicationSubmitted(vCase, stageKey, user);
            }
        }

        // Check if overall case should update status
        updateCaseProgressState(vCase);

        List<VerificationStage> updatedStages = getStagesForCase(vCase);
        return sanitizeCompanyStage(mapToStageDto(stage, version, updatedStages));
    }

    @Override
    @Transactional
    public StageExecutionDto reviewStage(Long caseId, String stageKey, StageReviewDecisionRequest decision, String reviewerEmail) {
        User reviewer = getUserByEmail(reviewerEmail);
        validateReviewerPermission(reviewer);

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .or(() -> caseRepository.findByCompanyId(caseId))
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        // ANTI-SELF-APPROVAL SECURITY CHECK
        if (companyMemberRepository.existsByCompanyIdAndUserId(vCase.getCompany().getId(), reviewer.getId())) {
            log.warn("Anti-Self-Approval violation attempt by reviewer {} for company {}", reviewerEmail, vCase.getCompany().getId());
            throw new SecurityException("Anti-Self-Approval Enforcement: You are an active member of this organization and cannot review or adjudicate this verification case.");
        }

        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        if (stage.getStatus() == VerificationStageStatus.LOCKED || stage.getStatus() == VerificationStageStatus.NOT_APPLICABLE) {
            throw new BadRequestException("Cannot review a stage that is " + stage.getStatus());
        }
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        String decisionType = decision.getDecision().trim().toUpperCase();

        if ("APPROVE".equals(decisionType) || "COMPLETED".equals(decisionType)) {
            stage.setStatus(VerificationStageStatus.COMPLETED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewedBy(reviewer);
            stage.setReviewNotes(decision.getNotes());
            stageRepository.save(stage);

            // Resolve any open or resubmitted change requests for this stage
            List<VerificationChangeRequest> stageChanges = changeRequestRepository.findByVerificationCaseIdAndStageTypeOrderByCreatedAtDesc(vCase.getId(), stage.getStageType());
            for (VerificationChangeRequest cr : stageChanges) {
                if (!"RESOLVED".equalsIgnoreCase(cr.getStatus()) && !"CANCELLED".equalsIgnoreCase(cr.getStatus())) {
                    cr.setStatus("RESOLVED");
                    cr.setResolvedAt(LocalDateTime.now());
                    changeRequestRepository.save(cr);
                }
            }

            logReviewAction(vCase, stage, reviewer, "STAGE_APPROVED", "APPROVE_STAGE", stage.getStageType(), stageKey, decision.getNotes(), "Stage approved by compliance reviewer.", null);
            VerificationAuditEvent event = logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "STAGE_APPROVED", stageKey, "UNDER_REVIEW", "COMPLETED", null, "Approved stage: " + stageKey + ". Notes: " + decision.getNotes());
            notifyVerificationUser(vCase.getOwnerUser(), NotificationType.VERIFICATION_STAGE_APPROVED,
                    "Verification stage approved", "A verification stage has been approved.", vCase, event);

            // Unlock next stages or activate company
            evaluateWorkflowProgressAndActivation(vCase, reviewer);

        } else if ("REQUEST_CHANGES".equals(decisionType) || "ACTION_REQUIRED".equals(decisionType)) {
            stage.setStatus(VerificationStageStatus.ACTION_REQUIRED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewedBy(reviewer);
            stage.setReviewNotes(decision.getReason() + (decision.getNotes() != null ? " - " + decision.getNotes() : ""));
            stageRepository.save(stage);

            vCase.setStatus(VerificationCaseStatus.ACTION_REQUIRED);
            vCase.setCurrentStage(stage.getStageType());
            vCase.setLastReviewedAt(LocalDateTime.now());
            vCase.setNotes("Changes requested on stage " + stageKey + ": " + decision.getReason());
            caseRepository.save(vCase);

            // Record change request
            String fields = decision.getRequestedFields() != null ? String.join(",", decision.getRequestedFields()) : null;
            VerificationDocument linkedDoc = null;
            if (decision.getDocumentId() != null) {
                linkedDoc = documentRepository.findById(decision.getDocumentId()).orElse(null);
            }
            VerificationChangeRequest cr = VerificationChangeRequest.builder()
                    .verificationCase(vCase)
                    .stageType(stage.getStageType())
                    .document(linkedDoc)
                    .category(decision.getCategory() != null ? decision.getCategory() : "GENERAL")
                    .requestedFields(fields)
                    .reason(decision.getReason())
                    .requiredAction(StringUtils.hasText(decision.getRequiredAction()) ? decision.getRequiredAction() : decision.getReason())
                    .requestedBy(reviewer)
                    .status("OPEN")
                    .build();
            changeRequestRepository.save(cr);

            logReviewAction(vCase, stage, reviewer, "ACTION_REQUIRED", "REQUEST_CORRECTIONS", stage.getStageType(), stageKey, decision.getNotes(), decision.getReason(), decision.getReason());
            VerificationAuditEvent event = logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "CHANGES_REQUESTED", stageKey, "UNDER_REVIEW", "ACTION_REQUIRED", decision.getReason(), "Requested changes for stage " + stageKey + ": " + decision.getReason());
            notifyVerificationUser(vCase.getOwnerUser(), NotificationType.CORRECTION_REQUEST_CREATED,
                    "Verification action required", "The compliance team requested additional information for your verification.",
                    vCase, event);
            verificationNotificationService.notifyChangesRequested(vCase, stageKey, decision.getReason(),
                    decision.getRequiredAction(), decision.getDocumentId(), reviewer);

        } else if ("REJECT".equals(decisionType)) {
            stage.setStatus(VerificationStageStatus.REJECTED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewedBy(reviewer);
            stage.setReviewNotes(decision.getReason());
            stageRepository.save(stage);

            vCase = synchronizationService.synchronizeStatus(vCase, VerificationCaseStatus.REJECTED,
                    reviewer.getEmail(), decision.getReason(), null);

            logReviewAction(vCase, stage, reviewer, "STAGE_REJECTED", "REJECT_STAGE", stage.getStageType(), stageKey, decision.getNotes(), decision.getReason(), decision.getReason());
            VerificationAuditEvent event = logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "STAGE_REJECTED", stageKey, "UNDER_REVIEW", "REJECTED", decision.getReason(), "Rejected stage: " + stageKey + ". Reason: " + decision.getReason());
            notifyVerificationUser(vCase.getOwnerUser(), NotificationType.VERIFICATION_STAGE_REJECTED,
                    "Verification stage decision", "A verification stage was not approved. Sign in to review the next steps.",
                    vCase, event);
            verificationNotificationService.notifyApplicationRejected(vCase, decision.getReason(), reviewer);
        } else {
            throw new BadRequestException("Unknown review decision: " + decision.getDecision());
        }

        return mapToStageDto(stage, version, vCase.getStages());
    }

    @Override
    @Transactional
    public ActiveWorkflowCaseDto reopenWorkflow(Long caseId, ReopenWorkflowRequest request, String reviewerEmail) {
        User reviewer = getUserByEmail(reviewerEmail);
        validateReviewerPermission(reviewer);

        if (!StringUtils.hasText(request.getReason())) {
            throw new BadRequestException("A valid non-empty reason is mandatory for reopening a verification workflow.");
        }

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        vCase.setReopenedAt(LocalDateTime.now());
        vCase.setReopenedBy(reviewerEmail);
        vCase.setReopenedReason(request.getReason());

        if (StringUtils.hasText(request.getStageKey())) {
            VerificationStage stage = findStageByKeyOrThrow(caseId, request.getStageKey());
            stage.setStatus(VerificationStageStatus.IN_PROGRESS);
            stage.setReviewNotes("[REOPENED by " + reviewerEmail + "]: " + request.getReason());
            stage.setUpdatedAt(LocalDateTime.now());
            stageRepository.save(stage);

            vCase.setCurrentStage(stage.getStageType());
            vCase.setNotes("[STAGE REOPENED]: " + request.getReason());
            vCase = synchronizationService.synchronizeStatus(vCase, VerificationCaseStatus.UNDER_REVIEW,
                    reviewerEmail, "Stage reopened: " + request.getStageKey() + ". Justification: " + request.getReason(), null);

            logAuditEvent(vCase, stage, reviewerEmail, reviewer.getId(), "SUPER_ADMIN", "STAGE_REOPENED", request.getStageKey(), "COMPLETED", "IN_PROGRESS", request.getReason(), "Reopened stage: " + request.getStageKey() + ". Justification: " + request.getReason());
        } else {
            vCase.setCompletedAt(null);
            vCase.setNotes("[CASE REOPENED]: " + request.getReason());
            vCase = synchronizationService.synchronizeStatus(vCase, VerificationCaseStatus.UNDER_REVIEW,
                    reviewerEmail, "Workflow case reopened. Justification: " + request.getReason(), null);

            logAuditEvent(vCase, null, reviewerEmail, reviewer.getId(), "SUPER_ADMIN", "CASE_REOPENED", vCase.getCurrentStage().name(), "COMPLETED", "UNDER_REVIEW", request.getReason(), "Workflow case reopened. Justification: " + request.getReason());
        }

        verificationNotificationService.notifyReverificationRequired(vCase, request.getReason(), reviewer);
        return mapToActiveCaseDto(vCase);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWorkflowHistory(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, true);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + companyId));

        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(vCase.getId());
        return events.stream().map(e -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", e.getId());
            map.put("action", e.getAction());
            map.put("stage", e.getStage());
            boolean reviewer = user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN;
            map.put("actorEmail", reviewer || Objects.equals(e.getActorId(), user.getId()) ? e.getActorEmail() : "Hirr Compliance Team");
            map.put("actorType", e.getActorType() != null ? e.getActorType() : "SYSTEM");
            map.put("previousStatus", e.getPreviousStatus());
            map.put("newStatus", e.getNewStatus());
            if (reviewer) {
                map.put("reason", e.getReason());
                map.put("details", e.getDetails());
                map.put("correlationId", e.getCorrelationId());
            }
            map.put("createdAt", e.getCreatedAt());
            return map;
        }).collect(Collectors.toList());
    }

    // Helper & Validation Methods

    private void checkStagePrerequisites(VerificationStage stage, VerificationWorkflowVersion version, List<VerificationStage> allStages) {
        Optional<VerificationWorkflowStageDefinition> defOpt = version.getStages().stream()
                .filter(d -> d.getStageKey().equalsIgnoreCase(stage.getStageKey()))
                .findFirst();

        if (defOpt.isEmpty() || !StringUtils.hasText(defOpt.get().getPrerequisitesJson())) {
            return;
        }

        List<VerificationStage> stagesToCheck = (allStages != null && !allStages.isEmpty())
                ? allStages
                : (stage.getVerificationCase() != null
                        ? stageRepository.findByVerificationCaseIdOrderBySequenceAsc(stage.getVerificationCase().getId())
                        : Collections.emptyList());

        List<String> prereqs = fromJsonList(defOpt.get().getPrerequisitesJson());
        for (String prereqKey : prereqs) {
            VerificationStage prereqStage = stagesToCheck.stream()
                    .filter(s -> prereqKey.equalsIgnoreCase(s.getStageKey()) || (s.getStageType() != null && prereqKey.equalsIgnoreCase(s.getStageType().name())))
                    .findFirst()
                    .orElse(null);

            if (prereqStage == null) {
                throw new BadRequestException("A configured prerequisite stage is missing. Contact support before continuing.");
            }

            VerificationStageStatus st = prereqStage.getStatus();
            boolean isComplete = st == VerificationStageStatus.APPROVED
                    || st == VerificationStageStatus.COMPLETED
                    || st == VerificationStageStatus.NOT_REQUIRED
                    || st == VerificationStageStatus.NOT_APPLICABLE;

            if (!isComplete) {
                throw new BadRequestException("Prerequisite stage '" + prereqStage.getStageName() + "' (" + prereqKey + ") must be completed before starting or submitting this stage. Status: " + st);
            }
        }
    }

    private void validateStageRequiredFields(VerificationStage stage, VerificationWorkflowVersion version) {
        Optional<VerificationWorkflowStageDefinition> defOpt = version.getStages().stream()
                .filter(d -> d.getStageKey().equalsIgnoreCase(stage.getStageKey()))
                .findFirst();

        if (defOpt.isEmpty() || !StringUtils.hasText(defOpt.get().getRequiredFieldsJson())) {
            return;
        }

        List<String> requiredFields = fromJsonList(defOpt.get().getRequiredFieldsJson());
        if (requiredFields.isEmpty()) {
            return;
        }

        if (!StringUtils.hasText(stage.getStageData())) {
            throw new BadRequestException("Stage payload is missing. Required fields: " + String.join(", ", requiredFields));
        }

        try {
            Map<String, Object> data = objectMapper.readValue(stage.getStageData(), new TypeReference<Map<String, Object>>() {});
            List<String> missing = new ArrayList<>();
            for (String field : requiredFields) {
                if ("TAX_IDENTIFICATION".equalsIgnoreCase(stage.getStageKey()) && "gstin".equalsIgnoreCase(field)) {
                    // GSTIN is conditional in TAX_IDENTIFICATION stage:
                    // not missing if taxId is provided and entity is exempt or not GST registered
                    continue;
                }
                Object val = data.get(field);
                if (val == null || (val instanceof String && !StringUtils.hasText((String) val))) {
                    missing.add(field);
                }
            }
            if (!missing.isEmpty()) {
                throw new BadRequestException("Missing mandatory fields for stage " + stage.getStageKey() + ": " + String.join(", ", missing));
            }
        } catch (BadRequestException bre) {
            throw bre;
        } catch (Exception e) {
            throw new BadRequestException("Malformed stage data JSON: " + e.getMessage());
        }
    }

    private void evaluateWorkflowProgressAndActivation(CompanyVerificationCase vCase, User reviewer) {
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());

        boolean allMandatoryComplete = true;
        for (VerificationStage s : stages) {
            if (s.isMandatory() && s.isApplicable()) {
                if (s.getStatus() != VerificationStageStatus.APPROVED && s.getStatus() != VerificationStageStatus.COMPLETED) {
                    allMandatoryComplete = false;
                    break;
                }
            }
        }

        if (allMandatoryComplete) {
            log.info("All mandatory verification stages satisfied for company {}. Activating company...", vCase.getCompany().getId());
            workflowEngineService.activateCompany(vCase, reviewer);
        } else {
            // Update current stage to first incomplete stage
            stages.stream()
                    .filter(s -> s.isApplicable() && s.getStatus() != VerificationStageStatus.APPROVED && s.getStatus() != VerificationStageStatus.COMPLETED)
                    .findFirst()
                    .ifPresent(nextStage -> {
                        vCase.setCurrentStage(nextStage.getStageType());
                        if (vCase.getStatus() != VerificationCaseStatus.UNDER_REVIEW) {
                            vCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
                        }
                        caseRepository.save(vCase);
                    });
        }
    }

    private void updateCaseProgressState(CompanyVerificationCase vCase) {
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        boolean hasActionRequired = stages.stream()
                .filter(VerificationStage::isApplicable)
                .anyMatch(s -> s.getStatus() == VerificationStageStatus.ACTION_REQUIRED
                        || s.getStatus() == VerificationStageStatus.CHANGES_REQUESTED);

        VerificationCaseStatus target = null;
        if (hasActionRequired) {
            target = VerificationCaseStatus.ACTION_REQUIRED;
        } else if (vCase.getStatus() == VerificationCaseStatus.DRAFT
                || vCase.getStatus() == VerificationCaseStatus.NOT_STARTED
                || vCase.getStatus() == VerificationCaseStatus.ACTION_REQUIRED) {
            target = VerificationCaseStatus.UNDER_REVIEW;
        }
        if (target != null && target != vCase.getStatus()) {
            synchronizationService.synchronizeStatus(vCase, target, "system", "Stage progress updated case status", null);
        } else {
            caseRepository.save(vCase);
        }
    }

    private CompanyVerificationCase getOrCreateCaseForCompany(Long companyId, User user) {
        Optional<CompanyVerificationCase> existing = caseRepository.findByCompanyId(companyId);
        if (existing.isPresent()) {
            CompanyVerificationCase vCase = existing.get();
            // If stages are empty, initialize them from active workflow
            if (!stageRepository.existsByVerificationCaseId(vCase.getId())) {
                initializeStagesFromWorkflow(vCase);
                vCase = caseRepository.findById(vCase.getId()).orElse(vCase);
            }
            return vCase;
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));

        VerificationWorkflowVersion activeVer = workflowConfigService.getActiveWorkflowVersionEntity();

        String caseNum = "CASE-" + java.time.Year.now().getValue() + "-" + String.format("%05d", companyId);
        CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                .caseNumber(caseNum)
                .company(company)
                .ownerUser(user)
                .status(VerificationCaseStatus.DRAFT)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .workflowVersion(activeVer)
                .workflowVersionId(activeVer.getId())
                .submittedAt(LocalDateTime.now())
                .build();
        vCase = caseRepository.save(vCase);

        initializeStagesFromWorkflow(vCase);
        return caseRepository.findById(vCase.getId()).orElse(vCase);
    }

    private void initializeStagesFromWorkflow(CompanyVerificationCase vCase) {
        VerificationWorkflowVersion activeVer = getVersionForCase(vCase);
        List<VerificationWorkflowStageDefinition> defs = activeVer.getStages();

        List<VerificationStage> stageEntities = new ArrayList<>();
        int seq = 1;
        for (VerificationWorkflowStageDefinition def : defs) {
            VerificationStageType type = mapStageKeyToType(def.getStageKey());
            WorkflowApplicabilityEvaluator.Evaluation evaluation = applicabilityEvaluator.evaluate(
                    def.getApplicabilityRule(), vCase.getCompany().getCountry(), vCase.getCompany().getTaxIdEin(), null);
            VerificationStageStatus initialStatus = !evaluation.applicable() ? VerificationStageStatus.NOT_APPLICABLE
                    : (seq == 1 ? VerificationStageStatus.NOT_STARTED : VerificationStageStatus.LOCKED);

            stageEntities.add(VerificationStage.builder()
                    .verificationCase(vCase)
                    .stageKey(def.getStageKey())
                    .stageName(def.getStageName())
                    .stageType(type)
                    .sequence(def.getDisplayOrder() != null ? def.getDisplayOrder() : seq)
                    .status(initialStatus)
                    .isMandatory(def.isMandatory())
                    .isApplicable(evaluation.applicable())
                    .applicabilityReason(evaluation.reason())
                    .build());
            seq++;
        }
        stageRepository.saveAll(stageEntities);
    }

    private VerificationStageType mapStageKeyToType(String stageKey) {
        if (stageKey == null || stageKey.isBlank()) {
            throw new BadRequestException("Verification stage key cannot be null or blank");
        }
        try {
            return VerificationStageType.valueOf(stageKey.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unsupported verification stage key: '" + stageKey + "'. Custom stages without supported stage identities are not permitted.");
        }
    }

    private VerificationWorkflowVersion getVersionForCase(CompanyVerificationCase vCase) {
        if (vCase.getWorkflowVersion() != null) {
            return vCase.getWorkflowVersion();
        }
        if (vCase.getWorkflowVersionId() != null) {
            return workflowVersionRepository.findById(vCase.getWorkflowVersionId())
                    .orElseThrow(() -> new ResourceNotFoundException("The verification case's bound workflow version is unavailable."));
        }
        return workflowConfigService.getActiveWorkflowVersionEntity();
    }

    private VerificationStage findStageByKeyOrThrow(Long caseId, String stageKey) {
        return stageRepository.findByVerificationCaseIdAndStageKey(caseId, stageKey)
                .or(() -> {
                    VerificationStageType type = mapStageKeyToType(stageKey);
                    return stageRepository.findByVerificationCaseIdAndStageType(caseId, type);
                })
                .orElseThrow(() -> new ResourceNotFoundException("Stage '" + stageKey + "' not found for case: " + caseId));
    }

    private List<VerificationStage> getStagesForCase(CompanyVerificationCase vCase) {
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        if ((stages == null || stages.isEmpty()) && vCase.getStages() != null && !vCase.getStages().isEmpty()) {
            return vCase.getStages();
        }
        return stages != null ? stages : Collections.emptyList();
    }

    private void validateTenantAccess(Long companyId, User user, boolean allowReviewerRead) {
        boolean platformReviewer = user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN;
        if (platformReviewer && allowReviewerRead) return;
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: company is unavailable"));
        if (Boolean.TRUE.equals(company.getDeleted())
                || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new AccessDeniedException("Access denied: company is not active");
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Access denied: an active company membership is required"));
        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: only company owners and admins may manage verification");
        }
    }

    private void ensureStageApplicable(VerificationStage stage) {
        if (!stage.isApplicable() || stage.getStatus() == VerificationStageStatus.NOT_APPLICABLE
                || stage.getStatus() == VerificationStageStatus.NOT_REQUIRED
                || stage.getStatus() == VerificationStageStatus.CANCELLED) {
            throw new BadRequestException("This verification stage is not applicable and cannot be changed.");
        }
    }

    private ActiveWorkflowCaseDto sanitizeCompanyCase(ActiveWorkflowCaseDto workflow) {
        workflow.setNotes(null);
        workflow.setReopenedBy(null);
        workflow.setReopenedReason(null);
        workflow.setDecisionReason(null);
        workflow.setRejectionReason(null);
        workflow.setStages(workflow.getStages().stream().map(this::sanitizeCompanyStage).toList());
        return workflow;
    }

    private StageExecutionDto sanitizeCompanyStage(StageExecutionDto stage) {
        List<Map<String, Object>> publicFeedback = stage.getReviews() == null ? List.of() : stage.getReviews().stream()
                .filter(review -> review.get("applicantFeedback") != null || review.get("createdAt") != null)
                .map(review -> {
                    Map<String, Object> safe = new LinkedHashMap<>();
                    safe.put("applicantFeedback", review.get("applicantFeedback"));
                    safe.put("createdAt", review.get("createdAt"));
                    return safe;
                }).toList();
        return StageExecutionDto.builder()
                .id(stage.getId()).stageKey(stage.getStageKey()).stageName(stage.getStageName())
                .description(stage.getDescription()).sequenceOrder(stage.getSequenceOrder())
                .status(stage.getStatus()).isMandatory(stage.isMandatory()).isApplicable(stage.isApplicable())
                .applicabilityReason(stage.getApplicabilityReason()).prerequisitesMet(stage.isPrerequisitesMet())
                .prerequisiteStageKeys(stage.getPrerequisiteStageKeys()).missingPrerequisiteKeys(stage.getMissingPrerequisiteKeys())
                .requiredFields(stage.getRequiredFields()).requiredEvidenceTypes(stage.getRequiredEvidenceTypes())
                .submittedAt(stage.getSubmittedAt()).reviewedAt(stage.getReviewedAt())
                .reviewNotes(null).reviewerName(null).stageData(stage.getStageData()).stageDataMap(stage.getStageDataMap())
                .canStart(stage.isCanStart()).canSubmit(stage.isCanSubmit())
                .canSaveDraft(stage.isCanSaveDraft()).isBlocked(stage.isBlocked()).blockedReason(stage.getBlockedReason())
                .version(stage.getVersion()).lastSavedAt(stage.getLastSavedAt()).isDraftSaved(stage.isDraftSaved())
                .evidenceMetadata(stage.getEvidenceMetadata())
                .reviews(publicFeedback).build();
    }

    private void validateReviewerPermission(User user) {
        if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Access Denied: Only authorized Hirr Compliance Officers and Administrators may review verification stages.");
        }
    }

    private User getUserByEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new AccessDeniedException("Full authentication required.");
        }
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    private ActiveWorkflowCaseDto mapToActiveCaseDto(CompanyVerificationCase vCase) {
        VerificationWorkflowVersion version = getVersionForCase(vCase);
        List<VerificationStage> stages = getStagesForCase(vCase);

        List<StageExecutionDto> stageDtos = stages.stream()
                .map(s -> mapToStageDto(s, version, stages))
                .collect(Collectors.toList());

        List<VerificationStage> progressStages = stages.stream()
                .filter(VerificationStage::isApplicable)
                .filter(s -> s.getStatus() != VerificationStageStatus.NOT_REQUIRED
                        && s.getStatus() != VerificationStageStatus.NOT_APPLICABLE
                        && s.getStatus() != VerificationStageStatus.CANCELLED)
                .toList();
        long completedCount = progressStages.stream()
                .filter(s -> s.getStatus() == VerificationStageStatus.APPROVED || s.getStatus() == VerificationStageStatus.COMPLETED)
                .count();
        long applicableCount = progressStages.size();
        int pct = applicableCount > 0 ? (int) ((completedCount * 100) / applicableCount) : 0;

        List<String> outstanding = stages.stream()
                .filter(s -> s.isMandatory() && s.isApplicable() && s.getStatus() != VerificationStageStatus.APPROVED && s.getStatus() != VerificationStageStatus.COMPLETED)
                .map(s -> s.getStageName() != null ? s.getStageName() : s.getStageKey())
                .collect(Collectors.toList());

        boolean isFullyApproved = vCase.getStatus() == VerificationCaseStatus.APPROVED;
        boolean canSubmitFinal = outstanding.isEmpty() && !isFullyApproved;

        String currentStageName = vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "N/A";
        Optional<VerificationStage> curOpt = stages.stream().filter(s -> s.getStageType() == vCase.getCurrentStage()).findFirst();
        if (curOpt.isPresent() && curOpt.get().getStageName() != null) {
            currentStageName = curOpt.get().getStageName();
        }

        // Authoritative next actionable stage calculation
        StageExecutionDto nextActionable = stageDtos.stream()
                .filter(StageExecutionDto::isApplicable)
                .filter(s -> "ACTION_REQUIRED".equals(s.getStatus()) || "CHANGES_REQUESTED".equals(s.getStatus()))
                .findFirst()
                .orElseGet(() -> stageDtos.stream()
                        .filter(StageExecutionDto::isApplicable)
                        .filter(s -> s.isCanSubmit() || s.isCanStart())
                        .findFirst()
                        .orElse(null));

        String nextActionableKey = nextActionable != null ? nextActionable.getStageKey() : null;
        String nextActionableName = nextActionable != null ? nextActionable.getStageName() : null;

        // Authoritative last saved stage calculation
        Optional<VerificationStage> lastSavedStage = stages.stream()
                .filter(s -> s.getUpdatedAt() != null && StringUtils.hasText(s.getStageData()))
                .max(Comparator.comparing(VerificationStage::getUpdatedAt));
        String lastSavedKey = lastSavedStage.map(s -> s.getStageKey() != null ? s.getStageKey() : s.getStageType().name()).orElse(null);
        LocalDateTime lastSavedAt = lastSavedStage.map(VerificationStage::getUpdatedAt).orElse(null);

        long actionableCount = stageDtos.stream()
                .filter(StageExecutionDto::isApplicable)
                .filter(s -> s.isCanStart() || s.isCanSubmit() || "ACTION_REQUIRED".equals(s.getStatus()) || "CHANGES_REQUESTED".equals(s.getStatus()))
                .count();

        long inReviewCount = stageDtos.stream()
                .filter(StageExecutionDto::isApplicable)
                .filter(s -> "SUBMITTED".equals(s.getStatus()) || "UNDER_REVIEW".equals(s.getStatus()) || "RESUBMITTED".equals(s.getStatus()))
                .count();

        boolean requiresAction = stageDtos.stream()
                .filter(StageExecutionDto::isApplicable)
                .anyMatch(s -> "ACTION_REQUIRED".equals(s.getStatus()) || "CHANGES_REQUESTED".equals(s.getStatus()));

        return ActiveWorkflowCaseDto.builder()
                .caseId(vCase.getId())
                .caseNumber(vCase.getCaseNumber())
                .companyId(vCase.getCompany().getId())
                .companyName(vCase.getCompany().getName())
                .status(vCase.getStatus() != null ? vCase.getStatus().name() : "DRAFT")
                .currentStageKey(vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : null)
                .currentStageName(currentStageName)
                .completionPercentage(pct)
                .workflowVersionId(version != null ? version.getId() : (vCase.getWorkflowVersion() != null ? vCase.getWorkflowVersion().getId() : vCase.getWorkflowVersionId()))
                .workflowVersionNumber(version != null ? version.getVersionNumber() : 1)
                .workflowName(version != null && version.getWorkflowDefinition() != null ? version.getWorkflowDefinition().getName() : "Standard Verification")
                .submittedAt(vCase.getSubmittedAt())
                .completedAt(vCase.getCompletedAt())
                .priority(vCase.getPriority())
                .notes(null)
                .rejectionReason(vCase.getRejectionReason())
                .decisionReason(vCase.getDecisionReason())
                .finalDecisionAt(vCase.getFinalDecisionAt())
                .reopenedAt(vCase.getReopenedAt())
                .reopenedBy(vCase.getReopenedBy())
                .reopenedReason(vCase.getReopenedReason())
                .isFullyApproved(isFullyApproved)
                .canSubmitFinalReview(canSubmitFinal)
                .nextActionableStageKey(nextActionableKey)
                .nextActionableStageName(nextActionableName)
                .lastSavedStageKey(lastSavedKey)
                .lastSavedAt(lastSavedAt)
                .actionableStageCount((int) actionableCount)
                .completedStageCount((int) completedCount)
                .totalApplicableStages((int) applicableCount)
                .requiresAction(requiresAction)
                .inReviewStageCount((int) inReviewCount)
                .stages(stageDtos)
                .outstandingRequirements(outstanding)
                .build();
    }

    private StageExecutionDto mapToStageDto(VerificationStage stage, VerificationWorkflowVersion version, List<VerificationStage> allStages) {
        String key = stage.getStageKey() != null ? stage.getStageKey() : (stage.getStageType() != null ? stage.getStageType().name() : "STAGE");
        String name = stage.getStageName() != null ? stage.getStageName() : (stage.getStageType() != null ? stage.getStageType().name() : "Stage");

        Optional<VerificationWorkflowStageDefinition> defOpt = version != null ? version.getStages().stream()
                .filter(d -> d.getStageKey().equalsIgnoreCase(key))
                .findFirst() : Optional.empty();

        List<String> prereqs = defOpt.map(d -> fromJsonList(d.getPrerequisitesJson())).orElse(Collections.emptyList());
        List<String> reqFields = defOpt.map(d -> fromJsonList(d.getRequiredFieldsJson())).orElse(Collections.emptyList());
        List<String> reqEvidence = defOpt.map(d -> fromJsonList(d.getRequiredEvidenceTypesJson())).orElse(Collections.emptyList());
        if ("BUSINESS_REGISTRATION".equalsIgnoreCase(key) && (reqEvidence.isEmpty() || reqEvidence.contains("CERTIFICATE_OF_INCORPORATION"))) {
            LinkedHashSet<String> merged = new LinkedHashSet<>(reqEvidence);
            merged.add("CERTIFICATE_OF_INCORPORATION");
            merged.add("BUSINESS_LICENSE");
            merged.add("PARTNERSHIP_DEED");
            reqEvidence = new ArrayList<>(merged);
        }
        String description = defOpt.map(VerificationWorkflowStageDefinition::getDescription).orElse(null);

        List<String> missingPrereqs = new ArrayList<>();
        for (String p : prereqs) {
            boolean satisfied = allStages.stream()
                    .filter(s -> p.equalsIgnoreCase(s.getStageKey()) || (s.getStageType() != null && p.equalsIgnoreCase(s.getStageType().name())))
                    .anyMatch(s -> s.getStatus() == VerificationStageStatus.APPROVED
                            || s.getStatus() == VerificationStageStatus.COMPLETED
                            || s.getStatus() == VerificationStageStatus.NOT_REQUIRED
                            || s.getStatus() == VerificationStageStatus.NOT_APPLICABLE);
            if (!satisfied) {
                missingPrereqs.add(p);
            }
        }

        boolean prereqsMet = missingPrereqs.isEmpty();
        VerificationStageStatus st = stage.getStatus();
        boolean isApproved = st == VerificationStageStatus.APPROVED || st == VerificationStageStatus.COMPLETED;
        boolean isUnderReview = st == VerificationStageStatus.SUBMITTED || st == VerificationStageStatus.UNDER_REVIEW || st == VerificationStageStatus.RESUBMITTED;
        boolean isActionRequired = st == VerificationStageStatus.ACTION_REQUIRED || st == VerificationStageStatus.CHANGES_REQUESTED;

        boolean canSaveDraft = stage.isApplicable() && !isApproved && !isUnderReview;

        boolean isBlocked;
        String blockedReason = null;
        if (!stage.isApplicable()) {
            isBlocked = true;
            blockedReason = "This stage is not applicable to the current company profile.";
        } else if (isApproved) {
            isBlocked = false;
            blockedReason = "This stage has already been completed and approved.";
        } else if (isUnderReview) {
            isBlocked = true;
            blockedReason = "This stage is awaiting reviewer action.";
        } else if (isActionRequired) {
            isBlocked = false;
            blockedReason = "Corrections have been requested by the review team. Resolve the requested changes and resubmit.";
        } else if (!prereqsMet) {
            isBlocked = true;
            List<String> prereqNames = missingPrereqs.stream().map(p -> {
                return allStages.stream()
                        .filter(s -> p.equalsIgnoreCase(s.getStageKey()) || (s.getStageType() != null && p.equalsIgnoreCase(s.getStageType().name())))
                        .findFirst()
                        .map(s -> s.getStageName() != null ? s.getStageName() : p)
                        .orElse(p);
            }).toList();
            blockedReason = "Complete " + String.join(" and ", prereqNames) + " before submitting this stage.";
        } else {
            isBlocked = false;
        }

        boolean canStart = stage.isApplicable() && prereqsMet && (st == VerificationStageStatus.LOCKED
                || st == VerificationStageStatus.NOT_STARTED
                || st == VerificationStageStatus.AVAILABLE);

        boolean canSubmit = stage.isApplicable() && prereqsMet && (st == VerificationStageStatus.IN_PROGRESS
                || st == VerificationStageStatus.READY_FOR_SUBMISSION
                || isActionRequired);

        Map<String, Object> dataMap = null;
        if (StringUtils.hasText(stage.getStageData())) {
            try {
                dataMap = objectMapper.readValue(stage.getStageData(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ignored) {}
        }

        List<Map<String, Object>> stageDocs = Collections.emptyList();
        try {
            if (stage.getId() != null) {
                stageDocs = documentRepository.findByVerificationStageId(stage.getId()).stream().map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", d.getId());
                    m.put("documentType", d.getDocumentType() != null ? d.getDocumentType().name() : null);
                    m.put("evidenceCategory", d.getEvidenceCategory());
                    m.put("fileName", d.getOriginalFileName());
                    m.put("fileSize", d.getFileSize());
                    m.put("contentType", d.getMimeType());
                    m.put("validationStatus", d.getValidationStatus());
                    m.put("status", d.getStatus() != null ? d.getStatus().name() : null);
                    m.put("uploadedAt", d.getUploadedAt());
                    return m;
                }).collect(Collectors.toList());
            }
        } catch (Exception ignored) {}

        List<Map<String, Object>> stageReviews = Collections.emptyList();
        try {
            if (stage.getId() != null) {
                stageReviews = reviewRepository.findByVerificationStageIdOrderByCreatedAtDesc(stage.getId()).stream().map(r -> {
                    Map<String, Object> rm = new LinkedHashMap<>();
                    rm.put("id", r.getId());
                    rm.put("action", r.getAction());
                    rm.put("decisionType", r.getDecisionType());
                    rm.put("notes", r.getNotes());
                    rm.put("reason", r.getReason());
                    rm.put("applicantFeedback", r.getApplicantFeedback());
                    rm.put("reviewerName", r.getReviewer() != null ? r.getReviewer().getName() : "Reviewer");
                    rm.put("createdAt", r.getCreatedAt());
                    return rm;
                }).collect(Collectors.toList());
            }
        } catch (Exception ignored) {}

        return StageExecutionDto.builder()
                .id(stage.getId())
                .stageKey(key)
                .stageName(name)
                .description(description)
                .sequenceOrder(stage.getSequence() != null ? stage.getSequence() : 1)
                .status(stage.getStatus() != null ? stage.getStatus().name() : "LOCKED")
                .isMandatory(stage.isMandatory())
                .isApplicable(stage.isApplicable())
                .applicabilityReason(stage.getApplicabilityReason())
                .prerequisitesMet(prereqsMet)
                .prerequisiteStageKeys(prereqs)
                .missingPrerequisiteKeys(missingPrereqs)
                .requiredFields(reqFields)
                .requiredEvidenceTypes(reqEvidence)
                .submittedAt(stage.getSubmittedAt())
                .reviewedAt(stage.getReviewedAt())
                .reviewNotes(stage.getReviewNotes())
                .reviewerName(stage.getReviewedBy() != null ? stage.getReviewedBy().getName() : null)
                .stageData(stage.getStageData())
                .stageDataMap(dataMap)
                .canStart(canStart)
                .canSubmit(canSubmit)
                .canSaveDraft(canSaveDraft)
                .isBlocked(isBlocked)
                .blockedReason(blockedReason)
                .version(stage.getVersion())
                .lastSavedAt(stage.getUpdatedAt())
                .isDraftSaved(StringUtils.hasText(stage.getStageData()))
                .evidenceMetadata(stageDocs)
                .reviews(stageReviews)
                .build();
    }

    private void logReviewAction(CompanyVerificationCase vCase, VerificationStage stage, User reviewer,
                                 String action, String decisionType, VerificationStageType stageType,
                                 String stageKey, String internalNotes, String applicantFeedback, String reason) {
        VerificationReview review = VerificationReview.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .reviewer(reviewer)
                .action(action)
                .decisionType(decisionType)
                .stageType(stageType)
                .stageKey(stageKey)
                .internalNotes(internalNotes)
                .applicantFeedback(applicantFeedback)
                .notes(internalNotes != null ? internalNotes : applicantFeedback)
                .reason(reason)
                .build();
        reviewRepository.save(review);
    }

    private void logReviewAction(CompanyVerificationCase vCase, User reviewer, String action, VerificationStageType stageType, String notes, String reason) {
        logReviewAction(vCase, null, reviewer, action, action, stageType, stageType != null ? stageType.name() : null, notes, notes, reason);
    }

    private VerificationAuditEvent logAuditEvent(CompanyVerificationCase vCase, VerificationStage stage, String actorEmail,
                               Long actorId, String actorType, String action, String stageKey,
                               String previousStatus, String newStatus, String reason, String details) {
        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .eventCategory("STAGE_TRANSITION")
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .action(action)
                .stage(stageKey)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .outcome("SUCCESS")
                .isCompanyFacing(true)
                .reason(reason)
                .details(details)
                .correlationId("REQ-" + UUID.randomUUID().toString().substring(0, 8))
                .build();
        return auditEventRepository.save(event);
    }

    private VerificationAuditEvent logAuditEvent(CompanyVerificationCase vCase, String actorEmail, String action, String stage, String details) {
        return logAuditEvent(vCase, null, actorEmail, null, "USER", action, stage, null, null, null, details);
    }

    private void notifyVerificationUser(User recipient, NotificationType type, String title, String message,
                                        CompanyVerificationCase verificationCase, VerificationAuditEvent event) {
        if (recipient == null || recipient.getId() == null || event == null) return;
        String eventIdentity = event.getId() != null ? event.getId().toString() : event.getCorrelationId();
        if (!StringUtils.hasText(eventIdentity) || verificationCase == null
                || verificationCase.getCompany() == null || verificationCase.getCompany().getId() == null) return;
        Long tenantId = verificationCase.getCompany().getId();
        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(recipient.getId())
                .type(type)
                .title(title)
                .message(message)
                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                .relatedResourceId(verificationCase.getId())
                .idempotencyKey("tenant:" + tenantId + ":verification:audit:" + eventIdentity
                        + ":recipient:" + recipient.getId())
                .build());
    }

    private List<String> fromJsonList(String json) {
        if (!StringUtils.hasText(json)) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String mergeStageData(String existingJson, String incomingJson) {
        if (!StringUtils.hasText(existingJson)) {
            return incomingJson;
        }
        if (!StringUtils.hasText(incomingJson)) {
            return existingJson;
        }
        try {
            Map<String, Object> existingMap = objectMapper.readValue(existingJson, new TypeReference<Map<String, Object>>() {});
            Map<String, Object> incomingMap = objectMapper.readValue(incomingJson, new TypeReference<Map<String, Object>>() {});
            for (Map.Entry<String, Object> entry : incomingMap.entrySet()) {
                if (entry.getValue() != null) {
                    existingMap.put(entry.getKey(), entry.getValue());
                }
            }
            return objectMapper.writeValueAsString(existingMap);
        } catch (Exception e) {
            log.debug("Could not merge stage data as JSON maps, falling back to incoming data: {}", e.getMessage());
            return incomingJson;
        }
    }
}
