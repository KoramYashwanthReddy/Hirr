package com.hyrrapp.modules.referral.superadmin.fraud.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.entity.*;
import com.hyrrapp.modules.fraudqueue.model.*;
import com.hyrrapp.modules.fraudqueue.repository.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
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
import com.hyrrapp.modules.referral.model.ReferralDefectCategory;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.*;
import com.hyrrapp.modules.referral.superadmin.fraud.service.impl.SuperAdminReferralFraudInvestigationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 83: Super Admin Referral Fraud Investigation Service Tests")
class SuperAdminReferralFraudInvestigationServiceTest {

    @Mock
    private FraudInvestigationCaseRepository caseRepository;

    @Mock
    private FraudCaseAlertRepository alertRepository;

    @Mock
    private FraudInvestigationNoteRepository noteRepository;

    @Mock
    private FraudCaseDecisionRepository decisionRepository;

    @Mock
    private FraudEnforcementActionRepository enforcementRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private ReferralRewardEligibilityRepository rewardEligibilityRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private ReferralAttributionConflictRepository attributionConflictRepository;

    @Mock
    private ReferralQuarantineRecordRepository quarantineRecordRepository;

    @Mock
    private HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;

    @InjectMocks
    private SuperAdminReferralFraudInvestigationServiceImpl investigationService;

    private Authentication auth;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("Should return accurate investigation metrics breakdown")
    void shouldReturnAccurateMetrics() {
        when(caseRepository.count()).thenReturn(30L);
        when(caseRepository.countByStatus(CaseStatus.NEW)).thenReturn(5L);
        when(caseRepository.countByStatus(CaseStatus.QUEUED)).thenReturn(3L);
        when(caseRepository.countByStatus(CaseStatus.ASSIGNED)).thenReturn(4L);
        when(caseRepository.countByStatus(CaseStatus.INVESTIGATING)).thenReturn(6L);
        when(caseRepository.countByStatus(CaseStatus.PENDING_DECISION)).thenReturn(2L);
        when(caseRepository.countByStatus(CaseStatus.RESOLVED)).thenReturn(8L);
        when(caseRepository.countByStatus(CaseStatus.DISMISSED)).thenReturn(2L);

        when(caseRepository.countByPriority(CasePriority.CRITICAL)).thenReturn(3L);
        when(caseRepository.countByPriority(CasePriority.HIGH)).thenReturn(7L);
        when(enforcementRepository.count()).thenReturn(5L);
        when(enforcementRepository.countByStatus(EnforcementStatus.PROPOSED)).thenReturn(1L);
        when(enforcementRepository.countByStatus(EnforcementStatus.EXECUTED)).thenReturn(4L);

        FraudQueueMetricsDto metrics = investigationService.getInvestigationMetrics();

        assertThat(metrics).isNotNull();
        assertThat(metrics.getTotalCases()).isEqualTo(30L);
        assertThat(metrics.getOpenCases()).isEqualTo(20L); // 5+3+4+6+2
        assertThat(metrics.getUnderInvestigationCases()).isEqualTo(8L); // 6+2
        assertThat(metrics.getResolvedCases()).isEqualTo(10L); // 8+2
        assertThat(metrics.getCriticalPriorityCases()).isEqualTo(3L);
        assertThat(metrics.getHighPriorityCases()).isEqualTo(7L);
    }

    @Test
    @DisplayName("Should search cases with pagination")
    void shouldSearchCases() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-200")
                .priority(CasePriority.HIGH)
                .status(CaseStatus.NEW)
                .riskScore(70)
                .riskCategory("HIGH")
                .build();

        when(caseRepository.searchCases(eq(10L), eq(CaseStatus.NEW), eq(CasePriority.HIGH), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(caseEntity), PageRequest.of(0, 10), 1));

        Page<InvestigationCaseDto> result = investigationService.searchCases(
                CaseStatus.NEW, CasePriority.HIGH, null, null, 10L, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCaseReference()).isEqualTo("FRC-100");
    }

    @Test
    @DisplayName("Should retrieve full case detail with alerts, notes, decisions, and enforcements")
    void shouldRetrieveCaseDetail() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .status(CaseStatus.INVESTIGATING)
                .priority(CasePriority.HIGH)
                .build();

        FraudInvestigationNoteEntity note = FraudInvestigationNoteEntity.builder()
                .id(50L)
                .authorEmail("admin@hyrrapp.com")
                .content("Reviewing log findings")
                .noteType(NoteType.ANALYSIS)
                .createdAt(LocalDateTime.now())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(alertRepository.findByInvestigationCaseId(100L)).thenReturn(Collections.emptyList());
        when(noteRepository.findByInvestigationCaseIdOrderByCreatedAtAsc(100L)).thenReturn(List.of(note));
        when(decisionRepository.findByInvestigationCaseId(100L)).thenReturn(Collections.emptyList());
        when(enforcementRepository.findByInvestigationCaseId(100L)).thenReturn(Collections.emptyList());

        InvestigationCaseDetailDto detail = investigationService.getCaseDetail("FRC-100");

        assertThat(detail.getInvestigationCase().getCaseReference()).isEqualTo("FRC-100");
        assertThat(detail.getNotes()).hasSize(1);
        assertThat(detail.getNotes().get(0).getContent()).isEqualTo("Reviewing log findings");
    }

    @Test
    @DisplayName("Should throw ReferralNotFoundException when case reference does not exist")
    void shouldThrowWhenCaseNotFound() {
        when(caseRepository.findByCaseReference("FRC-UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> investigationService.getCaseDetail("FRC-UNKNOWN"))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("FRC-UNKNOWN");
    }

    @Test
    @DisplayName("Should build evidence dossier with data minimization and HC currency unit")
    void shouldBuildDefensibleEvidenceDossier() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .companyId(10L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-200")
                .referralId(200L)
                .priority(CasePriority.HIGH)
                .status(CaseStatus.INVESTIGATING)
                .riskScore(80)
                .riskCategory("HIGH")
                .build();

        ReferralSubmissionEntity referral = ReferralSubmissionEntity.builder()
                .id(200L)
                .companyId(10L)
                .candidateFirstName("Alice")
                .candidateLastName("Wonderland")
                .candidateEmail("alice.wonderland@secret.org") // sensitive PII that must NOT appear in candidateMaskedName
                .build();

        HirrCreditLedgerTransactionEntity ledgerTx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference("TX-HC-001")
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("1000.00"))
                .accountPositionId(15L)
                .createdAt(LocalDateTime.now())
                .build();

        ReferralAttributionConflictEntity conflict = ReferralAttributionConflictEntity.builder()
                .id(7L)
                .existingReferrerUserId(1L)
                .competingReferrerUserId(2L)
                .status(ConflictStatus.PENDING_REVIEW)
                .createdAt(LocalDateTime.now())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(referralSubmissionRepository.findById(200L)).thenReturn(Optional.of(referral));
        when(rewardEligibilityRepository.findByReferralSubmissionId(200L)).thenReturn(Optional.empty());
        when(ledgerTransactionRepository.findByReferralSubmissionId(200L)).thenReturn(List.of(ledgerTx));
        when(attributionConflictRepository.findByCandidateEmail("alice.wonderland@secret.org")).thenReturn(List.of(conflict));
        when(quarantineRecordRepository.findByEntityTypeAndRecordId("REFERRAL_SUBMISSION", 200L)).thenReturn(Collections.emptyList());
        when(recoveryCaseRepository.findByCompanyIdOrderByUpdatedAtDesc(eq(10L), any())).thenReturn(new PageImpl<>(Collections.emptyList()));

        CaseEvidenceDossierDto dossier = investigationService.getCaseEvidenceDossier("FRC-100");

        assertThat(dossier).isNotNull();
        assertThat(dossier.getCaseReference()).isEqualTo("FRC-100");
        assertThat(dossier.getReferralEvidence()).isNotNull();
        // Masked name check: Alice W. instead of full PII email
        assertThat(dossier.getReferralEvidence().getCandidateMaskedName()).isEqualTo("Alice W.");
        // Ledger units must be HC
        assertThat(dossier.getLedgerTransactions()).hasSize(1);
        assertThat(dossier.getLedgerTransactions().get(0).getUnit()).isEqualTo("HC");
        assertThat(dossier.getLedgerTransactions().get(0).getCreditQuantity()).isEqualByComparingTo("1000.00");
        // Conflict detected
        assertThat(dossier.getAttributionConflicts()).hasSize(1);
        assertThat(dossier.getDetectedRiskSignals()).anyMatch(s -> s.getSignalCode().equals("ATTRIBUTION_CONFLICT"));
    }

    @Test
    @DisplayName("Should assign case to reviewer and record administrative note")
    void shouldAssignCase() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .status(CaseStatus.NEW)
                .notes(new ArrayList<>())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

        AdminAssignCaseRequest request = AdminAssignCaseRequest.builder()
                .assignedToUserId(55L)
                .assignmentNotes("Urgent review required")
                .build();

        InvestigationCaseDto result = investigationService.assignCase("FRC-100", request, auth);

        assertThat(result.getAssignedToUserId()).isEqualTo(55L);
        assertThat(result.getStatus()).isEqualTo(CaseStatus.ASSIGNED);
        verify(noteRepository, times(1)).save(any(FraudInvestigationNoteEntity.class));
    }

    @Test
    @DisplayName("Should transition case status when valid and reject invalid transitions")
    void shouldHandleStatusTransitions() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .status(CaseStatus.ASSIGNED)
                .notes(new ArrayList<>())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Valid transition: ASSIGNED -> INVESTIGATING
        AdminUpdateCaseStatusRequest validRequest = AdminUpdateCaseStatusRequest.builder()
                .newStatus(CaseStatus.INVESTIGATING)
                .reason("Beginning deep inspection")
                .build();

        InvestigationCaseDto result = investigationService.updateCaseStatus("FRC-100", validRequest, auth);
        assertThat(result.getStatus()).isEqualTo(CaseStatus.INVESTIGATING);

        // Invalid transition: INVESTIGATING -> NEW (not permitted in state machine)
        caseEntity.setStatus(CaseStatus.INVESTIGATING);
        AdminUpdateCaseStatusRequest invalidRequest = AdminUpdateCaseStatusRequest.builder()
                .newStatus(CaseStatus.NEW)
                .reason("Revert to unassigned state")
                .build();

        assertThatThrownBy(() -> investigationService.updateCaseStatus("FRC-100", invalidRequest, auth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("status transition");
    }

    @Test
    @DisplayName("Should add note and auto-advance status from ASSIGNED to INVESTIGATING")
    void shouldAddNoteAndAutoAdvance() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .status(CaseStatus.ASSIGNED)
                .notes(new ArrayList<>())
                .build();

        FraudInvestigationNoteEntity savedNote = FraudInvestigationNoteEntity.builder()
                .id(12L)
                .content("Discovered identical IP hash")
                .noteType(NoteType.ANALYSIS)
                .authorEmail("superadmin@hyrrapp.com")
                .createdAt(LocalDateTime.now())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(noteRepository.save(any(FraudInvestigationNoteEntity.class))).thenReturn(savedNote);

        CaseNoteDto noteDto = investigationService.addNote("FRC-100", "Discovered identical IP hash", NoteType.ANALYSIS, auth);

        assertThat(noteDto.getContent()).isEqualTo("Discovered identical IP hash");
        assertThat(caseEntity.getStatus()).isEqualTo(CaseStatus.INVESTIGATING);
        verify(caseRepository, times(1)).save(caseEntity);
    }

    @Test
    @DisplayName("Should record resolution decision and resolve/dismiss case")
    void shouldRecordDecisionAndResolve() {
        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(100L)
                .caseReference("FRC-100")
                .status(CaseStatus.INVESTIGATING)
                .decisions(new ArrayList<>())
                .build();

        when(caseRepository.findByCaseReference("FRC-100")).thenReturn(Optional.of(caseEntity));
        when(decisionRepository.save(any(FraudCaseDecisionEntity.class))).thenAnswer(i -> {
            FraudCaseDecisionEntity d = i.getArgument(0);
            d.setId(99L);
            return d;
        });

        AdminResolveCaseRequest request = AdminResolveCaseRequest.builder()
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Verified authentic candidate via video interview recording.")
                .evidenceConsidered("ATS video interview timestamp")
                .build();

        CaseDecisionDto decision = investigationService.recordDecision("FRC-100", request, auth);

        assertThat(decision.getDecisionType()).isEqualTo(DecisionType.FALSE_POSITIVE);
        assertThat(caseEntity.getStatus()).isEqualTo(CaseStatus.DISMISSED); // FALSE_POSITIVE maps to DISMISSED
        assertThat(caseEntity.getResolutionDecision()).isEqualTo("FALSE_POSITIVE");
        verify(caseRepository, times(1)).save(caseEntity);
    }

    @Test
    @DisplayName("Should run deterministic risk sweep and avoid creating duplicate cases")
    void shouldRunDeterministicRiskSweep() {
        // Setup 1 unresolved quarantine defect
        ReferralQuarantineRecordEntity q = ReferralQuarantineRecordEntity.builder()
                .id(1L)
                .quarantineUuid("Q-001")
                .entityType("REFERRAL_SUBMISSION")
                .recordId(301L)
                .companyId(10L)
                .defectCategory(ReferralDefectCategory.REFERENTIAL_INTEGRITY)
                .defectDescription("Corrupted checksum on token")
                .remediationStatus(ReferralRemediationStatus.UNRESOLVED)
                .build();

        when(quarantineRecordRepository.findByRemediationStatus(ReferralRemediationStatus.UNRESOLVED))
                .thenReturn(List.of(q));
        when(attributionConflictRepository.findByStatus(ConflictStatus.PENDING_REVIEW))
                .thenReturn(Collections.emptyList());
        when(recoveryCaseRepository.findByRecoveryState(CreditRedemptionRecoveryState.FAILED))
                .thenReturn(Collections.emptyList());
        when(rewardEligibilityRepository.findAll()).thenReturn(Collections.emptyList());

        // Case does not exist yet -> should create
        when(caseRepository.existsByReferralIdAndStatusNotIn(eq(301L), any())).thenReturn(false);
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> {
            FraudInvestigationCaseEntity c = i.getArgument(0);
            c.setId(401L);
            return c;
        });

        RiskDetectionSweepResultDto result = investigationService.runDeterministicRiskDetectionSweep(auth);

        assertThat(result.getScannedReferralsCount()).isGreaterThanOrEqualTo(1L);
        assertThat(result.getFlaggedAnomaliesCount()).isEqualTo(1L);
        assertThat(result.getNewCasesCreatedCount()).isEqualTo(1L);
        assertThat(result.getExistingCasesSkippedCount()).isEqualTo(0L);
        assertThat(result.getDetectedSignalsSummary()).containsKey("DATA_INTEGRITY_DEFECT");
    }
}
