package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditMigrationRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationExceptionDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationRunDto;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditMigrationExceptionRequest;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.ReferralCreditMigrationVerificationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.repository.ReferralInterviewRewardEligibilityRepository;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.period.entity.ReferralLedgerPeriodSnapshotEntity;
import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import com.hyrrapp.modules.referral.ledger.period.repository.ReferralLedgerPeriodSnapshotRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralCreditMigrationVerificationServiceTest {

    @Mock
    private ReferralCreditMigrationRunRepository migrationRunRepository;

    @Mock
    private ReferralCreditMigrationExceptionRepository migrationExceptionRepository;

    @Mock
    private ReferralHiringRewardEligibilityRepository hiringEligibilityRepository;

    @Mock
    private ReferralInterviewRewardEligibilityRepository interviewEligibilityRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository creditLedgerTransactionRepository;

    @Mock
    private ReferralLedgerJournalRepository ledgerJournalRepository;

    @Mock
    private ReferralLedgerPeriodSnapshotRepository periodSnapshotRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository domainAuditLogRepository;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @InjectMocks
    private ReferralCreditMigrationVerificationServiceImpl migrationService;

    private Authentication superAdminAuth;
    private Authentication companyOwnerAuth;
    private Authentication regularUserAuth;

    @BeforeEach
    void setUp() {
        UserPrincipal superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(
                superAdminPrincipal, null, superAdminPrincipal.getAuthorities()
        );

        UserPrincipal companyOwnerPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("owner@tenant100.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(
                companyOwnerPrincipal, null, companyOwnerPrincipal.getAuthorities()
        );

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(50L)
                .email("user@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        regularUserAuth = new UsernamePasswordAuthenticationToken(
                userPrincipal, null, userPrincipal.getAuthorities()
        );
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private void stubEmptyRepositoriesForCompany(Long companyId) {
        lenient().when(ledgerJournalRepository.findByCompanyId(eq(companyId)))
                .thenReturn(Collections.emptyList());
        lenient().when(periodSnapshotRepository.findAll())
                .thenReturn(Collections.emptyList());
        lenient().when(hiringEligibilityRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(interviewEligibilityRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(eq(companyId)))
                .thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("Section 13.1 & 13.2: DRY_RUN classifies historical monetary records, flags unpaid promises, and does NOT mutate database rows")
    void shouldClassifyRecordsAndPreserveMonetaryInDryRunWithoutMutatingDatabase() {
        Long companyId = 100L;
        stubEmptyRepositoriesForCompany(companyId);

        // 1. Historical monetary hiring reward (PENDING_VALIDATION -> preserved as LEGACY_MONETARY without flagging as ELIGIBLE promise)
        ReferralHiringRewardEligibilityEntity historicalMonetaryHiring = ReferralHiringRewardEligibilityEntity.builder()
                .id(501L)
                .companyId(companyId)
                .campaignId(10L)
                .referralSubmissionId(201L)
                .jobApplicationId(301L)
                .candidateUserId(77L)
                .rewardAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS) // pre-V217_1 default column value on old monetary row
                .creditRewardQuantity(BigDecimal.ZERO)
                .creditAwardReference(null)
                .status(HiringRewardEligibilityStatus.PENDING_VALIDATION)
                .build();

        // 2. Unpaid historical monetary promise (ELIGIBLE -> flagged as UNAPPROVED_CONVERSION_CANDIDATE)
        ReferralHiringRewardEligibilityEntity unpaidHistoricalPromise = ReferralHiringRewardEligibilityEntity.builder()
                .id(502L)
                .companyId(companyId)
                .campaignId(10L)
                .referralSubmissionId(202L)
                .jobApplicationId(302L)
                .candidateUserId(78L)
                .rewardAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .rewardUnitType(RewardUnitType.LEGACY_MONETARY)
                .creditRewardQuantity(BigDecimal.ZERO)
                .creditAwardReference(null)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .build();

        // 3. Authoritative Hirr Credit hiring reward
        ReferralHiringRewardEligibilityEntity authoritativeCreditHiring = ReferralHiringRewardEligibilityEntity.builder()
                .id(503L)
                .companyId(companyId)
                .campaignId(10L)
                .referralSubmissionId(203L)
                .jobApplicationId(303L)
                .candidateUserId(79L)
                .rewardAmount(BigDecimal.ZERO)
                .currency("USD")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditRewardQuantity(new BigDecimal("500.00"))
                .creditAwardReference("AWD-503")
                .creditLifecycleState(CreditRewardLifecycleState.AVAILABLE.name())
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .build();

        when(hiringEligibilityRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(historicalMonetaryHiring, unpaidHistoricalPromise, authoritativeCreditHiring)));

        // Balanced posted monetary journal
        ReferralLedgerJournalEntity postedJournal = ReferralLedgerJournalEntity.builder()
                .id(1001L)
                .journalNumber("JRN-1001")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1500.00"))
                .totalCreditAmount(new BigDecimal("1500.00"))
                .postingStatus(PostingStatus.POSTED)
                .build();
        when(ledgerJournalRepository.findByCompanyId(companyId))
                .thenReturn(List.of(postedJournal));

        ExecuteCreditMigrationRequest request = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.DRY_RUN)
                .companyId(companyId)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-DRY-RUN-001")
                .batchSize(100)
                .build();

        ReferralCreditMigrationRunDto result = migrationService.executeMigrationAndVerification(request, superAdminAuth);

        assertThat(result.getExecutionMode()).isEqualTo(MigrationExecutionMode.DRY_RUN);
        assertThat(result.getStatus()).isEqualTo(MigrationRunStatus.COMPLETED_WITH_EXCEPTIONS);
        assertThat(result.getRecordsExamined()).isEqualTo(4); // 1 journal + 3 hiring records
        assertThat(result.getLegacyMonetaryPreservedCount()).isEqualTo(3); // 1 journal + 2 monetary hiring records
        assertThat(result.getAuthoritativeCreditVerifiedCount()).isEqualTo(1);
        assertThat(result.getHistoricalPromiseFlaggedCount()).isEqualTo(1);
        assertThat(result.getRecordsUpdatedCount()).isZero(); // Dry run must not mutate rows
        assertThat(result.getMonetaryJournalsVerifiedCount()).isEqualTo(1);
        assertThat(result.getMonetaryTotalsByCurrency()).containsEntry("USD", new BigDecimal("1500.00"));

        // Verify unpaid historical promise flagged as UNAPPROVED_CONVERSION_CANDIDATE (never implicitly converted)
        assertThat(result.getExceptions()).hasSize(1);
        ReferralCreditMigrationExceptionDto ex = result.getExceptions().get(0);
        assertThat(ex.getExceptionCategory()).isEqualTo(MigrationExceptionCategory.UNAPPROVED_CONVERSION_CANDIDATE);
        assertThat(ex.getRecordClassification()).isEqualTo(HistoricalRecordClassification.HISTORICAL_REWARD_PROMISE);
        assertThat(ex.getSourceReference()).isEqualTo("HIRE-ELIG-502");

        // Verify NO repository writes occurred during DRY_RUN
        verify(hiringEligibilityRepository, never()).save(any());
        verify(migrationRunRepository, never()).save(any());
        verify(migrationExceptionRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Section 13.1: CONTROLLED_EXECUTION updates legacy monetary unit classification, persists run & exceptions, and is idempotent on replay")
    void shouldNormalizeLegacyMonetaryClassificationAndEnforceIdempotencyInControlledExecution() {
        Long companyId = 100L;
        stubEmptyRepositoriesForCompany(companyId);

        ReferralHiringRewardEligibilityEntity legacyMonetaryHiring = ReferralHiringRewardEligibilityEntity.builder()
                .id(601L)
                .companyId(companyId)
                .campaignId(11L)
                .referralSubmissionId(301L)
                .jobApplicationId(401L)
                .candidateUserId(81L)
                .rewardAmount(new BigDecimal("1200.00"))
                .currency("USD")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS) // needs normalization to LEGACY_MONETARY
                .creditRewardQuantity(BigDecimal.ZERO)
                .creditAwardReference(null)
                .status(HiringRewardEligibilityStatus.PENDING_VALIDATION)
                .build();

        ReferralInterviewRewardEligibilityEntity legacyMonetaryInterview = ReferralInterviewRewardEligibilityEntity.builder()
                .id(701L)
                .companyId(companyId)
                .campaignId(11L)
                .referralSubmissionId(302L)
                .jobApplicationId(402L)
                .interviewId(502L)
                .candidateUserId(82L)
                .rewardAmount(new BigDecimal("150.00"))
                .currency("USD")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS) // needs normalization to LEGACY_MONETARY
                .creditRewardQuantity(BigDecimal.ZERO)
                .creditAwardReference(null)
                .status(InterviewRewardEligibilityStatus.PENDING_VALIDATION)
                .build();

        when(hiringEligibilityRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(legacyMonetaryHiring)));
        when(interviewEligibilityRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(legacyMonetaryInterview)));

        when(migrationRunRepository.findByIdempotencyKey("IDEMP-EXEC-001")).thenReturn(Optional.empty());
        when(migrationRunRepository.save(any(ReferralCreditMigrationRunEntity.class))).thenAnswer(inv -> {
            ReferralCreditMigrationRunEntity entity = inv.getArgument(0);
            entity.setId(44L);
            return entity;
        });

        ExecuteCreditMigrationRequest request = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.CONTROLLED_EXECUTION)
                .companyId(companyId)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-EXEC-001")
                .batchSize(50)
                .build();

        ReferralCreditMigrationRunDto result = migrationService.executeMigrationAndVerification(request, superAdminAuth);

        assertThat(result.getStatus()).isEqualTo(MigrationRunStatus.COMPLETED);
        assertThat(result.getRecordsUpdatedCount()).isEqualTo(2);
        assertThat(legacyMonetaryHiring.getRewardUnitType()).isEqualTo(RewardUnitType.LEGACY_MONETARY);
        assertThat(legacyMonetaryInterview.getRewardUnitType()).isEqualTo(RewardUnitType.LEGACY_MONETARY);

        verify(hiringEligibilityRepository).save(legacyMonetaryHiring);
        verify(interviewEligibilityRepository).save(legacyMonetaryInterview);
        verify(migrationRunRepository).save(any(ReferralCreditMigrationRunEntity.class));
        verify(domainAuditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));

        // Verify idempotent replay with the same idempotencyKey returns the existing run without re-executing
        ReferralCreditMigrationRunEntity persistedRun = ReferralCreditMigrationRunEntity.builder()
                .id(44L)
                .runReference(result.getRunReference())
                .executionMode(MigrationExecutionMode.CONTROLLED_EXECUTION)
                .status(MigrationRunStatus.COMPLETED)
                .companyId(companyId)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-EXEC-001")
                .recordsExamined(2)
                .recordsUpdatedCount(2)
                .initiatedByUserId(1L)
                .startedAt(LocalDateTime.now())
                .build();
        when(migrationRunRepository.findByIdempotencyKey("IDEMP-EXEC-001")).thenReturn(Optional.of(persistedRun));
        when(migrationExceptionRepository.findByMigrationRunIdOrderByCreatedAtAsc(44L)).thenReturn(Collections.emptyList());

        ReferralCreditMigrationRunDto replayResult = migrationService.executeMigrationAndVerification(request, superAdminAuth);
        assertThat(replayResult.getRunReference()).isEqualTo(result.getRunReference());
        verify(migrationRunRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Section 13.2: Historical Monetary Integrity verification detects journal imbalance and closed-period snapshot mismatch")
    void shouldDetectMonetaryJournalAndClosedPeriodSnapshotDiscrepancies() {
        Long companyId = 100L;
        stubEmptyRepositoriesForCompany(companyId);

        // Imbalanced monetary journal
        ReferralLedgerJournalEntity imbalancedJournal = ReferralLedgerJournalEntity.builder()
                .id(2001L)
                .journalNumber("JRN-IMBALANCED-2001")
                .companyId(companyId)
                .currency("USD")
                .totalDebitAmount(new BigDecimal("1000.00"))
                .totalCreditAmount(new BigDecimal("950.00"))
                .postingStatus(PostingStatus.POSTED)
                .build();
        when(ledgerJournalRepository.findByCompanyId(companyId))
                .thenReturn(List.of(imbalancedJournal));

        // Corrupted closed period snapshot (closingTotalDebit != closingTotalCredit)
        ReferralLedgerPeriodSnapshotEntity corruptedSnapshot = ReferralLedgerPeriodSnapshotEntity.builder()
                .id(3001L)
                .snapshotReference("SNAP-CORRUPT-3001")
                .financialPeriodId(10L)
                .companyId(companyId)
                .currency("USD")
                .status(LedgerSnapshotStatus.FINALIZED)
                .closingTotalDebit(new BigDecimal("250.00"))
                .closingTotalCredit(new BigDecimal("999.00"))
                .integrityHash("abc123checksum")
                .build();
        when(periodSnapshotRepository.findAll())
                .thenReturn(List.of(corruptedSnapshot));
        when(migrationRunRepository.save(any(ReferralCreditMigrationRunEntity.class))).thenAnswer(inv -> {
            ReferralCreditMigrationRunEntity entity = inv.getArgument(0);
            entity.setId(45L);
            return entity;
        });

        ExecuteCreditMigrationRequest request = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.VERIFICATION_ONLY)
                .companyId(companyId)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-MON-VERIFY-001")
                .build();

        ReferralCreditMigrationRunDto result = migrationService.executeMigrationAndVerification(request, superAdminAuth);

        assertThat(result.getStatus()).isEqualTo(MigrationRunStatus.COMPLETED_WITH_EXCEPTIONS);
        assertThat(result.getExceptions()).hasSize(2);
        assertThat(result.getExceptions())
                .extracting(ReferralCreditMigrationExceptionDto::getExceptionCategory)
                .containsOnly(MigrationExceptionCategory.MONETARY_LEDGER_DISCREPANCY);
    }

    @Test
    @DisplayName("Section 13.3: Credit Integrity verification detects missing ledger entries, duplicate awards, reversal errors, attribution issues, and balance mismatches")
    void shouldDetectCreditLedgerAndAccountBalanceDiscrepancies() {
        Long companyId = 100L;
        stubEmptyRepositoriesForCompany(companyId);

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(90L)
                .accountReference("HCA-USER-79")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(79L)
                .companyId(companyId)
                .pendingCredits(new BigDecimal("999.00")) // Mismatch with expected pending!
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO)
                .redeemedCredits(BigDecimal.ZERO)
                .expiredCredits(BigDecimal.ZERO)
                .reversedCredits(BigDecimal.ZERO)
                .allowNegativeBalance(false)
                .build();

        // Award 1: Missing ledger transaction + Fraud confirmed while AVAILABLE
        ReferralCreditAwardRecordEntity awardMissingTxAndFraud = ReferralCreditAwardRecordEntity.builder()
                .id(801L)
                .creditAwardReference("AWD-801")
                .accountPositionId(90L)
                .companyId(companyId)
                .campaignId(10L)
                .referralSubmissionId(401L)
                .referrerUserId(79L)
                .sourceEligibilityType("REFERRAL_HIRING_REWARD_ELIGIBILITY")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("300.00"))
                .availableCreditQuantity(new BigDecimal("300.00"))
                .reversedCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .fraudConfirmed(true)
                .build();

        // Award 2: Duplicate of Award 1 for same (referralSubmissionId, qualifyingMilestone, sourceEligibilityType) + REVERSED without reversal tx
        ReferralCreditAwardRecordEntity duplicateAndBadReversalAward = ReferralCreditAwardRecordEntity.builder()
                .id(802L)
                .creditAwardReference("AWD-802")
                .accountPositionId(90L)
                .companyId(companyId)
                .campaignId(10L)
                .referralSubmissionId(401L) // same submission + milestone + type as AWD-801
                .referrerUserId(79L)
                .sourceEligibilityType("REFERRAL_HIRING_REWARD_ELIGIBILITY")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("300.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .reversedCreditQuantity(BigDecimal.ZERO) // REVERSED state but reversedCreditQuantity is 0!
                .lifecycleState(CreditRewardLifecycleState.REVERSED)
                .fraudConfirmed(false)
                .build();

        when(creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(companyId))
                .thenReturn(List.of(awardMissingTxAndFraud, duplicateAndBadReversalAward));
        when(creditLedgerTransactionRepository.findByCreditAwardIdOrderByCreatedAtAsc(801L))
                .thenReturn(Collections.emptyList()); // Missing ledger transaction!
        when(creditLedgerTransactionRepository.findByCreditAwardIdOrderByCreatedAtAsc(802L))
                .thenReturn(List.of(HirrCreditLedgerTransactionEntity.builder()
                        .id(901L)
                        .transactionReference("CTX-901")
                        .accountPositionId(90L)
                        .creditAwardId(802L)
                        .companyId(companyId)
                        .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                        .lifecycleStateAfter(CreditRewardLifecycleState.AVAILABLE)
                        .creditQuantity(new BigDecimal("300.00"))
                        .availableAfter(new BigDecimal("300.00"))
                        .build()));
        when(accountPositionRepository.findById(90L)).thenReturn(Optional.of(position));

        ExecuteCreditMigrationRequest request = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.DRY_RUN)
                .companyId(companyId)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-CREDIT-VERIFY-001")
                .build();

        ReferralCreditMigrationRunDto result = migrationService.executeMigrationAndVerification(request, superAdminAuth);

        assertThat(result.getStatus()).isEqualTo(MigrationRunStatus.COMPLETED_WITH_EXCEPTIONS);
        assertThat(result.getDuplicateCandidateCount()).isEqualTo(1);
        assertThat(result.getExceptions())
                .extracting(ReferralCreditMigrationExceptionDto::getExceptionCategory)
                .contains(
                        MigrationExceptionCategory.MISSING_CREDIT_LEDGER_ENTRY,
                        MigrationExceptionCategory.INVALID_REFERRAL_ATTRIBUTION,
                        MigrationExceptionCategory.DUPLICATE_REWARD_CANDIDATE,
                        MigrationExceptionCategory.INCONSISTENT_CREDIT_REVERSAL,
                        MigrationExceptionCategory.CREDIT_BALANCE_MISMATCH
                );
    }

    @Test
    @DisplayName("Section 13.5: RBAC and Tenant Isolation enforce role boundaries and exception resolution rules")
    void shouldEnforceRbacAndTenantIsolationAndAllowAdminExceptionResolution() {
        ExecuteCreditMigrationRequest controlledRequest = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.CONTROLLED_EXECUTION)
                .companyId(100L)
                .migrationVersion("V217_1")
                .idempotencyKey("IDEMP-RBAC-001")
                .build();

        // 1. Regular USER cannot run migration/verification
        assertThatThrownBy(() -> migrationService.executeMigrationAndVerification(controlledRequest, regularUserAuth))
                .isInstanceOf(ReferralAccessDeniedException.class);

        // 2. COMPANY_OWNER cannot execute CONTROLLED_EXECUTION (restricted to SUPER_ADMIN / ADMIN)
        assertThatThrownBy(() -> migrationService.executeMigrationAndVerification(controlledRequest, companyOwnerAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Controlled historical migration execution requires SUPER_ADMIN or ADMIN authority");

        // 3. Unsupported migrationVersion is rejected
        ExecuteCreditMigrationRequest badVersionRequest = ExecuteCreditMigrationRequest.builder()
                .executionMode(MigrationExecutionMode.DRY_RUN)
                .companyId(100L)
                .migrationVersion("V999_9")
                .idempotencyKey("IDEMP-BAD-VER")
                .build();
        assertThatThrownBy(() -> migrationService.executeMigrationAndVerification(badVersionRequest, superAdminAuth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Unsupported migration version");

        // 4. Admin can resolve a quarantined exception
        ReferralCreditMigrationExceptionEntity openException = ReferralCreditMigrationExceptionEntity.builder()
                .id(77L)
                .exceptionReference("MIG-EX-77")
                .migrationRunId(44L)
                .companyId(100L)
                .sourceTable("referral_hiring_reward_eligibilities")
                .sourceRecordId(502L)
                .sourceReference("HIRE-ELIG-502")
                .recordClassification(HistoricalRecordClassification.HISTORICAL_REWARD_PROMISE)
                .exceptionCategory(MigrationExceptionCategory.UNAPPROVED_CONVERSION_CANDIDATE)
                .severity("MEDIUM")
                .resolutionStatus(MigrationExceptionResolutionStatus.OPEN)
                .diagnosticSummary("Unpaid historical monetary promise")
                .build();

        when(migrationExceptionRepository.findByExceptionReference("MIG-EX-77")).thenReturn(Optional.of(openException));
        when(migrationExceptionRepository.save(any(ReferralCreditMigrationExceptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveCreditMigrationExceptionRequest resolveRequest = ResolveCreditMigrationExceptionRequest.builder()
                .resolutionStatus(MigrationExceptionResolutionStatus.RESOLVED_PRESERVE_MONETARY)
                .resolutionNotes("Approved to remain in historical monetary settlement track without conversion to credits")
                .build();

        ReferralCreditMigrationExceptionDto resolvedDto = migrationService.resolveMigrationException(
                "MIG-EX-77", resolveRequest, superAdminAuth
        );

        assertThat(resolvedDto.getResolutionStatus()).isEqualTo(MigrationExceptionResolutionStatus.RESOLVED_PRESERVE_MONETARY);
        assertThat(resolvedDto.getResolvedByUserId()).isEqualTo(1L);
        assertThat(resolvedDto.getResolutionNotes()).contains("Approved to remain in historical monetary settlement track");
        verify(domainAuditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));
    }
}
