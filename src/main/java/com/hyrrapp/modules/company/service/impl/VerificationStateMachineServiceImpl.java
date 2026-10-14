package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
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

        return sanitizeCompanyStage(mapToStageDto(stage, version, vCase.getStages()));
    }

    @Override
    @Transactional
    public StageExecutionDto startStage(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, false);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        ensureStageApplicable(stage);

        // Check prerequisites
        checkStagePrerequisites(stage, version, vCase.getStages());

        // Validate state transition
        VerificationStageStatus current = stage.getStatus();
        if (current == VerificationStageStatus.APPROVED || current == VerificationStageStatus.COMPLETED) {
            log.info("Stage {} is already completed for case {}", stageKey, vCase.getId());
            return sanitizeCompanyStage(mapToStageDto(stage, version, vCase.getStages()));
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

        return sanitizeCompanyStage(mapToStageDto(stage, version, vCase.getStages()));
    }

    @Override
    @Transactional
    public StageExecutionDto saveStageData(Long companyId, String stageKey, String stageData, String userEmail) {
        User user = getUserByEmail(userEmail);
        validateTenantAccess(companyId, user, false);

        CompanyVerificationCase vCase = getOrCreateCaseForCompany(companyId, user);
        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        ensureStageApplicable(stage);
        checkStagePrerequisites(stage, version, vCase.getStages());

        VerificationStageStatus current = stage.getStatus();
        if (current != VerificationStageStatus.IN_PROGRESS
                && current != VerificationStageStatus.READY_FOR_SUBMISSION
                && current != VerificationStageStatus.ACTION_REQUIRED
                && current != VerificationStageStatus.CHANGES_REQUESTED) {
            throw new BadRequestException("Start this stage before saving a draft. The current stage status does not allow editing.");
        }

        stage.setStageData(stageData);
        stage.setUpdatedAt(LocalDateTime.now());
        stageRepository.save(stage);

        return sanitizeCompanyStage(mapToStageDto(stage, version, vCase.getStages()));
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

        // Validate prerequisites
        checkStagePrerequisites(stage, version, vCase.getStages());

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

        if (current == VerificationStageStatus.ACTION_REQUIRED || current == VerificationStageStatus.CHANGES_REQUESTED) {
            stage.setStatus(VerificationStageStatus.RESUBMITTED);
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

        if (defOpt.isPresent() && defOpt.get().isAutoReview()) {
            stage.setStatus(VerificationStageStatus.COMPLETED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewNotes("Automated rule-based verification passed.");
            stageRepository.save(stage);
            logAuditEvent(vCase, "system", "STAGE_AUTO_APPROVED", stageKey, "Stage auto-approved based on configuration rules.");
        } else {
            logAuditEvent(vCase, user.getEmail(), "STAGE_SUBMITTED", stageKey, "Submitted stage for review. Notes: " + submissionNotes);
        }

        // Check if overall case should update status
        updateCaseProgressState(vCase);

        return sanitizeCompanyStage(mapToStageDto(stage, version, vCase.getStages()));
    }

    @Override
    @Transactional
    public StageExecutionDto reviewStage(Long caseId, String stageKey, StageReviewDecisionRequest decision, String reviewerEmail) {
        User reviewer = getUserByEmail(reviewerEmail);
        validateReviewerPermission(reviewer);

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        // ANTI-SELF-APPROVAL SECURITY CHECK
        if (companyMemberRepository.existsByCompanyIdAndUserId(vCase.getCompany().getId(), reviewer.getId())) {
            log.warn("Anti-Self-Approval violation attempt by reviewer {} for company {}", reviewerEmail, vCase.getCompany().getId());
            throw new SecurityException("Anti-Self-Approval Enforcement: You are an active member of this organization and cannot review or adjudicate this verification case.");
        }

        VerificationStage stage = findStageByKeyOrThrow(vCase.getId(), stageKey);
        VerificationWorkflowVersion version = getVersionForCase(vCase);

        String decisionType = decision.getDecision().trim().toUpperCase();

        if ("APPROVE".equals(decisionType) || "COMPLETED".equals(decisionType)) {
            stage.setStatus(VerificationStageStatus.COMPLETED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewedBy(reviewer);
            stage.setReviewNotes(decision.getNotes());
            stageRepository.save(stage);

            logReviewAction(vCase, stage, reviewer, "STAGE_APPROVED", "APPROVE_STAGE", stage.getStageType(), stageKey, decision.getNotes(), "Stage approved by compliance reviewer.", null);
            logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "STAGE_APPROVED", stageKey, "UNDER_REVIEW", "COMPLETED", null, "Approved stage: " + stageKey + ". Notes: " + decision.getNotes());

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
            VerificationChangeRequest cr = VerificationChangeRequest.builder()
                    .verificationCase(vCase)
                    .stageType(stage.getStageType())
                    .category(decision.getCategory() != null ? decision.getCategory() : "GENERAL")
                    .requestedFields(fields)
                    .reason(decision.getReason())
                    .requestedBy(reviewer)
                    .status("OPEN")
                    .build();
            changeRequestRepository.save(cr);

            logReviewAction(vCase, stage, reviewer, "ACTION_REQUIRED", "REQUEST_CORRECTIONS", stage.getStageType(), stageKey, decision.getNotes(), decision.getReason(), decision.getReason());
            logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "ACTION_REQUIRED", stageKey, "UNDER_REVIEW", "ACTION_REQUIRED", decision.getReason(), "Requested corrections on stage: " + stageKey + ". Reason: " + decision.getReason());

        } else if ("REJECT".equals(decisionType)) {
            stage.setStatus(VerificationStageStatus.REJECTED);
            stage.setReviewedAt(LocalDateTime.now());
            stage.setReviewedBy(reviewer);
            stage.setReviewNotes(decision.getReason());
            stageRepository.save(stage);

            vCase.setStatus(VerificationCaseStatus.REJECTED);
            vCase.setRejectionReason(decision.getReason());
            vCase.setDecisionReason(decision.getReason());
            vCase.setFinalDecisionAt(LocalDateTime.now());
            vCase.setCompletedAt(LocalDateTime.now());
            caseRepository.save(vCase);

            Company company = vCase.getCompany();
            company.setStatus("REJECTED");
            company.setVerificationStatus(VerificationCaseStatus.REJECTED.name());
            companyRepository.save(company);

            logReviewAction(vCase, stage, reviewer, "STAGE_REJECTED", "REJECT_STAGE", stage.getStageType(), stageKey, decision.getNotes(), decision.getReason(), decision.getReason());
            logAuditEvent(vCase, stage, reviewer.getEmail(), reviewer.getId(), "REVIEWER", "STAGE_REJECTED", stageKey, "UNDER_REVIEW", "REJECTED", decision.getReason(), "Rejected stage: " + stageKey + ". Reason: " + decision.getReason());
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

            vCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
            vCase.setCurrentStage(stage.getStageType());
            vCase.setNotes("[STAGE REOPENED]: " + request.getReason());
            caseRepository.save(vCase);

            logAuditEvent(vCase, stage, reviewerEmail, reviewer.getId(), "SUPER_ADMIN", "STAGE_REOPENED", request.getStageKey(), "COMPLETED", "IN_PROGRESS", request.getReason(), "Reopened stage: " + request.getStageKey() + ". Justification: " + request.getReason());
        } else {
            vCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
            vCase.setCompletedAt(null);
            vCase.setNotes("[CASE REOPENED]: " + request.getReason());
            caseRepository.save(vCase);

            logAuditEvent(vCase, null, reviewerEmail, reviewer.getId(), "SUPER_ADMIN", "CASE_REOPENED", vCase.getCurrentStage().name(), "COMPLETED", "UNDER_REVIEW", request.getReason(), "Workflow case reopened. Justification: " + request.getReason());
        }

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
                throw new BadRequestException("Prerequisite stage '" + prereqStage.getStageName() + "' (" + prereqKey + ") is incomplete. Status: " + st);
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
        if (vCase.getStatus() == VerificationCaseStatus.DRAFT || vCase.getStatus() == VerificationCaseStatus.NOT_STARTED) {
            vCase.setStatus(VerificationCaseStatus.SUBMITTED);
        }
        caseRepository.save(vCase);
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
                .canStart(stage.isCanStart()).canSubmit(stage.isCanSubmit()).evidenceMetadata(stage.getEvidenceMetadata())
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
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());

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
        boolean canStart = stage.isApplicable() && prereqsMet && (stage.getStatus() == VerificationStageStatus.LOCKED
                || stage.getStatus() == VerificationStageStatus.NOT_STARTED
                || stage.getStatus() == VerificationStageStatus.AVAILABLE);

        boolean canSubmit = stage.isApplicable() && prereqsMet && (stage.getStatus() == VerificationStageStatus.IN_PROGRESS
                || stage.getStatus() == VerificationStageStatus.READY_FOR_SUBMISSION
                || stage.getStatus() == VerificationStageStatus.ACTION_REQUIRED
                || stage.getStatus() == VerificationStageStatus.CHANGES_REQUESTED);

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

    private void logAuditEvent(CompanyVerificationCase vCase, VerificationStage stage, String actorEmail,
                               Long actorId, String actorType, String action, String stageKey,
                               String previousStatus, String newStatus, String reason, String details) {
        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .action(action)
                .stage(stageKey)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .reason(reason)
                .details(details)
                .correlationId("REQ-" + UUID.randomUUID().toString().substring(0, 8))
                .build();
        auditEventRepository.save(event);
    }

    private void logAuditEvent(CompanyVerificationCase vCase, String actorEmail, String action, String stage, String details) {
        logAuditEvent(vCase, null, actorEmail, null, "USER", action, stage, null, null, null, details);
    }

    private List<String> fromJsonList(String json) {
        if (!StringUtils.hasText(json)) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
