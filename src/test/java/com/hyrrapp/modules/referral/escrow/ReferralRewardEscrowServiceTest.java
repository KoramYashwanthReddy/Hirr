package com.hyrrapp.modules.referral.escrow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.LockedFinancialHierarchy;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignBountyReservationRepository;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.dto.AllocateRewardEscrowRequest;
import com.hyrrapp.modules.referral.escrow.dto.ReferralRewardEscrowAllocationDto;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.enums.RewardType;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.escrow.service.impl.ReferralRewardEscrowServiceImpl;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.ledger.dto.JournalDto;
import com.hyrrapp.modules.referral.ledger.dto.PostRewardJournalRequest;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import com.hyrrapp.modules.referral.repository.ReferralRewardEligibilityRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.tax.dto.ComplianceClearanceDto;
import com.hyrrapp.modules.referral.tax.service.ReferralTaxComplianceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralRewardEscrowServiceTest {

    @Mock
    private ReferralRewardEscrowAllocationRepository allocationRepository;

    @Mock
    private ReferralPendingPayableRepository payableRepository;

    @Mock
    private ReferralEscrowAuditLogRepository auditLogRepository;

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private ReferralHiringRewardEligibilityRepository hiringRewardEligibilityRepository;

    @Mock
    private ReferralRewardEligibilityRepository generalRewardEligibilityRepository;

    @Mock
    private CampaignBountyReservationRepository reservationRepository;

    @Mock
    private CurrencyPrecisionService currencyPrecisionService;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ReferralFinancialLockCoordinator lockCoordinator;

    @Mock
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @Mock
    private ReferralLedgerService ledgerService;

    @Mock
    private ReferralTaxComplianceService taxComplianceService;

    @InjectMocks
    private ReferralRewardEscrowServiceImpl escrowService;

    private final Long companyId = 1L;
    private final Long campaignId = 100L;
    private final Long submissionId = 500L;
    private final Long referrerUserId = 42L;
    private final Long eligibilityId = 88L;
    private Authentication authentication;
    private User testUser;
    private ReferralSubmissionEntity submission;
    private ReferralHiringRewardEligibilityEntity hiringEligibility;
    private CampaignBountyReservationEntity reservation;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(escrowService, "lockCoordinator", lockCoordinator);
        ReflectionTestUtils.setField(escrowService, "conflictRegistry", conflictRegistry);
        ReflectionTestUtils.setField(escrowService, "ledgerService", ledgerService);
        ReflectionTestUtils.setField(escrowService, "taxComplianceService", taxComplianceService);

        testUser = User.builder()
                .id(999L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        authentication = new UsernamePasswordAuthenticationToken(
                testUser.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );

        submission = ReferralSubmissionEntity.builder()
                .id(submissionId)
                .companyId(companyId)
                .campaignId(campaignId)
                .referrerUserId(referrerUserId)
                .jobId(200L)
                .candidateEmail("candidate@test.com")
                .build();

        hiringEligibility = ReferralHiringRewardEligibilityEntity.builder()
                .id(eligibilityId)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .candidateUserId(777L)
                .jobApplicationId(300L)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .rewardAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .ruleVersion(2)
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(10L)
                .companyId(companyId)
                .campaignId(campaignId)
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .build();

        reservation = CampaignBountyReservationEntity.builder()
                .id(50L)
                .reservationReference("RES-REF-" + submissionId)
                .budget(budget)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(submissionId)
                .rewardObligationReference("REW-OBL-" + submissionId + "-" + eligibilityId)
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .build();
    }

    private void mockAuthSuccess() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("15.1: Successful escrow allocation with pending payable and ledger clearance journal")
    void test15_1_SuccessfulEscrowAllocation() {
        mockAuthSuccess();

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .reservationReference(reservation.getReservationReference())
                .idempotencyKey("IDEM-SUCCESS-1")
                .retentionDays(45)
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-SUCCESS-1")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));
        when(allocationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), anyString())).thenReturn(Optional.empty());

        LockedFinancialHierarchy hierarchy = new LockedFinancialHierarchy(
                CompanyReferralFundingAccountEntity.builder().companyId(companyId).currency("USD").build(),
                reservation.getBudget(),
                reservation
        );
        when(lockCoordinator.lockFundingBudgetAndReservation(eq(companyId), eq(campaignId), eq("USD"), eq(reservation.getReservationReference())))
                .thenReturn(hierarchy);

        when(allocationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            ReferralRewardEscrowAllocationEntity entity = invocation.getArgument(0);
            entity.setId(101L);
            return entity;
        });

        when(payableRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            ReferralPendingPayableEntity entity = invocation.getArgument(0);
            entity.setId(201L);
            return entity;
        });

        JournalDto journalDto = JournalDto.builder()
                .id(301L)
                .journalNumber("JNL-ESCROW-001")
                .companyId(companyId)
                .build();
        when(ledgerService.postRewardClearanceJournal(any(PostRewardJournalRequest.class), any())).thenReturn(journalDto);

        ReferralRewardEscrowAllocationDto result = escrowService.allocateRewardEscrow(companyId, request, authentication);

        assertNotNull(result);
        assertEquals(companyId, result.getCompanyId());
        assertEquals(campaignId, result.getCampaignId());
        assertEquals(referrerUserId, result.getBeneficiaryUserId());
        assertEquals(new BigDecimal("1000.00"), result.getGrossAmount());
        assertEquals(new BigDecimal("1000.00"), result.getNetPayableAmount());
        assertEquals(EscrowAllocationStatus.ALLOCATED, result.getStatus());
        assertEquals(301L, result.getLedgerJournalId());
        assertEquals("JNL-ESCROW-001", result.getLedgerJournalNumber());

        assertNotNull(result.getPendingPayable());
        assertEquals(PendingPayableStatus.PENDING_MATURATION, result.getPendingPayable().getStatus());
        assertEquals(45, result.getPendingPayable().getRetentionDays());
        assertNotNull(result.getPendingPayable().getMaturationDueDate());

        assertEquals(BountyReservationStatus.CONSUMED, reservation.getStatus());
        assertEquals(0, reservation.getRemainingReservedAmount().compareTo(BigDecimal.ZERO));
        verify(ledgerService, times(1)).postRewardClearanceJournal(any(), any());
        verify(auditLogRepository, times(1)).save(any(ReferralEscrowAuditLogEntity.class));
    }

    @Test
    @DisplayName("15.2: Duplicate allocation by idempotency key returns existing allocation")
    void test15_2_DuplicateAllocation_IdempotentReplay() {
        mockAuthSuccess();

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .idempotencyKey("IDEM-DUPLICATE-KEY")
                .build();

        ReferralRewardEscrowAllocationEntity existing = ReferralRewardEscrowAllocationEntity.builder()
                .id(55L)
                .allocationReference("ESC-ALLOC-EXISTING")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .beneficiaryUserId(referrerUserId)
                .grossAmount(new BigDecimal("1000.00"))
                .netPayableAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(EscrowAllocationStatus.ALLOCATED)
                .idempotencyKey("IDEM-DUPLICATE-KEY")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-DUPLICATE-KEY")).thenReturn(Optional.of(existing));

        ReferralRewardEscrowAllocationDto result = escrowService.allocateRewardEscrow(companyId, request, authentication);

        assertNotNull(result);
        assertEquals(55L, result.getId());
        assertEquals("ESC-ALLOC-EXISTING", result.getAllocationReference());
        verify(allocationRepository, never()).saveAndFlush(any());
        verify(payableRepository, never()).saveAndFlush(any());
        verify(ledgerService, never()).postRewardClearanceJournal(any(), any());
        verify(conflictRegistry, times(1)).recordIdempotencyReplay(eq("IDEM-DUPLICATE-KEY"), anyString());
    }

    @Test
    @DisplayName("15.3: Reward obligation already allocated returns existing allocation")
    void test15_3_RewardObligationAlreadyAllocated() {
        mockAuthSuccess();

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .rewardObligationReference("REW-OBL-UNIQUE-500")
                .idempotencyKey("IDEM-NEW-1")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-NEW-1")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));

        ReferralRewardEscrowAllocationEntity existingObligation = ReferralRewardEscrowAllocationEntity.builder()
                .id(77L)
                .allocationReference("ESC-ALLOC-OBL-EXIST")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .beneficiaryUserId(referrerUserId)
                .rewardObligationReference("REW-OBL-UNIQUE-500")
                .grossAmount(new BigDecimal("1000.00"))
                .netPayableAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(EscrowAllocationStatus.ALLOCATED)
                .idempotencyKey("IDEM-OLD-KEY")
                .build();

        when(allocationRepository.findByCompanyIdAndRewardObligationReference(companyId, "REW-OBL-UNIQUE-500"))
                .thenReturn(Optional.of(existingObligation));

        ReferralRewardEscrowAllocationDto result = escrowService.allocateRewardEscrow(companyId, request, authentication);

        assertNotNull(result);
        assertEquals(77L, result.getId());
        assertEquals("ESC-ALLOC-OBL-EXIST", result.getAllocationReference());
        verify(allocationRepository, never()).saveAndFlush(any());
        verify(ledgerService, never()).postRewardClearanceJournal(any(), any());
    }

    @Test
    @DisplayName("15.5: Insufficient reservation amount rejected")
    void test15_5_InsufficientReservation_Rejected() {
        mockAuthSuccess();

        reservation.setRemainingReservedAmount(new BigDecimal("500.00")); // Less than required 1000.00

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .reservationReference(reservation.getReservationReference())
                .idempotencyKey("IDEM-INSUFF-1")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-INSUFF-1")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));
        when(allocationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), anyString())).thenReturn(Optional.empty());

        LockedFinancialHierarchy hierarchy = new LockedFinancialHierarchy(
                CompanyReferralFundingAccountEntity.builder().companyId(companyId).currency("USD").build(),
                reservation.getBudget(),
                reservation
        );
        when(lockCoordinator.lockFundingBudgetAndReservation(any(), any(), any(), any())).thenReturn(hierarchy);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));

        assertEquals(ErrorCode.INSUFFICIENT_ESCROW_RESERVATION, ex.getErrorCode());
        verify(allocationRepository, never()).saveAndFlush(any());
        verify(payableRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("15.6: Invalid reservation state (RELEASED or CANCELLED) rejected")
    void test15_6_InvalidReservationState_Rejected() {
        mockAuthSuccess();

        reservation.setStatus(BountyReservationStatus.RELEASED);

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .reservationReference(reservation.getReservationReference())
                .idempotencyKey("IDEM-STATE-1")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-STATE-1")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));
        when(allocationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), anyString())).thenReturn(Optional.empty());

        LockedFinancialHierarchy hierarchy = new LockedFinancialHierarchy(
                CompanyReferralFundingAccountEntity.builder().companyId(companyId).currency("USD").build(),
                reservation.getBudget(),
                reservation
        );
        when(lockCoordinator.lockFundingBudgetAndReservation(any(), any(), any(), any())).thenReturn(hierarchy);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));

        assertEquals(ErrorCode.INVALID_RESERVATION_STATE, ex.getErrorCode());
    }

    @Test
    @DisplayName("15.7: Tenant isolation rejects unauthorized cross-tenant operations")
    void test15_7_CrossTenantIsolation_AccessDenied() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.empty());

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .idempotencyKey("IDEM-DENIED")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));
    }

    @Test
    @DisplayName("15.9: Amount mismatch with authoritative calculation is rejected")
    void test15_9_PolicyAndAmountConsistency_AmountMismatchRejected() {
        mockAuthSuccess();

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1500.00")) // Authoritative is 1000.00
                .currency("USD")
                .idempotencyKey("IDEM-MISMATCH")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-MISMATCH")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));

        assertThrows(BadRequestException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));
    }

    @Test
    @DisplayName("15.10: Incompatible currency rejected")
    void test15_10_CurrencyAndPrecision_Validation() {
        mockAuthSuccess();

        hiringEligibility.setCurrency("XYZ");

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("XYZ") // Unsupported currency
                .idempotencyKey("IDEM-CURR")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-CURR")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));

        doThrow(new BadRequestException("Unsupported currency")).when(currencyPrecisionService).validateSupportedCurrency("XYZ");

        assertThrows(RuntimeException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));
    }

    @Test
    @DisplayName("15.12: Tax compliance blocking reason rejects allocation")
    void test15_12_TaxComplianceBlocking_Rejected() {
        mockAuthSuccess();

        AllocateRewardEscrowRequest request = AllocateRewardEscrowRequest.builder()
                .referralSubmissionId(submissionId)
                .rewardEligibilityId(eligibilityId)
                .allocatedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .idempotencyKey("IDEM-TAX-BLOCKED")
                .build();

        when(allocationRepository.findByIdempotencyKey("IDEM-TAX-BLOCKED")).thenReturn(Optional.empty());
        when(submissionRepository.findByIdAndCompanyId(submissionId, companyId)).thenReturn(Optional.of(submission));
        when(hiringRewardEligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(hiringEligibility));
        when(allocationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), anyString())).thenReturn(Optional.empty());

        ComplianceClearanceDto blockedClearance = ComplianceClearanceDto.builder()
                .cleared(false)
                .blockingReason("Missing mandatory W-9 form for recipient")
                .build();
        when(taxComplianceService.verifyComplianceClearance(eq(companyId), anyString())).thenReturn(blockedClearance);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                escrowService.allocateRewardEscrow(companyId, request, authentication));

        assertEquals(ErrorCode.REWARD_TAX_COMPLIANCE_BLOCKED, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("Missing mandatory W-9 form"));
        verify(allocationRepository, never()).saveAndFlush(any());
    }
}
