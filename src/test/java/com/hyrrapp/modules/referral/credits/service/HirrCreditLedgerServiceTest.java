package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditLedgerServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditLedgerServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditLedgerServiceImpl ledgerService;

    private HirrCreditAccountPositionEntity testWallet;
    private Authentication superAdminAuth;
    private Authentication userAuth;
    private Authentication otherUserAuth;

    @BeforeEach
    void setUp() {
        testWallet = HirrCreditAccountPositionEntity.builder()
                .id(10L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .walletPurpose("GENERAL_CREDITS")
                .pendingCredits(new BigDecimal("100.00"))
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(new BigDecimal("50.00"))
                .redeemedCredits(new BigDecimal("200.00"))
                .expiredCredits(BigDecimal.ZERO)
                .reversedCredits(BigDecimal.ZERO)
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .allowNegativeBalance(false)
                .frozenForFraud(false)
                .build();

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(77L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());

        UserPrincipal otherUserPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("intruder@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        otherUserAuth = new UsernamePasswordAuthenticationToken(otherUserPrincipal, null, otherUserPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Record award as PENDING increases pending credits and creates immutable ledger entry")
    void shouldRecordCreditAwardAsPending() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-AWARD-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditLedgerTransactionEntity entity = inv.getArgument(0);
                    entity.setId(101L);
                    return entity;
                });

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .targetLifecycleState(CreditRewardLifecycleState.PENDING)
                .creditQuantity(new BigDecimal("150.00"))
                .reason("Referral interview qualification pending retention")
                .idempotencyKey("IDEM-AWARD-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto).isNotNull();
        assertThat(dto.getTransactionType()).isEqualTo(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD);
        assertThat(dto.getCreditQuantity()).isEqualByComparingTo("150.00");
        assertThat(dto.getSignedCreditDelta()).isEqualByComparingTo("150.00");
        assertThat(dto.getPendingBefore()).isEqualByComparingTo("100.00");
        assertThat(dto.getPendingAfter()).isEqualByComparingTo("250.00");
        assertThat(testWallet.getPendingCredits()).isEqualByComparingTo("250.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("500.00");
        verify(accountPositionRepository).save(testWallet);
        verify(auditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));
    }

    @Test
    @DisplayName("Record maturation moves credits from pending to available")
    void shouldRecordCreditMaturation() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-MATURE-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditLedgerTransactionEntity entity = inv.getArgument(0);
                    entity.setId(102L);
                    return entity;
                });

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("100.00"))
                .targetLifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .reason("90-day retention requirement completed")
                .idempotencyKey("IDEM-MATURE-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto).isNotNull();
        assertThat(dto.getTransactionType()).isEqualTo(HirrCreditTransactionType.CREDIT_MATURATION);
        assertThat(dto.getPendingBefore()).isEqualByComparingTo("100.00");
        assertThat(dto.getPendingAfter()).isEqualByComparingTo("0.00");
        assertThat(dto.getAvailableBefore()).isEqualByComparingTo("500.00");
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("600.00");
        assertThat(testWallet.getPendingCredits()).isEqualByComparingTo("0.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("600.00");
    }

    @Test
    @DisplayName("Maturation fails if pending credits are insufficient")
    void shouldRejectMaturationWhenInsufficientPendingCredits() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-MATURE-OVER")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("150.00")) // wallet only has 100.00 pending
                .reason("Attempt over maturation")
                .idempotencyKey("IDEM-MATURE-OVER")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Insufficient pending credits");
    }

    @Test
    @DisplayName("Credit reservation moves available credits to reserved")
    void shouldRecordCreditReservation() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-RES-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("200.00"))
                .reason("Candidate resume search subscription checkout lock")
                .idempotencyKey("IDEM-RES-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto.getAvailableBefore()).isEqualByComparingTo("500.00");
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("300.00");
        assertThat(dto.getReservedBefore()).isEqualByComparingTo("50.00");
        assertThat(dto.getReservedAfter()).isEqualByComparingTo("250.00");
        assertThat(dto.getSignedCreditDelta()).isEqualByComparingTo("-200.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("300.00");
        assertThat(testWallet.getReservedCredits()).isEqualByComparingTo("250.00");
    }

    @Test
    @DisplayName("Reservation fails when insufficient available credits")
    void shouldRejectReservationWhenInsufficientAvailableCredits() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-RES-OVER")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("600.00")) // wallet only has 500.00 available
                .reason("Attempt over reservation")
                .idempotencyKey("IDEM-RES-OVER")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Insufficient available credits");
    }

    @Test
    @DisplayName("Credit consumption decreases reserved credits and increases redeemed credits")
    void shouldRecordCreditConsumption() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-CONSUME-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("50.00")) // wallet has 50.00 reserved
                .reason("Feature redemption confirmed")
                .idempotencyKey("IDEM-CONSUME-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto.getReservedBefore()).isEqualByComparingTo("50.00");
        assertThat(dto.getReservedAfter()).isEqualByComparingTo("0.00");
        assertThat(dto.getSignedCreditDelta()).isEqualByComparingTo("-50.00");
        assertThat(testWallet.getReservedCredits()).isEqualByComparingTo("0.00");
        assertThat(testWallet.getRedeemedCredits()).isEqualByComparingTo("250.00");
    }

    @Test
    @DisplayName("Reservation release returns reserved credits back to available balance")
    void shouldRecordReservationRelease() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-REL-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .creditQuantity(new BigDecimal("50.00"))
                .reason("Checkout session expired without confirmation")
                .idempotencyKey("IDEM-REL-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto.getReservedBefore()).isEqualByComparingTo("50.00");
        assertThat(dto.getReservedAfter()).isEqualByComparingTo("0.00");
        assertThat(dto.getAvailableBefore()).isEqualByComparingTo("500.00");
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("550.00");
        assertThat(dto.getSignedCreditDelta()).isEqualByComparingTo("50.00");
        assertThat(testWallet.getReservedCredits()).isEqualByComparingTo("0.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("550.00");
    }

    @Test
    @DisplayName("Reward reversal handles available credit deduction and unrecovered deficit tracking")
    void shouldRecordRewardReversalWithUnrecoveredDeficitWhenSpent() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-REV-DEFICIT")).thenReturn(Optional.empty());
        testWallet.setAvailableCredits(new BigDecimal("100.00")); // wallet only has 100 available
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REWARD_REVERSAL)
                .creditQuantity(new BigDecimal("300.00")) // reversing 300
                .targetLifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .compensatedTransactionId(88L)
                .reason("Early termination clawback after partial spend")
                .idempotencyKey("IDEM-REV-DEFICIT")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, superAdminAuth);

        assertThat(dto.getAvailableBefore()).isEqualByComparingTo("100.00");
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("0.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("0.00");
        assertThat(testWallet.getUnrecoveredRedeemedCredits()).isEqualByComparingTo("200.00");
        assertThat(testWallet.getRecoveryRestrictionActive()).isTrue();
        assertThat(testWallet.getReversedCredits()).isEqualByComparingTo("300.00");
    }

    @Test
    @DisplayName("Credit expiration moves available credits to expiredCredits")
    void shouldRecordCreditExpiration() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-EXP-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .creditQuantity(new BigDecimal("50.00"))
                .reason("Credits reached 365-day inactivity expiration")
                .idempotencyKey("IDEM-EXP-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, superAdminAuth);

        assertThat(dto.getAvailableBefore()).isEqualByComparingTo("500.00");
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("450.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("450.00");
        assertThat(testWallet.getExpiredCredits()).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("Administrative credit adjustment increases or decreases balance with admin authority")
    void shouldExecuteAdminCreditAdjustment() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-ADMIN-ADJ-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 77L))
                .thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AdminCreditAdjustmentRequest req = AdminCreditAdjustmentRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .creditDelta(new BigDecimal("75.00"))
                .increaseBalance(true)
                .reason("Customer satisfaction courtesy grant")
                .idempotencyKey("IDEM-ADMIN-ADJ-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordAdminAdjustment(req, superAdminAuth);

        assertThat(dto.getTransactionType()).isEqualTo(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT);
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("575.00");
        assertThat(testWallet.getAvailableCredits()).isEqualByComparingTo("575.00");
    }

    @Test
    @DisplayName("Administrative credit adjustment is rejected for non-admin user")
    void shouldRejectAdminAdjustmentForNonAdminUser() {
        AdminCreditAdjustmentRequest req = AdminCreditAdjustmentRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .creditDelta(new BigDecimal("75.00"))
                .increaseBalance(true)
                .reason("Unauthorized adjustment attempt")
                .idempotencyKey("IDEM-ADMIN-UNAUTH")
                .build();

        assertThatThrownBy(() -> ledgerService.recordAdminAdjustment(req, userAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("SUPER_ADMIN or ADMIN");
    }

    @Test
    @DisplayName("Reconciliation correction commits compensating entry with admin authority")
    void shouldRecordReconciliationCorrection() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-RECON-CORR-1")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountReference("HCA-USR-77-ACTIVE")).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReconciliationCorrectionRequest req = ReconciliationCorrectionRequest.builder()
                .walletReference("HCA-USR-77-ACTIVE")
                .creditDelta(new BigDecimal("25.00"))
                .creditAccount(true)
                .reason("Reconciliation run discrepancy correction")
                .reconciliationRunReference("REC-20261108-001")
                .discrepancyCategory("UNPOSTED_EARNINGS")
                .idempotencyKey("IDEM-RECON-CORR-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordReconciliationCorrection(req, superAdminAuth);

        assertThat(dto.getTransactionType()).isEqualTo(HirrCreditTransactionType.CORRECTION_TRANSACTION);
        assertThat(dto.getAvailableAfter()).isEqualByComparingTo("525.00");
        assertThat(dto.getRelatedTransactionReference()).isEqualTo("REC-20261108-001");
    }

    @Test
    @DisplayName("Idempotent replay returns existing transaction on identical key and payload")
    void shouldReturnExistingTransactionOnIdempotentReplay() {
        HirrCreditLedgerTransactionEntity existing = HirrCreditLedgerTransactionEntity.builder()
                .id(999L)
                .transactionReference("CTX-EXISTING-001")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .idempotencyKey("IDEM-REPEAT-1")
                .build();

        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-REPEAT-1")).thenReturn(Optional.of(existing));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .reason("Replayed transaction")
                .idempotencyKey("IDEM-REPEAT-1")
                .build();

        HirrCreditLedgerTransactionDto dto = ledgerService.recordTransaction(req, userAuth);

        assertThat(dto.getTransactionReference()).isEqualTo("CTX-EXISTING-001");
        verifyNoInteractions(accountPositionRepository);
    }

    @Test
    @DisplayName("Idempotent key reuse with conflicting payload is strictly rejected")
    void shouldRejectIdempotentKeyReuseWithConflictingPayload() {
        HirrCreditLedgerTransactionEntity existing = HirrCreditLedgerTransactionEntity.builder()
                .id(999L)
                .transactionReference("CTX-EXISTING-001")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .idempotencyKey("IDEM-CONFLICT-1")
                .build();

        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-CONFLICT-1")).thenReturn(Optional.of(existing));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("250.00")) // different amount!
                .reason("Conflicting request")
                .idempotencyKey("IDEM-CONFLICT-1")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("previously used with a different transaction payload");
    }

    @Test
    @DisplayName("Invalid zero or negative credit quantities are rejected")
    void shouldRejectInvalidCreditQuantities() {
        RecordLedgerTransactionRequest zeroReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(BigDecimal.ZERO)
                .reason("Zero amount")
                .idempotencyKey("IDEM-ZERO")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(zeroReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must be strictly greater than zero");

        RecordLedgerTransactionRequest negReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("-10.00"))
                .reason("Negative amount")
                .idempotencyKey("IDEM-NEG")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(negReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must be strictly greater than zero");
    }

    @Test
    @DisplayName("Mutations are rejected when wallet is SUSPENDED or CLOSED")
    void shouldRejectMutationOnNonActiveWallet() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-SUSPENDED")).thenReturn(Optional.empty());
        testWallet.setWalletStatus(HirrCreditWalletStatus.SUSPENDED);
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("50.00"))
                .reason("Attempt reservation on suspended wallet")
                .idempotencyKey("IDEM-SUSPENDED")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("is currently SUSPENDED");
    }

    @Test
    @DisplayName("Cross-user wallet mutation and inspection is strictly forbidden")
    void shouldEnforceOwnershipAndTenantIsolation() {
        when(ledgerTransactionRepository.findByIdempotencyKey("IDEM-INTRUDER")).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(testWallet));

        RecordLedgerTransactionRequest req = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("50.00"))
                .reason("Unauthorized cross-user reservation")
                .idempotencyKey("IDEM-INTRUDER")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(req, otherUserAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("cannot operate on another user's credit wallet");
    }

    @Test
    @DisplayName("getWalletSummary returns authoritative balance metrics and transaction count")
    void shouldReturnAuthoritativeWalletSummary() {
        when(accountPositionRepository.findByAccountReference("HCA-USR-77-ACTIVE")).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.countByAccountPositionId(10L)).thenReturn(18L);

        HirrCreditLedgerSummaryDto summary = ledgerService.getWalletSummary("HCA-USR-77-ACTIVE", userAuth);

        assertThat(summary).isNotNull();
        assertThat(summary.getWalletReference()).isEqualTo("HCA-USR-77-ACTIVE");
        assertThat(summary.getAvailableCredits()).isEqualByComparingTo("500.00");
        assertThat(summary.getReservedCredits()).isEqualByComparingTo("50.00");
        assertThat(summary.getPendingCredits()).isEqualByComparingTo("100.00");
        assertThat(summary.getTotalPostedBalance()).isEqualByComparingTo("550.00"); // 500 + 50
        assertThat(summary.getTotalActiveBalance()).isEqualByComparingTo("650.00"); // 550 + 100
        assertThat(summary.getTotalTransactionsCount()).isEqualTo(18L);
    }

    @Test
    @DisplayName("getWalletTransactions returns paginated filtered ledger history")
    void shouldReturnPaginatedFilteredTransactions() {
        when(accountPositionRepository.findByAccountReference("HCA-USR-77-ACTIVE")).thenReturn(Optional.of(testWallet));
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(1L)
                .transactionReference("CTX-PAGED-001")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .idempotencyKey("IDEM-PAGED-1")
                .createdAt(LocalDateTime.now())
                .build();

        Page<HirrCreditLedgerTransactionEntity> pagedResult = new PageImpl<>(List.of(tx));
        when(ledgerTransactionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagedResult);

        LedgerTransactionFilterRequest filter = LedgerTransactionFilterRequest.builder()
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .build();

        Page<HirrCreditLedgerTransactionDto> result = ledgerService.getWalletTransactions(
                "HCA-USR-77-ACTIVE", filter, PageRequest.of(0, 10), userAuth
        );

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTransactionReference()).isEqualTo("CTX-PAGED-001");
    }
}

