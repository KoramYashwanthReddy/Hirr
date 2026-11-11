package com.hyrrapp.modules.fraudqueue.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.entity.*;
import com.hyrrapp.modules.fraudqueue.model.*;
import com.hyrrapp.modules.fraudqueue.repository.*;
import com.hyrrapp.modules.fraudqueue.service.FraudReviewQueueService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FraudReviewQueueServiceImpl implements FraudReviewQueueService {

    private final FraudInvestigationCaseRepository caseRepository;
    private final FraudCaseAlertRepository alertRepository;
    private final FraudInvestigationNoteRepository noteRepository;
    private final FraudCaseDecisionRepository decisionRepository;
    private final FraudEnforcementActionRepository enforcementRepository;
    private final FraudQueuePolicyRepository policyRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuditService auditService;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // 1. CREATE CASE
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto createCase(Authentication authentication, Long companyId, CreateCaseRequest request) {
        if (request == null) {
            throw new ReferralValidationException("CreateCaseRequest cannot be null.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long targetCompanyId = (companyId != null) ? companyId : request.getCompanyId();
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, targetCompanyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        String caseRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .caseReference(caseRef)
                .companyId(effectiveCompanyId)
                .subjectType(request.getSubjectType())
                .subjectId(request.getSubjectId())
                .referralId(request.getReferralId())
                .campaignId(request.getCampaignId())
                .priority(request.getPriority() != null ? request.getPriority() : CasePriority.MEDIUM)
                .status(CaseStatus.NEW)
                .investigationObjective(request.getInvestigationObjective())
                .riskScore(request.getRiskScore() != null ? request.getRiskScore() : 0)
                .riskCategory(request.getRiskCategory() != null ? request.getRiskCategory() : "LOW")
                .primarySignalType(request.getPrimarySignalType())
                .build();

        FraudInvestigationCaseEntity savedCase = caseRepository.save(caseEntity);

        if (request.getInitialAlerts() != null && !request.getInitialAlerts().isEmpty()) {
            for (CreateCaseRequest.CreateAlertRequest alertReq : request.getInitialAlerts()) {
                String alertRef = "FCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                FraudCaseAlertEntity alertEntity = FraudCaseAlertEntity.builder()
                        .investigationCase(savedCase)
                        .alertReference(alertRef)
                        .sourceModule(alertReq.getSourceModule() != null ? alertReq.getSourceModule() : "MANUAL")
                        .alertType(alertReq.getAlertType() != null ? alertReq.getAlertType() : "SIGNAL_ALERT")
                        .severity(alertReq.getSeverity() != null ? alertReq.getSeverity() : "MEDIUM")
                        .title(alertReq.getTitle() != null ? alertReq.getTitle() : "Initial Ingested Alert")
                        .description(alertReq.getDescription())
                        .evidencePayloadJson(alertReq.getEvidencePayloadJson())
                        .signalSourceRef(alertReq.getSignalSourceRef())
                        .build();
                alertRepository.save(alertEntity);
                savedCase.getAlerts().add(alertEntity);
            }
        }

        log.info("Created fraud investigation case #{} (ref={}) for company #{}", savedCase.getId(), caseRef, effectiveCompanyId);
        return toCaseDto(savedCase);
    }

    // =========================================================================
    // 2. GET CASES (FILTERED & PAGINATED)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<InvestigationCaseDto> getCases(
            Authentication authentication, Long companyId, CaseStatus status, CasePriority priority, Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        Page<FraudInvestigationCaseEntity> casesPage = caseRepository.findFiltered(
                effectiveCompanyId, status, priority, pageable);

        List<InvestigationCaseDto> dtos = casesPage.getContent().stream()
                .map(this::toCaseDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, casesPage.getTotalElements());
    }

    // =========================================================================
    // 3. GET CASE DETAIL
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public InvestigationCaseDetailDto getCaseDetail(Authentication authentication, Long companyId, String caseReference) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        List<CaseAlertDto> alerts = alertRepository.findByInvestigationCaseId(caseEntity.getId()).stream()
                .map(this::toAlertDto)
                .collect(Collectors.toList());

        List<CaseNoteDto> notes = noteRepository.findByInvestigationCaseIdOrderByCreatedAtAsc(caseEntity.getId()).stream()
                .map(this::toNoteDto)
                .collect(Collectors.toList());

        List<CaseDecisionDto> decisions = decisionRepository.findByInvestigationCaseId(caseEntity.getId()).stream()
                .map(this::toDecisionDto)
                .collect(Collectors.toList());

        List<EnforcementActionDto> enforcements = enforcementRepository.findByInvestigationCaseId(caseEntity.getId()).stream()
                .map(this::toEnforcementDto)
                .collect(Collectors.toList());

        return InvestigationCaseDetailDto.builder()
                .investigationCase(toCaseDto(caseEntity))
                .alerts(alerts)
                .notes(notes)
                .decisions(decisions)
                .enforcementActions(enforcements)
                .build();
    }

    // =========================================================================
    // 4. ASSIGN CASE
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto assignCase(
            Authentication authentication, Long companyId, String caseReference, AssignCaseRequest request) {

        if (request == null || request.getAssignedToUserId() == null) {
            throw new ReferralValidationException("Assigned user ID is required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        caseEntity.setAssignedToUserId(request.getAssignedToUserId());
        caseEntity.setAssignedAt(LocalDateTime.now());
        if (caseEntity.getStatus() == CaseStatus.NEW || caseEntity.getStatus() == CaseStatus.QUEUED) {
            caseEntity.setStatus(CaseStatus.ASSIGNED);
        }

        // Add assignment note
        String noteContent = "Case assigned to user #" + request.getAssignedToUserId() + " by " + principal.getEmail();
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            noteContent += ". Notes: " + request.getNotes();
        }
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.COMMUNICATION)
                .content(noteContent)
                .build();
        noteRepository.save(note);

        FraudInvestigationCaseEntity updated = caseRepository.save(caseEntity);
        log.info("Assigned case #{} (ref={}) to user #{}", updated.getId(), caseReference, request.getAssignedToUserId());
        return toCaseDto(updated);
    }

    // =========================================================================
    // 5. UPDATE CASE STATUS
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto updateCaseStatus(
            Authentication authentication, Long companyId, String caseReference, UpdateCaseStatusRequest request) {

        if (request == null || request.getStatus() == null) {
            throw new ReferralValidationException("Target case status is required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        CaseStatus prevStatus = caseEntity.getStatus();
        CaseStatus targetStatus = request.getStatus();

        // Validate state transitions
        validateStatusTransition(prevStatus, targetStatus);

        caseEntity.setStatus(targetStatus);
        if (request.getPriority() != null) {
            caseEntity.setPriority(request.getPriority());
        }

        // Log transition note
        String transitionNote = "Status changed from " + prevStatus + " to " + targetStatus;
        if (request.getStatusChangeReason() != null && !request.getStatusChangeReason().isBlank()) {
            transitionNote += ". Reason: " + request.getStatusChangeReason();
        }
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(transitionNote)
                .build();
        noteRepository.save(note);

        FraudInvestigationCaseEntity updated = caseRepository.save(caseEntity);
        log.info("Transitioned case #{} (ref={}) from {} to {}", updated.getId(), caseReference, prevStatus, targetStatus);
        return toCaseDto(updated);
    }

    // =========================================================================
    // 6. ADD NOTE
    // =========================================================================

    @Override
    @Transactional
    public CaseNoteDto addNote(
            Authentication authentication, Long companyId, String caseReference, AddNoteRequest request) {

        if (request == null || request.getContent() == null || request.getContent().isBlank()) {
            throw new ReferralValidationException("Note content cannot be empty.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        FraudInvestigationNoteEntity noteEntity = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(request.getNoteType() != null ? request.getNoteType() : NoteType.ANALYSIS)
                .content(request.getContent())
                .structuredFindingsJson(request.getStructuredFindingsJson())
                .build();

        FraudInvestigationNoteEntity savedNote = noteRepository.save(noteEntity);

        // If case is ASSIGNED, start INVESTIGATING automatically
        if (caseEntity.getStatus() == CaseStatus.ASSIGNED) {
            caseEntity.setStatus(CaseStatus.INVESTIGATING);
            caseRepository.save(caseEntity);
        }

        return toNoteDto(savedNote);
    }

    // =========================================================================
    // 7. RECORD DECISION (FALSE POSITIVE, VIOLATION CONFIRMED, ETC.)
    // =========================================================================

    @Override
    @Transactional
    public CaseDecisionDto recordDecision(
            Authentication authentication, Long companyId, String caseReference, RecordDecisionRequest request) {

        if (request == null || request.getDecisionType() == null || request.getRationale() == null || request.getRationale().isBlank()) {
            throw new ReferralValidationException("Decision type and rationale are required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        String decisionRef = "FCD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FraudCaseDecisionEntity decisionEntity = FraudCaseDecisionEntity.builder()
                .investigationCase(caseEntity)
                .decisionReference(decisionRef)
                .decisionType(request.getDecisionType())
                .rationale(request.getRationale())
                .evidenceConsidered(request.getEvidenceConsidered())
                .decisionNotes(request.getDecisionNotes())
                .decidedByUserId(principal.getId())
                .build();

        FraudCaseDecisionEntity savedDecision = decisionRepository.save(decisionEntity);

        // Update case state to RESOLVED
        caseEntity.setStatus(CaseStatus.RESOLVED);
        caseEntity.setResolutionDecision(request.getDecisionType().name());
        caseEntity.setResolvedAt(LocalDateTime.now());
        caseEntity.setResolvedByUserId(principal.getId());
        caseRepository.save(caseEntity);

        // Add decision audit note
        String noteContent = "Formal resolution recorded: " + request.getDecisionType() + ". Rationale: " + request.getRationale();
        FraudInvestigationNoteEntity decisionNote = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(noteContent)
                .build();
        noteRepository.save(decisionNote);

        // Transactional referral audit event
        if (auditService != null) {
            auditService.recordSecurityOrRejectionEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_ADMIN_REVIEWED,
                    caseEntity.getReferralId(),
                    effectiveCompanyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Investigation Case Resolved as " + request.getDecisionType(),
                    request.getRationale());
        }

        log.info("Recorded decision {} on case #{} (ref={}) by user #{}",
                request.getDecisionType(), caseEntity.getId(), caseReference, principal.getId());

        return toDecisionDto(savedDecision);
    }

    // =========================================================================
    // 8. PROPOSE ENFORCEMENT ACTION
    // =========================================================================

    @Override
    @Transactional
    public EnforcementActionDto proposeEnforcement(
            Authentication authentication, Long companyId, String caseReference, ProposeEnforcementRequest request) {

        if (request == null || request.getActionType() == null || request.getTargetId() == null || request.getPolicyBasis() == null) {
            throw new ReferralValidationException("Action type, target ID, and policy basis are required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCompanyIdAndCaseReference(effectiveCompanyId, caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        String actionRef = "FEA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FraudEnforcementActionEntity enforcement = FraudEnforcementActionEntity.builder()
                .actionReference(actionRef)
                .investigationCase(caseEntity)
                .companyId(effectiveCompanyId)
                .actionType(request.getActionType())
                .scope(request.getScope() != null ? request.getScope() : EnforcementScope.REFERRAL_SUBMISSION)
                .targetId(request.getTargetId())
                .status(EnforcementStatus.PENDING_APPROVAL)
                .requiresDualControl(request.getRequiresDualControl() != null ? request.getRequiresDualControl() : true)
                .policyBasis(request.getPolicyBasis())
                .justification(request.getJustification())
                .proposerUserId(principal.getId())
                .build();

        FraudEnforcementActionEntity saved = enforcementRepository.save(enforcement);

        // Add note to case
        String noteMsg = "Enforcement proposed: " + request.getActionType() + " on target " + request.getTargetId()
                + " (Requires dual-control: " + enforcement.getRequiresDualControl() + ")";
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(noteMsg)
                .build();
        noteRepository.save(note);

        log.info("Proposed enforcement action {} (ref={}) by user #{} on case #{}",
                request.getActionType(), actionRef, principal.getId(), caseEntity.getId());

        return toEnforcementDto(saved);
    }

    // =========================================================================
    // 9. APPROVE ENFORCEMENT ACTION (DUAL-CONTROL ENFORCEMENT)
    // =========================================================================

    @Override
    @Transactional
    public EnforcementActionDto approveEnforcement(
            Authentication authentication, Long companyId, String actionReference, ApproveEnforcementRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudEnforcementActionEntity enforcement = enforcementRepository.findByCompanyIdAndActionReference(effectiveCompanyId, actionReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-ENF-404", "Enforcement action not found: " + actionReference));

        if (enforcement.getStatus() != EnforcementStatus.PROPOSED && enforcement.getStatus() != EnforcementStatus.PENDING_APPROVAL) {
            throw new ReferralValidationException("Enforcement action cannot be approved from status " + enforcement.getStatus());
        }

        // DUAL-CONTROL SEPARATION OF DUTIES VERIFICATION
        if (Boolean.TRUE.equals(enforcement.getRequiresDualControl())) {
            if (enforcement.getProposerUserId().equals(principal.getId())) {
                log.warn("Dual-control separation of duties blocked: User #{} attempted to self-approve enforcement #{}",
                        principal.getId(), actionReference);
                throw new ReferralValidationException(
                        "Dual-control violation: Proposer cannot approve their own enforcement action. " +
                        "Independent secondary authorization is required.");
            }
        }

        enforcement.setApproverUserId(principal.getId());
        enforcement.setApprovedAt(LocalDateTime.now());

        boolean executeNow = (request != null && Boolean.TRUE.equals(request.getExecuteImmediately()));
        if (executeNow) {
            enforcement.setStatus(EnforcementStatus.EXECUTED);
            enforcement.setExecutedAt(LocalDateTime.now());
            enforcement.setExecutionNotes(request != null ? request.getApprovalNotes() : "Approved and executed immediately");
        } else {
            enforcement.setStatus(EnforcementStatus.APPROVED);
        }

        FraudEnforcementActionEntity updated = enforcementRepository.save(enforcement);

        // Record audit note in parent case
        String auditMsg = "Enforcement " + updated.getActionReference() + " (" + updated.getActionType() + ") "
                + (executeNow ? "APPROVED and EXECUTED" : "APPROVED") + " by user #" + principal.getId();
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(updated.getInvestigationCase())
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(auditMsg)
                .build();
        noteRepository.save(note);

        log.info("Enforcement #{} ({}) approved by approver #{} (proposer was #{})",
                actionReference, updated.getActionType(), principal.getId(), enforcement.getProposerUserId());

        return toEnforcementDto(updated);
    }

    // =========================================================================
    // 10. REJECT ENFORCEMENT ACTION
    // =========================================================================

    @Override
    @Transactional
    public EnforcementActionDto rejectEnforcement(
            Authentication authentication, Long companyId, String actionReference, RejectEnforcementRequest request) {

        if (request == null || request.getRejectionReason() == null || request.getRejectionReason().isBlank()) {
            throw new ReferralValidationException("Rejection reason is required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudEnforcementActionEntity enforcement = enforcementRepository.findByCompanyIdAndActionReference(effectiveCompanyId, actionReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-ENF-404", "Enforcement action not found: " + actionReference));

        if (enforcement.getStatus() != EnforcementStatus.PROPOSED && enforcement.getStatus() != EnforcementStatus.PENDING_APPROVAL) {
            throw new ReferralValidationException("Cannot reject enforcement in status " + enforcement.getStatus());
        }

        enforcement.setStatus(EnforcementStatus.REJECTED);
        enforcement.setRejectionReason(request.getRejectionReason());
        FraudEnforcementActionEntity updated = enforcementRepository.save(enforcement);

        // Record audit note
        String auditMsg = "Enforcement " + updated.getActionReference() + " REJECTED by user #" + principal.getId()
                + ". Reason: " + request.getRejectionReason();
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(updated.getInvestigationCase())
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(auditMsg)
                .build();
        noteRepository.save(note);

        return toEnforcementDto(updated);
    }

    // =========================================================================
    // 11. REVOKE ENFORCEMENT ACTION
    // =========================================================================

    @Override
    @Transactional
    public EnforcementActionDto revokeEnforcement(
            Authentication authentication, Long companyId, String actionReference, RevokeEnforcementRequest request) {

        if (request == null || request.getRevocationReason() == null || request.getRevocationReason().isBlank()) {
            throw new ReferralValidationException("Revocation reason is required.");
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudEnforcementActionEntity enforcement = enforcementRepository.findByCompanyIdAndActionReference(effectiveCompanyId, actionReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-ENF-404", "Enforcement action not found: " + actionReference));

        if (enforcement.getStatus() != EnforcementStatus.APPROVED && enforcement.getStatus() != EnforcementStatus.EXECUTED) {
            throw new ReferralValidationException("Cannot revoke enforcement in status " + enforcement.getStatus());
        }

        enforcement.setStatus(EnforcementStatus.REVOKED);
        enforcement.setRevocationReason(request.getRevocationReason());
        FraudEnforcementActionEntity updated = enforcementRepository.save(enforcement);

        // Record audit note
        String auditMsg = "Enforcement " + updated.getActionReference() + " REVOKED by user #" + principal.getId()
                + ". Reason: " + request.getRevocationReason();
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(updated.getInvestigationCase())
                .authorUserId(principal.getId())
                .authorEmail(principal.getEmail())
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(auditMsg)
                .build();
        noteRepository.save(note);

        return toEnforcementDto(updated);
    }

    // =========================================================================
    // 12. GET ENFORCEMENT ACTIONS (FILTERED & PAGINATED)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<EnforcementActionDto> getEnforcementActions(
            Authentication authentication, Long companyId, EnforcementStatus status, Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        Page<FraudEnforcementActionEntity> page = (status != null)
                ? enforcementRepository.findByCompanyIdAndStatus(effectiveCompanyId, status, pageable)
                : enforcementRepository.findByCompanyId(effectiveCompanyId, pageable);

        List<EnforcementActionDto> dtos = page.getContent().stream()
                .map(this::toEnforcementDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 13. METRICS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public FraudQueueMetricsDto getMetrics(Authentication authentication, Long companyId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        long totalCases = caseRepository.countByCompanyId(effectiveCompanyId);
        long newCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.NEW);
        long queuedCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.QUEUED);
        long assignedCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.ASSIGNED);
        long investigatingCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.INVESTIGATING);
        long pendingDecisionCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.PENDING_DECISION);
        long resolvedCases = caseRepository.countByCompanyIdAndStatus(effectiveCompanyId, CaseStatus.RESOLVED);

        long openCases = newCases + queuedCases + assignedCases + investigatingCases + pendingDecisionCases;

        long criticalCases = caseRepository.countByCompanyIdAndPriority(effectiveCompanyId, CasePriority.CRITICAL);
        long highCases = caseRepository.countByCompanyIdAndPriority(effectiveCompanyId, CasePriority.HIGH);

        long totalEnforcements = enforcementRepository.countByCompanyId(effectiveCompanyId);
        long pendingEnforcements = enforcementRepository.countByCompanyIdAndStatus(effectiveCompanyId, EnforcementStatus.PENDING_APPROVAL);
        long executedEnforcements = enforcementRepository.countByCompanyIdAndStatus(effectiveCompanyId, EnforcementStatus.EXECUTED);

        Map<String, Long> statusDist = new HashMap<>();
        statusDist.put(CaseStatus.NEW.name(), newCases);
        statusDist.put(CaseStatus.QUEUED.name(), queuedCases);
        statusDist.put(CaseStatus.ASSIGNED.name(), assignedCases);
        statusDist.put(CaseStatus.INVESTIGATING.name(), investigatingCases);
        statusDist.put(CaseStatus.PENDING_DECISION.name(), pendingDecisionCases);
        statusDist.put(CaseStatus.RESOLVED.name(), resolvedCases);

        Map<String, Long> priorityDist = new HashMap<>();
        priorityDist.put(CasePriority.CRITICAL.name(), criticalCases);
        priorityDist.put(CasePriority.HIGH.name(), highCases);
        priorityDist.put(CasePriority.MEDIUM.name(), caseRepository.countByCompanyIdAndPriority(effectiveCompanyId, CasePriority.MEDIUM));
        priorityDist.put(CasePriority.LOW.name(), caseRepository.countByCompanyIdAndPriority(effectiveCompanyId, CasePriority.LOW));

        return FraudQueueMetricsDto.builder()
                .totalCases(totalCases)
                .openCases(openCases)
                .underInvestigationCases(investigatingCases)
                .pendingDecisionCases(pendingDecisionCases)
                .resolvedCases(resolvedCases)
                .criticalPriorityCases(criticalCases)
                .highPriorityCases(highCases)
                .totalEnforcementsProposed(totalEnforcements)
                .pendingEnforcementApprovals(pendingEnforcements)
                .executedEnforcements(executedEnforcements)
                .statusDistribution(statusDist)
                .priorityDistribution(priorityDist)
                .decisionDistribution(Map.of())
                .build();
    }

    // =========================================================================
    // 14. POLICIES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<FraudQueuePolicyDto> getPolicies() {
        return policyRepository.findByActiveTrue().stream()
                .map(p -> FraudQueuePolicyDto.builder()
                        .id(p.getId())
                        .policyCode(p.getPolicyCode())
                        .policyName(p.getPolicyName())
                        .description(p.getDescription())
                        .minRiskScoreThreshold(p.getMinRiskScoreThreshold())
                        .requireDualControlEnforcement(p.getRequireDualControlEnforcement())
                        .autoCaseCreationEnabled(p.getAutoCaseCreationEnabled())
                        .priorityLevel(p.getPriorityLevel())
                        .slaHours(p.getSlaHours())
                        .active(p.getActive())
                        .createdAt(p.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    private void validateStatusTransition(CaseStatus from, CaseStatus to) {
        if (from == to) return;
        boolean valid = switch (from) {
            case NEW -> (to == CaseStatus.QUEUED || to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING);
            case QUEUED -> (to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING);
            case ASSIGNED -> (to == CaseStatus.INVESTIGATING || to == CaseStatus.PENDING_DECISION);
            case INVESTIGATING -> (to == CaseStatus.PENDING_DECISION || to == CaseStatus.ASSIGNED);
            case PENDING_DECISION -> (to == CaseStatus.RESOLVED || to == CaseStatus.DISMISSED || to == CaseStatus.INVESTIGATING);
            case RESOLVED, DISMISSED -> (to == CaseStatus.REOPENED);
            case REOPENED -> (to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING);
        };
        if (!valid) {
            throw new ReferralValidationException("Illegal case status transition from " + from + " to " + to);
        }
    }

    private Long resolveAuthorizedCompanyId(
            Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null && !isPlatformAdmin) {
            TenantContextDescriptor tenantContext = tenantIsolationService.resolveTrustedTenantContext(authentication, null);
            if (tenantContext != null) {
                effectiveCompanyId = tenantContext.getTenantId();
            }
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException("Target companyId is required for platform administrators.");
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), "No active company tenant context found");
        }

        if (!isPlatformAdmin) {
            if (tenantIsolationService != null) {
                tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            }
            if (permission != null && authorizationService != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId);
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated user principal required");
        }
        return principal;
    }

    private InvestigationCaseDto toCaseDto(FraudInvestigationCaseEntity entity) {
        int alertCount = entity.getAlerts() != null ? entity.getAlerts().size() : (int) alertRepository.countByInvestigationCaseId(entity.getId());
        int noteCount = entity.getNotes() != null ? entity.getNotes().size() : (int) noteRepository.countByInvestigationCaseId(entity.getId());
        int enfCount = entity.getEnforcementActions() != null ? entity.getEnforcementActions().size() : 0;

        return InvestigationCaseDto.builder()
                .id(entity.getId())
                .caseReference(entity.getCaseReference())
                .companyId(entity.getCompanyId())
                .subjectType(entity.getSubjectType())
                .subjectId(entity.getSubjectId())
                .referralId(entity.getReferralId())
                .campaignId(entity.getCampaignId())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .assignedToUserId(entity.getAssignedToUserId())
                .assignedAt(entity.getAssignedAt())
                .investigationObjective(entity.getInvestigationObjective())
                .riskScore(entity.getRiskScore())
                .riskCategory(entity.getRiskCategory())
                .primarySignalType(entity.getPrimarySignalType())
                .resolutionDecision(entity.getResolutionDecision())
                .resolvedAt(entity.getResolvedAt())
                .resolvedByUserId(entity.getResolvedByUserId())
                .caseVersion(entity.getCaseVersion())
                .alertCount(alertCount)
                .noteCount(noteCount)
                .enforcementCount(enfCount)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CaseAlertDto toAlertDto(FraudCaseAlertEntity entity) {
        return CaseAlertDto.builder()
                .id(entity.getId())
                .caseId(entity.getInvestigationCase() != null ? entity.getInvestigationCase().getId() : null)
                .alertReference(entity.getAlertReference())
                .sourceModule(entity.getSourceModule())
                .alertType(entity.getAlertType())
                .severity(entity.getSeverity())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .evidencePayloadJson(entity.getEvidencePayloadJson())
                .signalSourceRef(entity.getSignalSourceRef())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private CaseNoteDto toNoteDto(FraudInvestigationNoteEntity entity) {
        return CaseNoteDto.builder()
                .id(entity.getId())
                .caseId(entity.getInvestigationCase() != null ? entity.getInvestigationCase().getId() : null)
                .authorUserId(entity.getAuthorUserId())
                .authorEmail(entity.getAuthorEmail())
                .noteType(entity.getNoteType())
                .content(entity.getContent())
                .structuredFindingsJson(entity.getStructuredFindingsJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private CaseDecisionDto toDecisionDto(FraudCaseDecisionEntity entity) {
        return CaseDecisionDto.builder()
                .id(entity.getId())
                .caseId(entity.getInvestigationCase() != null ? entity.getInvestigationCase().getId() : null)
                .decisionReference(entity.getDecisionReference())
                .decisionType(entity.getDecisionType())
                .rationale(entity.getRationale())
                .evidenceConsidered(entity.getEvidenceConsidered())
                .decisionNotes(entity.getDecisionNotes())
                .decidedByUserId(entity.getDecidedByUserId())
                .decidedAt(entity.getDecidedAt())
                .build();
    }

    private EnforcementActionDto toEnforcementDto(FraudEnforcementActionEntity entity) {
        return EnforcementActionDto.builder()
                .id(entity.getId())
                .actionReference(entity.getActionReference())
                .caseId(entity.getInvestigationCase() != null ? entity.getInvestigationCase().getId() : null)
                .companyId(entity.getCompanyId())
                .actionType(entity.getActionType())
                .scope(entity.getScope())
                .targetId(entity.getTargetId())
                .status(entity.getStatus())
                .requiresDualControl(entity.getRequiresDualControl())
                .policyBasis(entity.getPolicyBasis())
                .justification(entity.getJustification())
                .proposerUserId(entity.getProposerUserId())
                .proposedAt(entity.getProposedAt())
                .approverUserId(entity.getApproverUserId())
                .approvedAt(entity.getApprovedAt())
                .executedAt(entity.getExecutedAt())
                .executionNotes(entity.getExecutionNotes())
                .rejectionReason(entity.getRejectionReason())
                .revocationReason(entity.getRevocationReason())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
