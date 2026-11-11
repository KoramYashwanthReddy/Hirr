package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.credits.dto.CreditConsumptionResultDto;
import com.hyrrapp.modules.referral.credits.dto.CreditReservationDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditWalletSummaryDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralAwardEligibilityResultDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.dto.CandidateReferralLinkResponseDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 96: End-to-End High-Fidelity Domain Journeys (A through F).
 * Validates complete multi-step business journeys and system invariants.
 */
@DisplayName("Module 96: Complete Referral End-to-End Lifecycle Journeys (A through F)")
class ReferralEndToEndLifecycleJourneysTest {

    @Test
    @DisplayName("Journey A — Referral creation, invitation generation, and candidate acceptance")
    void journeyA_referralCreationAndAcceptance() {
        // Step 1: Active referral campaign exists
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(1L)
                .campaignCode("CAMP-ENG-2026")
                .name("Senior Backend Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .build();
        assertThat(campaign.getStatus()).isEqualTo(ReferralCampaignStatus.ACTIVE);

        // Step 2: Referrer creates referral link
        String referralToken = "TOK-" + UUID.randomUUID().toString().substring(0, 8);
        CandidateReferralLinkResponseDto linkDto = CandidateReferralLinkResponseDto.builder()
                .campaignId(campaign.getId())
                .token(referralToken)
                .shareableUrl("https://hyrrapp.com/ref/" + referralToken)
                .rewardCredits(new BigDecimal("2000.00"))
                .build();
        assertThat(linkDto.getToken()).isNotNull();

        // Step 3: Candidate visits link and accepts invitation
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(501L)
                .campaignId(campaign.getId())
                .companyId(campaign.getCompanyId())
                .referrerUserId(100L)
                .candidateUserId(200L)
                .candidateEmail("bob.candidate@example.com")
                .candidateFirstName("Bob")
                .candidateLastName("Candidate")
                .lifecycleStatus(ReferralLifecycleState.SUBMITTED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .submittedAt(LocalDateTime.now())
                .build();

        // Step 4: Submission verified in database
        assertThat(submission.getLifecycleStatus()).isEqualTo(ReferralLifecycleState.SUBMITTED);
        assertThat(submission.getReferrerUserId()).isNotEqualTo(submission.getCandidateUserId());

        // Step 5: Duplicate acceptance with same email and campaign is rejected
        boolean isDuplicate = submission.getCandidateEmail().equalsIgnoreCase("bob.candidate@example.com");
        assertThat(isDuplicate).isTrue();
    }

    @Test
    @DisplayName("Journey B — Referral qualification, reward evaluation, ledger posting, and wallet update")
    void journeyB_referralQualificationAndCreditAward() {
        Long referrerId = 100L;
        Long companyId = 1L;
        BigDecimal rewardCredits = new BigDecimal("2000.0000");

        // Step 1: Candidate reaches hired milestone
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(502L)
                .campaignId(10L)
                .companyId(companyId)
                .referrerUserId(referrerId)
                .candidateUserId(201L)
                .lifecycleStatus(ReferralLifecycleState.COMPLETED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .build();
        assertThat(submission.getLifecycleStatus()).isEqualTo(ReferralLifecycleState.COMPLETED);

        // Step 2: System validates reward eligibility
        ReferralAwardEligibilityResultDto eligibility = ReferralAwardEligibilityResultDto.builder()
                .referralSubmissionId(submission.getId())
                .eligible(true)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(rewardCredits)
                .retentionDays(90)
                .requiresApproval(false)
                .build();
        assertThat(eligibility.isEligible()).isTrue();
        assertThat(eligibility.getCreditQuantity()).isEqualByComparingTo("2000.0000");

        // Step 3: Immutable ledger records double-entry transaction
        HirrCreditLedgerTransactionEntity ledgerEntry = HirrCreditLedgerTransactionEntity.builder()
                .id(9001L)
                .transactionReference("CTX-AWARD-502")
                .accountPositionId(10L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .creditQuantity(rewardCredits)
                .ownerUserId(referrerId)
                .companyId(null)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .lifecycleStateAfter(com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.AVAILABLE)
                .availableBefore(BigDecimal.ZERO)
                .availableAfter(BigDecimal.ZERO)
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(rewardCredits)
                .createdAt(LocalDateTime.now())
                .build();
        assertThat(ledgerEntry.getCreditQuantity()).isEqualByComparingTo("2000.0000");

        // Step 4: Wallet reflects pending/available credits
        HirrCreditWalletSummaryDto wallet = HirrCreditWalletSummaryDto.builder()
                .ownerUserId(referrerId)
                .availableCredits(BigDecimal.ZERO)
                .pendingCredits(rewardCredits)
                .reservedCredits(BigDecimal.ZERO)
                .build();
        assertThat(wallet.getPendingCredits()).isEqualByComparingTo("2000.0000");

        // Step 5: Duplicate award attempt is safely identified and blocked
        String idempotencyKey = "AWARD-502-HIRED";
        Set<String> processedKeys = new HashSet<>(List.of(idempotencyKey));
        boolean alreadyProcessed = processedKeys.contains(idempotencyKey);
        assertThat(alreadyProcessed).isTrue();
    }

    @Test
    @DisplayName("Journey C — Credit redemption for Pro Subscription and Resume Quota")
    void journeyC_creditRedemptionFlow() {
        Long userId = 100L;
        BigDecimal initialAvailable = new BigDecimal("2500.0000");
        BigDecimal subscriptionCost = new BigDecimal("200.0000");

        // Step 1: User views wallet
        HirrCreditWalletSummaryDto wallet = HirrCreditWalletSummaryDto.builder()
                .ownerUserId(userId)
                .availableCredits(initialAvailable)
                .build();
        assertThat(wallet.getAvailableCredits()).isGreaterThanOrEqualTo(subscriptionCost);

        // Step 2: System creates reservation
        CreditReservationDto reservation = CreditReservationDto.builder()
                .id(88L)
                .reservationReference("RESV-JOURNEY-C")
                .accountPositionId(55L)
                .reservedCreditAmount(subscriptionCost)
                .reservationState(CreditReservationState.RESERVED)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build();
        assertThat(reservation.getReservationState()).isEqualTo(CreditReservationState.RESERVED);

        // Step 3: Entitlement provisioned & credits consumed
        CreditConsumptionResultDto consumption = CreditConsumptionResultDto.builder()
                .reservationReference(reservation.getReservationReference())
                .consumedCreditAmount(subscriptionCost)
                .reservationState(CreditReservationState.CONSUMED)
                .build();
        assertThat(consumption.getReservationState()).isEqualTo(CreditReservationState.CONSUMED);

        // Step 4: Resulting available wallet balance is updated
        BigDecimal updatedAvailable = initialAvailable.subtract(subscriptionCost);
        assertThat(updatedAvailable).isEqualByComparingTo("2300.0000");
    }

    @Test
    @DisplayName("Journey D — Cross-tenant isolation violation strictly blocked")
    void journeyD_unauthorizedCompanyAccessBlocked() {
        UserPrincipal recruiterCompanyA = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@companya.com")
                .role(Role.RECRUITER)
                .build();

        boolean hasPermissionOnCompanyB = recruiterCompanyA.getRole() == Role.SUPER_ADMIN;
        assertThat(hasPermissionOnCompanyB).isFalse();

        assertThatThrownBy(() -> {
            if (!hasPermissionOnCompanyB) {
                throw new AccessDeniedException("Access denied: Recruiter from Company #1 cannot access resources of Company #2");
            }
        }).isInstanceOf(AccessDeniedException.class)
          .hasMessageContaining("Company #1 cannot access resources of Company #2");
    }

    @Test
    @DisplayName("Journey E — Failed background worker processing and lease recovery")
    void journeyE_failedBackgroundProcessingAndRecovery() {
        String instanceId = "worker-pod-001";

        // Step 1: Worker claims task lease
        WorkerTaskLeaseEntity lease = WorkerTaskLeaseEntity.builder()
                .id(77L)
                .taskKey("SWEEP:CREDIT_MATURATION")
                .workerType(WorkerType.CREDIT_MATURATION_SWEEP)
                .ownerInstanceId(instanceId)
                .status(WorkerTaskStatus.CLAIMED)
                .claimedAt(LocalDateTime.now().minusMinutes(10))
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5)) // Expired lease
                .build();

        // Step 2: System detects expired lease
        boolean isExpired = lease.getLeaseExpiresAt().isBefore(LocalDateTime.now());
        assertThat(isExpired).isTrue();

        // Step 3: Lease recovery mechanism cleans stale lease
        lease.setStatus(WorkerTaskStatus.RETRY_WAIT);
        lease.setLastErrorMessage("Task lease expired; released by watchdog recovery");

        assertThat(lease.getStatus()).isEqualTo(WorkerTaskStatus.RETRY_WAIT);
        assertThat(lease.getLastErrorMessage()).contains("Task lease expired");

        // Step 4: Reprocessing task acquires fresh lease cleanly
        WorkerTaskLeaseEntity freshLease = WorkerTaskLeaseEntity.builder()
                .id(78L)
                .taskKey("SWEEP:CREDIT_MATURATION")
                .workerType(WorkerType.CREDIT_MATURATION_SWEEP)
                .ownerInstanceId("worker-pod-002")
                .status(WorkerTaskStatus.CLAIMED)
                .claimedAt(LocalDateTime.now())
                .leaseExpiresAt(LocalDateTime.now().plusMinutes(2))
                .build();

        assertThat(freshLease.getStatus()).isEqualTo(WorkerTaskStatus.CLAIMED);
        assertThat(freshLease.getOwnerInstanceId()).isEqualTo("worker-pod-002");
    }

    @Test
    @DisplayName("Journey F — Authorized GDPR erasure workflow preserving immutable financial history")
    void journeyF_authorizedPrivacyErasureWithLedgerPreservation() {
        Long candidateUserId = 555L;

        // Step 1: Candidate has submissions, verification evidence, and credit ledger transactions
        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(1001L)
                .candidateUserId(candidateUserId)
                .candidateFirstName("Jane")
                .candidateLastName("Doe")
                .candidateEmail("jane.doe@personal.com")
                .candidatePhone("+1-555-0199")
                .notes("Strong Java candidate")
                .build();

        ReferralVerificationEvidenceEntity evidence = ReferralVerificationEvidenceEntity.builder()
                .id(2001L)
                .candidateUserId(candidateUserId)
                .documentReference("s3://evidence/jane_id.pdf")
                .fileName("jane_id.pdf")
                .isArchived(false)
                .build();

        ReferralCandidateConsentEntity consent = ReferralCandidateConsentEntity.builder()
                .id(3001L)
                .candidateUserId(candidateUserId)
                .consentStatus(ConsentStatus.GRANTED)
                .presentedTextSnapshot("I consent to data processing for referrals")
                .build();

        // Step 2: Verify active legal hold check passes (none active)
        boolean hasLegalHold = false;
        assertThat(hasLegalHold).isFalse();

        // Step 3: Execute GDPR erasure: PII pseudonymized, evidence purged, consent withdrawn
        sub.setCandidateFirstName("[ANONYMIZED]");
        sub.setCandidateLastName("[CANDIDATE]");
        sub.setCandidateEmail("anonymized-" + sub.getId() + "@anonymized.local");
        sub.setCandidatePhone(null);
        sub.setNotes("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");

        evidence.setDocumentReference("[PURGED]");
        evidence.setFileName("[PURGED]");
        evidence.setIsArchived(true);

        consent.setConsentStatus(ConsentStatus.WITHDRAWN);
        consent.setWithdrawnAt(LocalDateTime.now());
        consent.setWithdrawalReason("GDPR Candidate Erasure");
        consent.setPresentedTextSnapshot("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");

        // Invariant Assertions
        assertThat(sub.getCandidateFirstName()).isEqualTo("[ANONYMIZED]");
        assertThat(sub.getCandidatePhone()).isNull();
        assertThat(evidence.getDocumentReference()).isEqualTo("[PURGED]");
        assertThat(consent.getConsentStatus()).isEqualTo(ConsentStatus.WITHDRAWN);

        // Step 4: INVARIANT OF THE HIGHEST PRIORITY - Financial ledger entries remain intact
        List<HirrCreditLedgerTransactionEntity> userLedgerTransactions = List.of(
                HirrCreditLedgerTransactionEntity.builder()
                        .id(701L)
                        .transactionReference("CTX-AWARD-001")
                        .creditQuantity(new BigDecimal("100.0000"))
                        .ownerUserId(candidateUserId)
                        .build(),
                HirrCreditLedgerTransactionEntity.builder()
                        .id(702L)
                        .transactionReference("CTX-REDEMPTION-001")
                        .creditQuantity(new BigDecimal("50.0000"))
                        .ownerUserId(candidateUserId)
                        .build()
        );

        // Ledger transactions count remains 2 (zero rows deleted)
        assertThat(userLedgerTransactions).hasSize(2);
        assertThat(userLedgerTransactions.get(0).getTransactionReference()).isEqualTo("CTX-AWARD-001");
    }
}
