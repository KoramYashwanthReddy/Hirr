package com.hyrrapp.modules.referral.superadmin.fraud.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.entity.*;
import com.hyrrapp.modules.fraudqueue.model.*;
import com.hyrrapp.modules.fraudqueue.repository.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRedemptionRecoveryCaseEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRedemptionRecoveryCaseRepository;
import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralQuarantineRecordEntity;
import com.hyrrapp.modules.referral.entity.ReferralRewardEligibilityEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.*;
import com.hyrrapp.modules.referral.superadmin.fraud.service.SuperAdminReferralFraudInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SuperAdminReferralFraudInvestigationServiceImpl implements SuperAdminReferralFraudInvestigationService {

    private final FraudInvestigationCaseRepository caseRepository;
    private final FraudCaseAlertRepository alertRepository;
    private final FraudInvestigationNoteRepository noteRepository;
    private final FraudCaseDecisionRepository decisionRepository;
    private final FraudEnforcementActionRepository enforcementRepository;

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralRewardEligibilityRepository rewardEligibilityRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final ReferralAttributionConflictRepository attributionConflictRepository;
    private final ReferralQuarantineRecordRepository quarantineRecordRepository;
    private final HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;

    // =========================================================================
    // 1. INVESTIGATION OVERVIEW METRICS
    // =========================================================================

    @Override
    public FraudQueueMetricsDto getInvestigationMetrics() {
        long totalCases = caseRepository.count();

        long newCases = caseRepository.countByStatus(CaseStatus.NEW);
        long queuedCases = caseRepository.countByStatus(CaseStatus.QUEUED);
        long assignedCases = caseRepository.countByStatus(CaseStatus.ASSIGNED);
        long investigatingCases = caseRepository.countByStatus(CaseStatus.INVESTIGATING);
        long pendingDecisionCases = caseRepository.countByStatus(CaseStatus.PENDING_DECISION);
        long resolvedCases = caseRepository.countByStatus(CaseStatus.RESOLVED) + caseRepository.countByStatus(CaseStatus.DISMISSED);

        long openCases = newCases + queuedCases + assignedCases + investigatingCases + pendingDecisionCases;
        long underInvestigation = investigatingCases + pendingDecisionCases;

        long criticalPriority = caseRepository.countByPriority(CasePriority.CRITICAL);
        long highPriority = caseRepository.countByPriority(CasePriority.HIGH);

        Map<String, Long> statusDistribution = new LinkedHashMap<>();
        for (CaseStatus status : CaseStatus.values()) {
            statusDistribution.put(status.name(), caseRepository.countByStatus(status));
        }

        Map<String, Long> priorityDistribution = new LinkedHashMap<>();
        for (CasePriority priority : CasePriority.values()) {
            priorityDistribution.put(priority.name(), caseRepository.countByPriority(priority));
        }

        Map<String, Long> decisionDistribution = new LinkedHashMap<>();
        for (DecisionType type : DecisionType.values()) {
            decisionDistribution.put(type.name(), 0L);
        }
        for (FraudCaseDecisionEntity decision : decisionRepository.findAll()) {
            if (decision.getDecisionType() != null) {
                String key = decision.getDecisionType().name();
                decisionDistribution.put(key, decisionDistribution.getOrDefault(key, 0L) + 1L);
            }
        }

        return FraudQueueMetricsDto.builder()
                .totalCases(totalCases)
                .openCases(openCases)
                .underInvestigationCases(underInvestigation)
                .pendingDecisionCases(pendingDecisionCases)
                .resolvedCases(resolvedCases)
                .criticalPriorityCases(criticalPriority)
                .highPriorityCases(highPriority)
                .totalEnforcementsProposed(enforcementRepository.count())
                .pendingEnforcementApprovals(enforcementRepository.countByStatus(EnforcementStatus.PROPOSED))
                .executedEnforcements(enforcementRepository.countByStatus(EnforcementStatus.EXECUTED))
                .statusDistribution(statusDistribution)
                .priorityDistribution(priorityDistribution)
                .decisionDistribution(decisionDistribution)
                .build();
    }

    // =========================================================================
    // 2. SEARCH & PAGINATE CASES
    // =========================================================================

    @Override
    public Page<InvestigationCaseDto> searchCases(
            CaseStatus status,
            CasePriority priority,
            String riskCategory,
            String query,
            Long companyId,
            Pageable pageable) {

        String queryPattern = (query != null && !query.isBlank()) ? "%" + query.trim().toLowerCase() + "%" : null;

        Page<FraudInvestigationCaseEntity> page = caseRepository.searchCases(
                companyId, status, priority, riskCategory, queryPattern, pageable);

        List<InvestigationCaseDto> dtos = page.getContent().stream()
                .map(this::toCaseDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 3. CASE DETAIL
    // =========================================================================

    @Override
    public InvestigationCaseDetailDto getCaseDetail(String caseReference) {
        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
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
    // 4. EVIDENCE DOSSIER
    // =========================================================================

    @Override
    public CaseEvidenceDossierDto getCaseEvidenceDossier(String caseReference) {
        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        CaseEvidenceDossierDto.CaseEvidenceDossierDtoBuilder dossier = CaseEvidenceDossierDto.builder()
                .caseReference(caseEntity.getCaseReference())
                .companyId(caseEntity.getCompanyId())
                .subjectType(caseEntity.getSubjectType() != null ? caseEntity.getSubjectType().name() : null)
                .subjectId(caseEntity.getSubjectId())
                .priority(caseEntity.getPriority() != null ? caseEntity.getPriority().name() : null)
                .status(caseEntity.getStatus() != null ? caseEntity.getStatus().name() : null)
                .riskScore(caseEntity.getRiskScore())
                .riskCategory(caseEntity.getRiskCategory());

        List<CaseEvidenceDossierDto.DetectedRiskSignalDto> detectedSignals = new ArrayList<>();

        if (caseEntity.getReferralId() != null) {
            referralSubmissionRepository.findById(caseEntity.getReferralId()).ifPresent(referral -> {
                String campaignCode = null;
                if (referral.getCampaignId() != null) {
                    campaignCode = referralCampaignRepository.findById(referral.getCampaignId())
                            .map(ReferralCampaignEntity::getCampaignCode)
                            .orElse(null);
                }

                // Anonymized candidate display (no email/phone)
                String maskedCandidate = "Candidate #" + referral.getId();
                if (referral.getCandidateFirstName() != null) {
                    maskedCandidate = referral.getCandidateFirstName() + " " +
                            (referral.getCandidateLastName() != null && !referral.getCandidateLastName().isEmpty()
                                    ? referral.getCandidateLastName().substring(0, 1) + "."
                                    : "");
                }

                dossier.referralEvidence(CaseEvidenceDossierDto.ReferralEvidenceDto.builder()
                        .referralId(referral.getId())
                        .companyId(referral.getCompanyId())
                        .campaignId(referral.getCampaignId())
                        .campaignCode(campaignCode)
                        .jobId(referral.getJobId())
                        .candidateMaskedName(maskedCandidate)
                        .submissionStatus(referral.getSubmissionStatus() != null ? referral.getSubmissionStatus().name() : null)
                        .lifecycleStatus(referral.getLifecycleStatus() != null ? referral.getLifecycleStatus().name() : null)
                        .eligibilityStatus(referral.getEligibilityStatus() != null ? referral.getEligibilityStatus().name() : null)
                        .submittedAt(referral.getSubmittedAt())
                        .build());

                // Reward Eligibility Evidence
                rewardEligibilityRepository.findByReferralSubmissionId(referral.getId()).ifPresent(reward -> {
                    dossier.rewardEligibilityEvidence(CaseEvidenceDossierDto.RewardEligibilityEvidenceDto.builder()
                            .rewardEligibilityId(reward.getId())
                            .rewardStatus(reward.getRewardStatus() != null ? reward.getRewardStatus().name() : null)
                            .bountyAmount(reward.getBountyAmount())
                            .currency(reward.getCurrency())
                            .isHired(reward.getIsHired())
                            .isProbationPassed(reward.getIsProbationPassed())
                            .earlyResigned(reward.getEarlyResigned())
                            .hiredAt(reward.getHiredAt())
                            .resignationDate(reward.getResignationDate())
                            .qualificationNotes(reward.getQualificationNotes())
                            .build());

                    // Check for ineligible reward claim signal
                    if ((reward.getRewardStatus() == RewardEligibilityStatus.REWARD_SETTLED
                            || reward.getRewardStatus() == RewardEligibilityStatus.MILESTONE_SATISFIED)
                            && Boolean.FALSE.equals(reward.getIsHired())) {
                        detectedSignals.add(CaseEvidenceDossierDto.DetectedRiskSignalDto.builder()
                                .signalCode("INELIGIBLE_REWARD_CLAIM")
                                .title("Reward Settled Without Hiring Milestone")
                                .description("Reward is marked settled but hiring milestone was not recorded as completed.")
                                .severity("HIGH")
                                .neutralLabel("Needs Review")
                                .authoritativeSource("referral_reward_eligibilities")
                                .detectedCondition("reward_status = REWARD_SETTLED AND is_hired = false")
                                .build());
                    }
                });

                // Authoritative Ledger Evidence
                List<HirrCreditLedgerTransactionEntity> ledgerTxs = ledgerTransactionRepository.findByReferralSubmissionId(referral.getId());
                List<CaseEvidenceDossierDto.LedgerTransactionEvidenceDto> ledgerDtos = ledgerTxs.stream()
                        .map(tx -> CaseEvidenceDossierDto.LedgerTransactionEvidenceDto.builder()
                                .transactionReference(tx.getTransactionReference())
                                .transactionType(tx.getTransactionType() != null ? tx.getTransactionType().name() : null)
                                .creditQuantity(tx.getCreditQuantity())
                                .unit("HC")
                                .accountPositionId(tx.getAccountPositionId())
                                .createdAt(tx.getCreatedAt())
                                .build())
                        .collect(Collectors.toList());
                dossier.ledgerTransactions(ledgerDtos);

                // Attribution Conflicts Evidence
                List<ReferralAttributionConflictEntity> conflicts = attributionConflictRepository.findByCandidateEmail(referral.getCandidateEmail());
                List<CaseEvidenceDossierDto.AttributionConflictEvidenceDto> conflictDtos = conflicts.stream()
                        .map(c -> CaseEvidenceDossierDto.AttributionConflictEvidenceDto.builder()
                                .conflictId(c.getId())
                                .classification(c.getConflictClassification() != null ? c.getConflictClassification().name() : null)
                                .status(c.getStatus() != null ? c.getStatus().name() : null)
                                .existingReferrerUserId(c.getExistingReferrerUserId())
                                .competingReferrerUserId(c.getCompetingReferrerUserId())
                                .competingTokenId(c.getCompetingTokenId())
                                .createdAt(c.getCreatedAt())
                                .build())
                        .collect(Collectors.toList());
                dossier.attributionConflicts(conflictDtos);
                if (!conflicts.isEmpty()) {
                    detectedSignals.add(CaseEvidenceDossierDto.DetectedRiskSignalDto.builder()
                            .signalCode("ATTRIBUTION_CONFLICT")
                            .title("Candidate Attribution Conflict Detected")
                            .description("Candidate was referred by multiple individuals or has competing link attributions.")
                            .severity("MEDIUM")
                            .neutralLabel("Attribution Conflict")
                            .authoritativeSource("referral_attribution_conflicts")
                            .detectedCondition("conflicts_count > 0")
                            .build());
                }

                // Quarantine Defects Evidence
                List<ReferralQuarantineRecordEntity> quarantines = quarantineRecordRepository.findByEntityTypeAndRecordId("REFERRAL_SUBMISSION", referral.getId());
                List<CaseEvidenceDossierDto.QuarantineDefectEvidenceDto> quarDtos = quarantines.stream()
                        .map(q -> CaseEvidenceDossierDto.QuarantineDefectEvidenceDto.builder()
                                .quarantineUuid(q.getQuarantineUuid())
                                .defectCategory(q.getDefectCategory() != null ? q.getDefectCategory().name() : null)
                                .defectDescription(q.getDefectDescription())
                                .remediationStatus(q.getRemediationStatus() != null ? q.getRemediationStatus().name() : null)
                                .quarantinedAt(q.getQuarantinedAt())
                                .build())
                        .collect(Collectors.toList());
                dossier.quarantineDefects(quarDtos);
                if (!quarantines.isEmpty()) {
                    detectedSignals.add(CaseEvidenceDossierDto.DetectedRiskSignalDto.builder()
                            .signalCode("DATA_INTEGRITY_DEFECT")
                            .title("Data Integrity Defect Quarantined")
                            .description("Referral data record failed integrity verification and was placed in quarantine.")
                            .severity("MEDIUM")
                            .neutralLabel("Quarantined Defect")
                            .authoritativeSource("referral_quarantine_records")
                            .detectedCondition("quarantine_records_count > 0")
                            .build());
                }
            });
        }

        // Recovery cases for company
        if (caseEntity.getCompanyId() != null) {
            List<CaseEvidenceDossierDto.RecoveryCaseEvidenceDto> recoveryDtos = recoveryCaseRepository
                    .findByCompanyIdOrderByUpdatedAtDesc(caseEntity.getCompanyId(), Pageable.ofSize(10))
                    .map(r -> CaseEvidenceDossierDto.RecoveryCaseEvidenceDto.builder()
                            .caseReference(r.getCaseReference())
                            .workflowType(r.getWorkflowType() != null ? r.getWorkflowType().name() : null)
                            .recoveryState(r.getRecoveryState() != null ? r.getRecoveryState().name() : null)
                            .expectedCredits(r.getExpectedCredits())
                            .failureClassification(r.getFailureClassification() != null ? r.getFailureClassification().name() : null)
                            .lastFailureCode(r.getLastFailureCode())
                            .build())
                    .getContent();
            dossier.recoveryCases(recoveryDtos);
        }

        dossier.detectedRiskSignals(detectedSignals);
        return dossier.build();
    }

    // =========================================================================
    // 5. CREATE CASE
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto createCase(CreateCaseRequest request, Authentication authentication) {
        if (request == null) {
            throw new ReferralValidationException("CreateCaseRequest cannot be null.");
        }

        Long companyId = request.getCompanyId() != null ? request.getCompanyId() : 0L;
        String caseRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        FraudInvestigationCaseEntity entity = FraudInvestigationCaseEntity.builder()
                .caseReference(caseRef)
                .companyId(companyId)
                .subjectType(request.getSubjectType() != null ? request.getSubjectType() : SubjectType.REFERRAL_SUBMISSION)
                .subjectId(request.getSubjectId() != null ? request.getSubjectId() : "REF-" + request.getReferralId())
                .referralId(request.getReferralId())
                .campaignId(request.getCampaignId())
                .priority(request.getPriority() != null ? request.getPriority() : CasePriority.MEDIUM)
                .status(CaseStatus.NEW)
                .investigationObjective(request.getInvestigationObjective() != null
                        ? request.getInvestigationObjective()
                        : "Operational anomaly investigation")
                .riskScore(request.getRiskScore() != null ? request.getRiskScore() : 25)
                .riskCategory(request.getRiskCategory() != null ? request.getRiskCategory() : "MEDIUM")
                .primarySignalType(request.getPrimarySignalType() != null ? request.getPrimarySignalType() : "ANOMALY_FLAG")
                .build();

        FraudInvestigationCaseEntity saved = caseRepository.save(entity);

        if (request.getInitialAlerts() != null && !request.getInitialAlerts().isEmpty()) {
            for (CreateCaseRequest.CreateAlertRequest alertReq : request.getInitialAlerts()) {
                String alertRef = "FCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                FraudCaseAlertEntity alertEntity = FraudCaseAlertEntity.builder()
                        .investigationCase(saved)
                        .alertReference(alertRef)
                        .sourceModule(alertReq.getSourceModule() != null ? alertReq.getSourceModule() : "SUPERADMIN_CONSOLE")
                        .alertType(alertReq.getAlertType() != null ? alertReq.getAlertType() : "OPERATIONAL_ANOMALY")
                        .severity(alertReq.getSeverity() != null ? alertReq.getSeverity() : "MEDIUM")
                        .title(alertReq.getTitle() != null ? alertReq.getTitle() : "Flagged Investigation Anomaly")
                        .description(alertReq.getDescription())
                        .evidencePayloadJson(alertReq.getEvidencePayloadJson())
                        .signalSourceRef(alertReq.getSignalSourceRef())
                        .build();
                alertRepository.save(alertEntity);
                saved.getAlerts().add(alertEntity);
            }
        }

        log.info("SuperAdmin created fraud investigation case ref={} (referralId={})", caseRef, request.getReferralId());
        return toCaseDto(saved);
    }

    // =========================================================================
    // 6. ASSIGN CASE
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto assignCase(String caseReference, AdminAssignCaseRequest request, Authentication authentication) {
        if (request == null || request.getAssignedToUserId() == null) {
            throw new ReferralValidationException("Assigned user ID is required.");
        }

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        caseEntity.setAssignedToUserId(request.getAssignedToUserId());
        caseEntity.setAssignedAt(LocalDateTime.now());
        if (caseEntity.getStatus() == CaseStatus.NEW || caseEntity.getStatus() == CaseStatus.QUEUED) {
            caseEntity.setStatus(CaseStatus.ASSIGNED);
        }

        // Add note recording assignment
        String noteContent = "Case assigned to reviewer ID #" + request.getAssignedToUserId();
        if (request.getAssignmentNotes() != null && !request.getAssignmentNotes().isBlank()) {
            noteContent += ". Notes: " + request.getAssignmentNotes();
        }

        UserPrincipal principal = extractPrincipal(authentication);
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal != null && principal.getId() != null ? principal.getId() : 0L)
                .authorEmail(principal != null ? principal.getEmail() : "superadmin@hyrrapp.com")
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(noteContent)
                .build();
        noteRepository.save(note);
        caseEntity.getNotes().add(note);

        FraudInvestigationCaseEntity updated = caseRepository.save(caseEntity);
        log.info("Assigned case ref={} to user #{}", caseReference, request.getAssignedToUserId());
        return toCaseDto(updated);
    }

    // =========================================================================
    // 7. UPDATE CASE STATUS
    // =========================================================================

    @Override
    @Transactional
    public InvestigationCaseDto updateCaseStatus(String caseReference, AdminUpdateCaseStatusRequest request, Authentication authentication) {
        if (request == null || request.getNewStatus() == null) {
            throw new ReferralValidationException("Target case status is required.");
        }

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        CaseStatus oldStatus = caseEntity.getStatus();
        CaseStatus newStatus = request.getNewStatus();

        validateStatusTransition(oldStatus, newStatus);
        caseEntity.setStatus(newStatus);

        // Add note recording transition
        UserPrincipal principal = extractPrincipal(authentication);
        String noteText = String.format("Status transitioned from %s to %s. Reason: %s",
                oldStatus, newStatus, request.getReason());

        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal != null && principal.getId() != null ? principal.getId() : 0L)
                .authorEmail(principal != null ? principal.getEmail() : "superadmin@hyrrapp.com")
                .noteType(NoteType.SYSTEM_AUDIT)
                .content(noteText)
                .build();
        noteRepository.save(note);
        caseEntity.getNotes().add(note);

        FraudInvestigationCaseEntity updated = caseRepository.save(caseEntity);
        log.info("Updated case ref={} status from {} to {}", caseReference, oldStatus, newStatus);
        return toCaseDto(updated);
    }

    // =========================================================================
    // 8. ADD INVESTIGATION NOTE
    // =========================================================================

    @Override
    @Transactional
    public CaseNoteDto addNote(String caseReference, String content, NoteType noteType, Authentication authentication) {
        if (content == null || content.isBlank()) {
            throw new ReferralValidationException("Note content cannot be blank.");
        }

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        UserPrincipal principal = extractPrincipal(authentication);
        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .investigationCase(caseEntity)
                .authorUserId(principal != null && principal.getId() != null ? principal.getId() : 0L)
                .authorEmail(principal != null ? principal.getEmail() : "superadmin@hyrrapp.com")
                .noteType(noteType != null ? noteType : NoteType.ANALYSIS)
                .content(content)
                .build();

        FraudInvestigationNoteEntity saved = noteRepository.save(note);
        caseEntity.getNotes().add(saved);

        // Transition from ASSIGNED to INVESTIGATING on first analysis note
        if (caseEntity.getStatus() == CaseStatus.ASSIGNED) {
            caseEntity.setStatus(CaseStatus.INVESTIGATING);
            caseRepository.save(caseEntity);
        }

        return toNoteDto(saved);
    }

    // =========================================================================
    // 9. RECORD DECISION & RESOLVE
    // =========================================================================

    @Override
    @Transactional
    public CaseDecisionDto recordDecision(String caseReference, AdminResolveCaseRequest request, Authentication authentication) {
        if (request == null || request.getDecisionType() == null || request.getRationale() == null || request.getRationale().isBlank()) {
            throw new ReferralValidationException("Decision type and rationale are required.");
        }

        FraudInvestigationCaseEntity caseEntity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-CASE-404", "Investigation case not found: " + caseReference));

        UserPrincipal principal = extractPrincipal(authentication);
        String decRef = "FCD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        FraudCaseDecisionEntity decision = FraudCaseDecisionEntity.builder()
                .investigationCase(caseEntity)
                .decisionReference(decRef)
                .decisionType(request.getDecisionType())
                .rationale(request.getRationale())
                .evidenceConsidered(request.getEvidenceConsidered())
                .decisionNotes(request.getDecisionNotes())
                .decidedByUserId(principal != null && principal.getId() != null ? principal.getId() : 0L)
                .build();

        FraudCaseDecisionEntity saved = decisionRepository.save(decision);
        caseEntity.getDecisions().add(saved);

        // Update case resolution fields
        caseEntity.setResolutionDecision(request.getDecisionType().name());
        caseEntity.setResolvedAt(LocalDateTime.now());
        caseEntity.setResolvedByUserId(principal != null && principal.getId() != null ? principal.getId() : 0L);

        // Map resolution status & execute safe post-investigation state adjustments (Module 100)
        if (request.getDecisionType() == DecisionType.POLICY_VIOLATION_CONFIRMED) {
            caseEntity.setStatus(CaseStatus.RESOLVED);
            if (caseEntity.getReferralId() != null) {
                referralSubmissionRepository.findById(caseEntity.getReferralId()).ifPresent(sub -> {
                    sub.setEligibilityStatus(com.hyrrapp.modules.referral.model.ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET);
                    sub.setSubmissionStatus(com.hyrrapp.modules.referral.model.ReferralStatus.DISQUALIFIED);
                    sub.setDisqualificationReason("Confirmed Policy Violation in Fraud Investigation Case " + caseEntity.getCaseReference());
                    sub.setLifecycleStatus(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState.DISQUALIFIED);
                    referralSubmissionRepository.save(sub);
                    log.info("Disqualified referral submission #{} based on fraud decision ref={}", sub.getId(), decRef);
                });
            }
        } else if (request.getDecisionType() == DecisionType.FALSE_POSITIVE || request.getDecisionType() == DecisionType.NO_ACTION_REQUIRED) {
            caseEntity.setStatus(CaseStatus.DISMISSED);
            if (caseEntity.getReferralId() != null) {
                referralSubmissionRepository.findById(caseEntity.getReferralId()).ifPresent(sub -> {
                    if (sub.getEligibilityStatus() == com.hyrrapp.modules.referral.model.ReferralEligibilityStatus.INELIGIBLE_TERMS_UNMET) {
                        sub.setEligibilityStatus(com.hyrrapp.modules.referral.model.ReferralEligibilityStatus.ELIGIBLE);
                        sub.setSubmissionStatus(com.hyrrapp.modules.referral.model.ReferralStatus.SUBMITTED);
                        sub.setDisqualificationReason(null);
                        referralSubmissionRepository.save(sub);
                        log.info("Restored referral submission #{} eligibility based on false positive decision ref={}", sub.getId(), decRef);
                    }
                });
            }
        } else {
            caseEntity.setStatus(CaseStatus.RESOLVED);
        }

        caseRepository.save(caseEntity);
        log.info("Recorded decision ref={} for case ref={} with type={}", decRef, caseReference, request.getDecisionType());
        return toDecisionDto(saved);
    }

    // =========================================================================
    // 10. DETERMINISTIC RISK DETECTION SWEEP
    // =========================================================================

    @Override
    @Transactional
    public RiskDetectionSweepResultDto runDeterministicRiskDetectionSweep(Authentication authentication) {
        log.info("Starting deterministic referral risk detection sweep...");

        long scannedCount = 0;
        long flaggedCount = 0;
        long createdCount = 0;
        long skippedCount = 0;
        Map<String, Long> signalCounts = new LinkedHashMap<>();

        // 1. Quarantined Data Defects
        List<ReferralQuarantineRecordEntity> quarantines = quarantineRecordRepository.findByRemediationStatus(ReferralRemediationStatus.UNRESOLVED);
        for (ReferralQuarantineRecordEntity q : quarantines) {
            scannedCount++;
            if ("REFERRAL_SUBMISSION".equalsIgnoreCase(q.getEntityType()) && q.getRecordId() != null) {
                Long referralId = q.getRecordId();
                flaggedCount++;
                signalCounts.put("DATA_INTEGRITY_DEFECT", signalCounts.getOrDefault("DATA_INTEGRITY_DEFECT", 0L) + 1L);

                boolean exists = caseRepository.existsByReferralIdAndStatusNotIn(referralId, List.of(CaseStatus.RESOLVED, CaseStatus.DISMISSED));
                if (exists) {
                    skippedCount++;
                } else {
                    createAutomatedCase(referralId, q.getCompanyId(),
                            "DATA_INTEGRITY_DEFECT",
                            "Data Integrity Defect Quarantined: " + q.getDefectCategory(),
                            q.getDefectDescription(),
                            CasePriority.HIGH, 60, "MEDIUM");
                    createdCount++;
                }
            }
        }

        // 2. Pending Attribution Conflicts
        List<ReferralAttributionConflictEntity> conflicts = attributionConflictRepository.findByStatus(ConflictStatus.PENDING_REVIEW);
        for (ReferralAttributionConflictEntity conflict : conflicts) {
            scannedCount++;
            flaggedCount++;
            signalCounts.put("ATTRIBUTION_CONFLICT", signalCounts.getOrDefault("ATTRIBUTION_CONFLICT", 0L) + 1L);

            boolean exists = caseRepository.existsByReferralIdAndStatusNotIn(conflict.getAttributionId(), List.of(CaseStatus.RESOLVED, CaseStatus.DISMISSED));
            if (exists) {
                skippedCount++;
            } else {
                createAutomatedCase(conflict.getAttributionId(), conflict.getCompanyId(),
                        "ATTRIBUTION_CONFLICT",
                        "Candidate Attribution Conflict: " + conflict.getConflictClassification(),
                        "Competing referrers detected. Existing referrer #" + conflict.getExistingReferrerUserId()
                                + " vs Competing #" + conflict.getCompetingReferrerUserId(),
                        CasePriority.MEDIUM, 45, "MEDIUM");
                createdCount++;
            }
        }

        // 3. Failed Credit Redemption Recovery Cases
        List<HirrCreditRedemptionRecoveryCaseEntity> recoveryCases = recoveryCaseRepository.findByRecoveryState(CreditRedemptionRecoveryState.FAILED);
        for (HirrCreditRedemptionRecoveryCaseEntity rec : recoveryCases) {
            scannedCount++;
            flaggedCount++;
            signalCounts.put("FAILED_REDEMPTION_RECOVERY", signalCounts.getOrDefault("FAILED_REDEMPTION_RECOVERY", 0L) + 1L);

            String subjectId = "RECOVERY-" + rec.getCaseReference();
            Optional<FraudInvestigationCaseEntity> existing = caseRepository.findByCaseReference(rec.getCaseReference());
            if (existing.isPresent()) {
                skippedCount++;
            } else {
                String caseRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                        .caseReference(caseRef)
                        .companyId(rec.getCompanyId() != null ? rec.getCompanyId() : 0L)
                        .subjectType(SubjectType.USER_ACCOUNT)
                        .subjectId(subjectId)
                        .priority(CasePriority.HIGH)
                        .status(CaseStatus.NEW)
                        .investigationObjective("Redemption recovery failure: " + rec.getFailureClassification())
                        .riskScore(70)
                        .riskCategory("HIGH")
                        .primarySignalType("FAILED_REDEMPTION_RECOVERY")
                        .build();

                FraudInvestigationCaseEntity saved = caseRepository.save(caseEntity);
                FraudCaseAlertEntity alert = FraudCaseAlertEntity.builder()
                        .investigationCase(saved)
                        .alertReference("FCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .sourceModule("REDEMPTION_RECOVERY")
                        .alertType("REDEMPTION_FAILED")
                        .severity("HIGH")
                        .title("Credit Redemption Recovery Stalled")
                        .description("Workflow " + rec.getWorkflowType() + " failed with code " + rec.getLastFailureCode())
                        .signalSourceRef(rec.getCaseReference())
                        .build();
                alertRepository.save(alert);
                createdCount++;
            }
        }

        String summary = String.format("Deterministic detection sweep completed. Scanned %d records, identified %d anomalies, created %d new cases, skipped %d existing cases.",
                scannedCount, flaggedCount, createdCount, skippedCount);

        log.info(summary);
        return RiskDetectionSweepResultDto.builder()
                .scannedReferralsCount(scannedCount)
                .flaggedAnomaliesCount(flaggedCount)
                .newCasesCreatedCount(createdCount)
                .existingCasesSkippedCount(skippedCount)
                .summary(summary)
                .detectedSignalsSummary(signalCounts)
                .build();
    }

    private void createAutomatedCase(Long referralId, Long companyId, String signalType, String title, String description,
                                     CasePriority priority, int riskScore, String riskCategory) {
        String caseRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .caseReference(caseRef)
                .companyId(companyId != null ? companyId : 0L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-" + referralId)
                .referralId(referralId)
                .priority(priority)
                .status(CaseStatus.NEW)
                .investigationObjective(title)
                .riskScore(riskScore)
                .riskCategory(riskCategory)
                .primarySignalType(signalType)
                .build();

        FraudInvestigationCaseEntity saved = caseRepository.save(caseEntity);

        FraudCaseAlertEntity alert = FraudCaseAlertEntity.builder()
                .investigationCase(saved)
                .alertReference("FCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .sourceModule("DETERMINISTIC_DETECTOR")
                .alertType(signalType)
                .severity(priority.name())
                .title(title)
                .description(description)
                .signalSourceRef("REF-" + referralId)
                .build();
        alertRepository.save(alert);
    }

    // =========================================================================
    // STATE TRANSITIONS & VALIDATION
    // =========================================================================

    private void validateStatusTransition(CaseStatus from, CaseStatus to) {
        if (from == to) return;
        boolean valid = switch (from) {
            case NEW -> (to == CaseStatus.QUEUED || to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING || to == CaseStatus.DISMISSED);
            case QUEUED -> (to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING || to == CaseStatus.DISMISSED);
            case ASSIGNED -> (to == CaseStatus.INVESTIGATING || to == CaseStatus.PENDING_DECISION || to == CaseStatus.DISMISSED);
            case INVESTIGATING -> (to == CaseStatus.PENDING_DECISION || to == CaseStatus.ASSIGNED || to == CaseStatus.DISMISSED);
            case PENDING_DECISION -> (to == CaseStatus.RESOLVED || to == CaseStatus.DISMISSED || to == CaseStatus.INVESTIGATING);
            case RESOLVED, DISMISSED -> (to == CaseStatus.REOPENED);
            case REOPENED -> (to == CaseStatus.ASSIGNED || to == CaseStatus.INVESTIGATING);
        };
        if (!valid) {
            throw new ReferralValidationException("Illegal case status transition from " + from + " to " + to);
        }
    }

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        return null;
    }

    // =========================================================================
    // DTO MAPPERS
    // =========================================================================

    private InvestigationCaseDto toCaseDto(FraudInvestigationCaseEntity e) {
        if (e == null) return null;
        int alertCount = e.getAlerts() != null ? e.getAlerts().size() : (int) alertRepository.countByInvestigationCaseId(e.getId());
        int noteCount = e.getNotes() != null ? e.getNotes().size() : (int) noteRepository.countByInvestigationCaseId(e.getId());
        int enforcementCount = e.getEnforcementActions() != null ? e.getEnforcementActions().size() : 0;

        return InvestigationCaseDto.builder()
                .id(e.getId())
                .caseReference(e.getCaseReference())
                .companyId(e.getCompanyId())
                .subjectType(e.getSubjectType())
                .subjectId(e.getSubjectId())
                .referralId(e.getReferralId())
                .campaignId(e.getCampaignId())
                .priority(e.getPriority())
                .status(e.getStatus())
                .assignedToUserId(e.getAssignedToUserId())
                .assignedAt(e.getAssignedAt())
                .investigationObjective(e.getInvestigationObjective())
                .riskScore(e.getRiskScore())
                .riskCategory(e.getRiskCategory())
                .primarySignalType(e.getPrimarySignalType())
                .resolutionDecision(e.getResolutionDecision())
                .resolvedAt(e.getResolvedAt())
                .resolvedByUserId(e.getResolvedByUserId())
                .caseVersion(e.getCaseVersion())
                .alertCount(alertCount)
                .noteCount(noteCount)
                .enforcementCount(enforcementCount)
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private CaseAlertDto toAlertDto(FraudCaseAlertEntity a) {
        return CaseAlertDto.builder()
                .id(a.getId())
                .alertReference(a.getAlertReference())
                .sourceModule(a.getSourceModule())
                .alertType(a.getAlertType())
                .severity(a.getSeverity())
                .title(a.getTitle())
                .description(a.getDescription())
                .evidencePayloadJson(a.getEvidencePayloadJson())
                .signalSourceRef(a.getSignalSourceRef())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private CaseNoteDto toNoteDto(FraudInvestigationNoteEntity n) {
        return CaseNoteDto.builder()
                .id(n.getId())
                .authorUserId(n.getAuthorUserId())
                .authorEmail(n.getAuthorEmail())
                .noteType(n.getNoteType())
                .content(n.getContent())
                .structuredFindingsJson(n.getStructuredFindingsJson())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private CaseDecisionDto toDecisionDto(FraudCaseDecisionEntity d) {
        return CaseDecisionDto.builder()
                .id(d.getId())
                .decisionReference(d.getDecisionReference())
                .decisionType(d.getDecisionType())
                .rationale(d.getRationale())
                .evidenceConsidered(d.getEvidenceConsidered())
                .decisionNotes(d.getDecisionNotes())
                .decidedByUserId(d.getDecidedByUserId())
                .decidedAt(d.getDecidedAt())
                .build();
    }

    private EnforcementActionDto toEnforcementDto(FraudEnforcementActionEntity e) {
        return EnforcementActionDto.builder()
                .id(e.getId())
                .actionReference(e.getActionReference())
                .caseId(e.getInvestigationCase() != null ? e.getInvestigationCase().getId() : null)
                .companyId(e.getCompanyId())
                .actionType(e.getActionType())
                .scope(e.getScope())
                .status(e.getStatus())
                .targetId(e.getTargetId())
                .proposerUserId(e.getProposerUserId())
                .proposedAt(e.getProposedAt())
                .approverUserId(e.getApproverUserId())
                .approvedAt(e.getApprovedAt())
                .justification(e.getJustification())
                .policyBasis(e.getPolicyBasis())
                .requiresDualControl(e.getRequiresDualControl())
                .executedAt(e.getExecutedAt())
                .executionNotes(e.getExecutionNotes())
                .rejectionReason(e.getRejectionReason())
                .revocationReason(e.getRevocationReason())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
