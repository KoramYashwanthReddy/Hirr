package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReservationEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReservationRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditLedgerServiceImpl;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditReservationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditReservationServiceTest {

    @Mock
    private HirrCreditReservationRepository reservationRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditLedgerService ledgerService;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private HirrCreditReservationServiceImpl reservationService;

    private HirrCreditAccountPositionEntity testWallet;
    private HirrCreditReservationEntity testReservation;
    private Authentication adminAuth;
    private Authentication userAuth;
    private Authentication intruderAuth;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reservationService, "creditAwardRepository", creditAwardRepository);
        LocalDateTime now = LocalDateTime.now();

        testWallet = HirrCreditAccountPositionEntity.builder()
                .id(100L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("1000.00"))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .frozenForFraud(false)
                .build();

        testReservation = HirrCreditReservationEntity.builder()
                .id(500L)
                .reservationReference("CRES-TEST-001")
                .accountPositionId(100L)
                .walletReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .reservedCreditAmount(new BigDecimal("300.00"))
                .consumedCreditAmount(BigDecimal.ZERO.setScale(2))
                .releasedCreditAmount(BigDecimal.ZERO.setScale(2))
                .reservationState(CreditReservationState.RESERVED)
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_CHECKOUT")
                .businessOperationReference("SUB-ORD-123")
                .expiresAt(now.plusMinutes(15))
                .reservationTxReference("CTX-RES-INIT")
                .idempotencyKey("IDEM-RES-001")
                .build();

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(77L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());

        UserPrincipal intruderPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("intruder@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        intruderAuth = new UsernamePasswordAuthenticationToken(intruderPrincipal, null, intruderPrincipal.getAuthorities());
    }

    // =========================================================================
    // A. UNIT TESTS — RESERVATION, CONSUMPTION, RELEASE, REVERSAL, EXPIRATION
    // =========================================================================

    @Test
    @DisplayName("Create credit reservation successfully with sufficient available credits")
    void shouldCreateReservationSuccessfully() {
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.findByIdempotencyKey("IDEM-NEW-RES")).thenReturn(Optional.empty());
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-RES-001")
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("200.00"))
                .availableAfter(new BigDecimal("800.00"))
                .reservedAfter(new BigDecimal("200.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("200.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_PURCHASE")
                .idempotencyKey("IDEM-NEW-RES")
                .build();

        CreditReservationDto result = reservationService.createReservation(req, userAuth);

        assertThat(result.getReservationReference()).startsWith("CRES-");
        assertThat(result.getReservedCreditAmount()).isEqualByComparingTo("200.00");
        assertThat(result.getReservationState()).isEqualTo(CreditReservationState.RESERVED);
        assertThat(result.isIdempotentReplay()).isFalse();

        verify(ledgerService, times(1)).recordTransaction(any(), any());
        verify(eventPublisher, times(1)).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Reject reservation when available balance is insufficient")
    void shouldRejectReservationWhenAvailableBalanceInsufficient() {
        testWallet.setAvailableCredits(new BigDecimal("50.00"));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.findByIdempotencyKey("IDEM-INSUFFICIENT")).thenReturn(Optional.empty());

        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("200.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_PURCHASE")
                .idempotencyKey("IDEM-INSUFFICIENT")
                .build();

        assertThatThrownBy(() -> reservationService.createReservation(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Insufficient available credits");

        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Return idempotent replay when reservation with same idempotency key and payload already exists")
    void shouldReturnIdempotentReplayWhenSameKeyProvided() {
        when(reservationRepository.findByIdempotencyKey("IDEM-EXISTING")).thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findById(100L)).thenReturn(Optional.of(testWallet));

        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("300.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_CHECKOUT")
                .idempotencyKey("IDEM-EXISTING")
                .build();

        CreditReservationDto result = reservationService.createReservation(req, userAuth);

        assertThat(result.getReservationReference()).isEqualTo("CRES-TEST-001");
        assertThat(result.isIdempotentReplay()).isTrue();
        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Reject idempotency key reuse when reservation payload differs")
    void shouldRejectReservationIdempotencyKeyReuseWithDifferentPayload() {
        when(reservationRepository.findByIdempotencyKey("IDEM-EXISTING")).thenReturn(Optional.of(testReservation));

        CreateCreditReservationRequest reqWithDifferentAmount = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("450.00")) // testReservation has 300.00
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_CHECKOUT")
                .idempotencyKey("IDEM-EXISTING")
                .build();

        assertThatThrownBy(() -> reservationService.createReservation(reqWithDifferentAmount, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("previously used for a different reservation amount");
    }

    @Test
    @DisplayName("Reject duplicate active reservation for the same business operation reference")
    void shouldRejectDuplicateActiveReservationForSameBusinessOperation() {
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.findByIdempotencyKey("IDEM-DUP-OP")).thenReturn(Optional.empty());
        when(reservationRepository.findFirstByAccountPositionIdAndBusinessOperationTypeAndBusinessOperationReferenceAndReservationStateOrderByCreatedAtDesc(
                100L, "SUBSCRIPTION_CHECKOUT", "SUB-ORD-123", CreditReservationState.RESERVED
        )).thenReturn(Optional.of(testReservation));

        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("300.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_CHECKOUT")
                .businessOperationReference("SUB-ORD-123")
                .idempotencyKey("IDEM-DUP-OP")
                .build();

        assertThatThrownBy(() -> reservationService.createReservation(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Duplicate active reservation");

        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Reject reservation when wallet is frozen for fraud or unauthorized user")
    void shouldRejectReservationOnFrozenWalletAndUnauthorizedAccess() {
        testWallet.setFrozenForFraud(true);
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.findByIdempotencyKey("IDEM-FROZEN")).thenReturn(Optional.empty());

        CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("100.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_PURCHASE")
                .idempotencyKey("IDEM-FROZEN")
                .build();

        assertThatThrownBy(() -> reservationService.createReservation(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("frozen for fraud review");

        testWallet.setFrozenForFraud(false);
        assertThatThrownBy(() -> reservationService.createReservation(req, intruderAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Access denied to wallet");
    }

    @Test
    @DisplayName("Consume active reservation successfully and update ledger")
    void shouldConsumeReservationSuccessfully() {
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-CONS-001")
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("300.00"))
                .availableAfter(new BigDecimal("700.00"))
                .reservedAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        ConsumeCreditReservationRequest req = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .idempotencyKey("IDEM-CONS-001")
                .releaseRemainingUnconsumed(false)
                .build();

        CreditConsumptionResultDto result = reservationService.consumeReservation(req, userAuth);

        assertThat(result.getReservationReference()).isEqualTo("CRES-TEST-001");
        assertThat(result.getConsumedCreditAmount()).isEqualByComparingTo("300.00");
        assertThat(result.getReservationState()).isEqualTo(CreditReservationState.CONSUMED);
        assertThat(result.getConsumptionLedgerTxReference()).isEqualTo("CTX-CONS-001");
        assertThat(result.isIdempotentReplay()).isFalse();

        verify(ledgerService, times(1)).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Reject consumption of a released reservation or unrelated business operation")
    void shouldRejectConsumptionOfReleasedReservationOrMismatchedOperation() {
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));

        // 1. Mismatched businessOperationReference
        ConsumeCreditReservationRequest wrongOpReq = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .businessOperationReference("UNRELATED-OP-999")
                .idempotencyKey("IDEM-CONS-WRONG-OP")
                .build();

        assertThatThrownBy(() -> reservationService.consumeReservation(wrongOpReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("unrelated businessOperationReference");

        // 2. Released reservation
        testReservation.setReservationState(CreditReservationState.RELEASED);
        ConsumeCreditReservationRequest releasedReq = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .idempotencyKey("IDEM-CONS-REL")
                .build();

        assertThatThrownBy(() -> reservationService.consumeReservation(releasedReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Cannot consume reservation in state RELEASED");
    }

    @Test
    @DisplayName("Handle duplicate consumption: idempotent replay on same key, reject on second consumption with new key")
    void shouldHandleDuplicateConsumptionCorrectly() {
        testReservation.setReservationState(CreditReservationState.CONSUMED);
        testReservation.setConsumedCreditAmount(new BigDecimal("300.00"));
        testReservation.setConsumptionTxReference("CTX-CONS-001");

        HirrCreditLedgerTransactionEntity committedTx = HirrCreditLedgerTransactionEntity.builder()
                .id(700L)
                .transactionReference("CTX-CONS-001")
                .creditQuantity(new BigDecimal("300.00"))
                .idempotencyKey("TX:CONS:IDEM-CONS-001")
                .build();

        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(ledgerTransactionRepository.findByIdempotencyKey("TX:CONS:IDEM-CONS-001"))
                .thenReturn(Optional.of(committedTx));

        // 1. Retry with same idempotencyKey -> returns idempotent replay without deducting again
        ConsumeCreditReservationRequest retryReq = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .idempotencyKey("IDEM-CONS-001")
                .build();

        CreditConsumptionResultDto replay = reservationService.consumeReservation(retryReq, userAuth);
        assertThat(replay.isIdempotentReplay()).isTrue();
        assertThat(replay.getConsumedCreditAmount()).isEqualByComparingTo("300.00");
        verify(ledgerService, never()).recordTransaction(any(), any());

        // 2. Attempt second consumption with a DIFFERENT idempotencyKey -> rejected!
        when(ledgerTransactionRepository.findByIdempotencyKey("TX:CONS:IDEM-CONS-SECOND"))
                .thenReturn(Optional.empty());
        when(ledgerTransactionRepository.findByTransactionReference("CTX-CONS-001"))
                .thenReturn(Optional.of(committedTx));

        ConsumeCreditReservationRequest duplicateReq = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .idempotencyKey("IDEM-CONS-SECOND")
                .build();

        assertThatThrownBy(() -> reservationService.consumeReservation(duplicateReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("has already been consumed");
    }

    @Test
    @DisplayName("Reject consumption when reservation has expired")
    void shouldRejectConsumptionWhenExpired() {
        testReservation.setExpiresAt(LocalDateTime.now().minusMinutes(10));
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));

        ConsumeCreditReservationRequest req = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .idempotencyKey("IDEM-CONS-EXP")
                .build();

        assertThatThrownBy(() -> reservationService.consumeReservation(req, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("expired");

        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Consume partial amount and auto-release remaining unconsumed balance")
    void shouldConsumeReservationAndReleaseRemainingPortion() {
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto consTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-CONS-200")
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("200.00"))
                .availableAfter(new BigDecimal("700.00"))
                .reservedAfter(new BigDecimal("100.00"))
                .build();

        HirrCreditLedgerTransactionDto relTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REL-100")
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .creditQuantity(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("800.00"))
                .reservedAfter(BigDecimal.ZERO.setScale(2))
                .build();

        when(ledgerService.recordTransaction(any(), any()))
                .thenReturn(consTx)
                .thenReturn(relTx);

        ConsumeCreditReservationRequest req = ConsumeCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .consumptionAmount(new BigDecimal("200.00"))
                .releaseRemainingUnconsumed(true)
                .idempotencyKey("IDEM-CONS-PARTIAL")
                .build();

        CreditConsumptionResultDto result = reservationService.consumeReservation(req, userAuth);

        assertThat(result.getConsumedCreditAmount()).isEqualByComparingTo("200.00");
        assertThat(result.getReleasedRemainingAmount()).isEqualByComparingTo("100.00");
        assertThat(result.getWalletAvailableCreditsAfter()).isEqualByComparingTo("800.00");
        assertThat(result.getWalletReservedCreditsAfter()).isEqualByComparingTo("0.00");
        assertThat(result.getConsumptionLedgerTxReference()).isEqualTo("CTX-CONS-200");
        assertThat(result.getReleaseLedgerTxReference()).isEqualTo("CTX-REL-100");

        verify(ledgerService, times(2)).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Release reservation successfully and handle duplicate release safely")
    void shouldReleaseReservationSuccessfullyAndRejectDuplicateRelease() {
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto relTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REL-001")
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .creditQuantity(new BigDecimal("300.00"))
                .availableAfter(new BigDecimal("1000.00"))
                .reservedAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(relTx);

        ReleaseCreditReservationRequest req = ReleaseCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .releaseReason("User cancelled checkout")
                .idempotencyKey("IDEM-REL-001")
                .build();

        CreditReservationReleaseResultDto result = reservationService.releaseReservation(req, userAuth);

        assertThat(result.getReservationReference()).isEqualTo("CRES-TEST-001");
        assertThat(result.getReleasedAmount()).isEqualByComparingTo("300.00");
        assertThat(result.getReservationState()).isEqualTo(CreditReservationState.RELEASED);
        assertThat(result.getReleaseLedgerTxReference()).isEqualTo("CTX-REL-001");

        // Now test duplicate release with a new idempotency key -> rejected!
        HirrCreditLedgerTransactionEntity committedRel = HirrCreditLedgerTransactionEntity.builder()
                .id(800L)
                .transactionReference("CTX-REL-001")
                .creditQuantity(new BigDecimal("300.00"))
                .idempotencyKey("TX:REL:IDEM-REL-001")
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-REL-001"))
                .thenReturn(Optional.of(committedRel));

        ReleaseCreditReservationRequest secondReleaseReq = ReleaseCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .releaseReason("Duplicate release attempt")
                .idempotencyKey("IDEM-REL-002")
                .build();

        assertThatThrownBy(() -> reservationService.releaseReservation(secondReleaseReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("has already been released");

        verify(ledgerService, times(1)).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Reverse consumption transaction via REDEMPTION_REFUND compensating entry and support partial reversal")
    void shouldReverseConsumptionViaRedemptionRefundAndSupportPartialReversal() {
        HirrCreditLedgerTransactionEntity origTx = HirrCreditLedgerTransactionEntity.builder()
                .id(999L)
                .transactionReference("CTX-ORIG-CONS")
                .accountPositionId(100L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("250.00"))
                .build();

        when(ledgerTransactionRepository.findByTransactionReference("CTX-ORIG-CONS"))
                .thenReturn(Optional.of(origTx));
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(999L))
                .thenReturn(List.of());
        when(ledgerTransactionRepository.findByIdempotencyKey("TX:REV:IDEM-REV-001"))
                .thenReturn(Optional.empty());
        when(accountPositionRepository.findById(100L)).thenReturn(Optional.of(testWallet));

        HirrCreditLedgerTransactionDto compTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-COMP-REFUND")
                .walletReference("HCA-USR-77-ACTIVE")
                .transactionType(HirrCreditTransactionType.REDEMPTION_REFUND)
                .creditQuantity(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("1100.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any()))
                .thenReturn(compTx);

        ReverseCreditTransactionRequest req = ReverseCreditTransactionRequest.builder()
                .originalTransactionReference("CTX-ORIG-CONS")
                .reversalAmount(new BigDecimal("100.00"))
                .reversalReasonType(CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE)
                .reversalReasonNotes("Partial refund for unused quota")
                .idempotencyKey("IDEM-REV-001")
                .build();

        CreditTransactionReversalDto result = reservationService.reverseTransaction(req, adminAuth);

        assertThat(result.getOriginalTransactionReference()).isEqualTo("CTX-ORIG-CONS");
        assertThat(result.getCompensatingTransactionReference()).isEqualTo("CTX-COMP-REFUND");
        assertThat(result.getCompensatingTransactionType()).isEqualTo(HirrCreditTransactionType.REDEMPTION_REFUND);
        assertThat(result.getReversalAmount()).isEqualByComparingTo("100.00");
        assertThat(result.getCumulativeReversedAmount()).isEqualByComparingTo("100.00");
        assertThat(result.getOriginalTransactionAmount()).isEqualByComparingTo("250.00");
        assertThat(result.getWalletReference()).isEqualTo("HCA-USR-77-ACTIVE");

        verify(ledgerService, times(1)).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Reject reversal when cumulative reversals exceed original transaction amount or ineligible type")
    void shouldRejectReversalWhenCumulativeAmountExceedsOriginalOrIneligibleType() {
        HirrCreditLedgerTransactionEntity origTx = HirrCreditLedgerTransactionEntity.builder()
                .id(999L)
                .transactionReference("CTX-ORIG-CONS")
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("250.00"))
                .build();

        HirrCreditLedgerTransactionEntity priorRev = HirrCreditLedgerTransactionEntity.builder()
                .id(1001L)
                .compensatedTransactionId(999L)
                .creditQuantity(new BigDecimal("200.00"))
                .build();

        when(ledgerTransactionRepository.findByTransactionReference("CTX-ORIG-CONS"))
                .thenReturn(Optional.of(origTx));
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(999L))
                .thenReturn(List.of(priorRev));
        when(ledgerTransactionRepository.findByIdempotencyKey("TX:REV:IDEM-REV-EXCESS"))
                .thenReturn(Optional.empty());

        ReverseCreditTransactionRequest excessReq = ReverseCreditTransactionRequest.builder()
                .originalTransactionReference("CTX-ORIG-CONS")
                .reversalAmount(new BigDecimal("100.00")) // 200 already reversed + 100 > 250!
                .reversalReasonType(CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE)
                .reversalReasonNotes("Attempt excessive refund")
                .idempotencyKey("IDEM-REV-EXCESS")
                .build();

        assertThatThrownBy(() -> reservationService.reverseTransaction(excessReq, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("exceeds maximum eligible reversible amount");

        // Ineligible transaction type (e.g. CREDIT_RESERVATION)
        HirrCreditLedgerTransactionEntity resTx = HirrCreditLedgerTransactionEntity.builder()
                .id(1002L)
                .transactionReference("CTX-RES-ONLY")
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("100.00"))
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-RES-ONLY"))
                .thenReturn(Optional.of(resTx));

        ReverseCreditTransactionRequest ineligibleReq = ReverseCreditTransactionRequest.builder()
                .originalTransactionReference("CTX-RES-ONLY")
                .reversalReasonType(CreditReversalReasonType.ADMINISTRATIVE_CORRECTION)
                .reversalReasonNotes("Cannot reverse reservation directly; must release")
                .idempotencyKey("IDEM-REV-INELIG")
                .build();

        assertThatThrownBy(() -> reservationService.reverseTransaction(ineligibleReq, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("is not eligible for reversal");
    }

    @Test
    @DisplayName("Module 63 integration: prevent reserving expired allocations and expire released credits whose allocation expired")
    void shouldIntegrateWithModule63CreditAllocationExpiration() {
        LocalDateTime now = LocalDateTime.now();
        ReferralCreditAwardRecordEntity expiredUnsweptAward = ReferralCreditAwardRecordEntity.builder()
                .id(300L)
                .creditAwardReference("RCA-EXP-300")
                .accountPositionId(100L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .companyId(10L)
                .referrerUserId(77L)
                .referralSubmissionId(50L)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .creditQuantity(new BigDecimal("900.00"))
                .availableCreditQuantity(new BigDecimal("900.00"))
                .expiredCreditQuantity(BigDecimal.ZERO.setScale(2))
                .expirationAt(now.minusHours(2)) // already past expiry!
                .build();

        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(creditAwardRepository.findByAccountPositionIdAndLifecycleStateOrderByExpirationAtAsc(
                100L, CreditRewardLifecycleState.AVAILABLE
        )).thenReturn(List.of(expiredUnsweptAward));

        // 1. Wallet has 1000.00 available, but 900.00 belongs to an expired unswept allocation -> only 100.00 spendable!
        CreateCreditReservationRequest reserveReq = CreateCreditReservationRequest.builder()
                .accountPositionId(100L)
                .amount(new BigDecimal("250.00"))
                .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                .businessOperationType("SUBSCRIPTION_CHECKOUT")
                .idempotencyKey("IDEM-RES-EXP-ALLOC")
                .build();

        assertThatThrownBy(() -> reservationService.createReservation(reserveReq, userAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Insufficient available credits (100.00)");

        // 2. When releasing an existing 300.00 reservation while underlying allocation has expired, credits are immediately expired
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto relTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REL-300")
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .creditQuantity(new BigDecimal("300.00"))
                .availableAfter(new BigDecimal("1000.00"))
                .reservedAfter(BigDecimal.ZERO.setScale(2))
                .build();
        HirrCreditLedgerTransactionDto expTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-EXP-ON-REL-300")
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .creditQuantity(new BigDecimal("300.00"))
                .availableAfter(new BigDecimal("700.00"))
                .reservedAfter(BigDecimal.ZERO.setScale(2))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any()))
                .thenReturn(relTx)
                .thenReturn(expTx);

        ReleaseCreditReservationRequest relReq = ReleaseCreditReservationRequest.builder()
                .reservationReference("CRES-TEST-001")
                .releaseReason("Operation timed out after allocation expired")
                .idempotencyKey("IDEM-REL-WITH-EXP")
                .build();

        CreditReservationReleaseResultDto relResult = reservationService.releaseReservation(relReq, userAuth);
        assertThat(relResult.getReleasedAmount()).isEqualByComparingTo("300.00");
        assertThat(relResult.getWalletAvailableCreditsAfter()).isEqualByComparingTo("700.00");
        assertThat(expiredUnsweptAward.getExpiredCreditQuantity()).isEqualByComparingTo("300.00");
    }

    @Test
    @DisplayName("Sweep expired reservations and release held credits into EXPIRED reservation state")
    void shouldSweepExpiredReservations() {
        when(reservationRepository.findActiveReservationsPastExpiry(any(), any()))
                .thenReturn(List.of(testReservation));
        when(reservationRepository.findWithLockByReservationReference("CRES-TEST-001"))
                .thenReturn(Optional.of(testReservation));
        when(accountPositionRepository.findWithLockById(100L)).thenReturn(Optional.of(testWallet));
        when(reservationRepository.save(any(HirrCreditReservationEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto relTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-SWEEP-REL")
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .creditQuantity(new BigDecimal("300.00"))
                .availableAfter(new BigDecimal("1000.00"))
                .reservedAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(), any())).thenReturn(relTx);

        ReservationExpirationSweepResultDto result = reservationService.sweepExpiredReservations(50, adminAuth);

        assertThat(result.getProcessedCount()).isEqualTo(1);
        assertThat(result.getReleasedCount()).isEqualTo(1);
        assertThat(result.getTotalCreditsReleased()).isEqualByComparingTo("300.00");
        assertThat(result.getReleasedReservationReferences()).contains("CRES-TEST-001");
        assertThat(testReservation.getReservationState()).isEqualTo(CreditReservationState.EXPIRED);
    }

    // =========================================================================
    // B & C. CONCURRENCY & ATOMIC LEDGER INVARIANT TESTS
    // =========================================================================

    @Test
    @DisplayName("Concurrency protection: competing reservations on wallet with 100 credits cannot both reserve 80 credits")
    void shouldPreventConcurrentOverspendingReservations() throws InterruptedException {
        // Real LedgerService + ReservationService sharing synchronized in-memory state simulating DB row locks
        HirrCreditAccountPositionEntity sharedWallet = HirrCreditAccountPositionEntity.builder()
                .id(100L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("100.00"))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .frozenForFraud(false)
                .build();

        Object walletRowLock = new Object();
        Map<String, HirrCreditReservationEntity> reservationsByKey = new ConcurrentHashMap<>();
        Map<String, HirrCreditLedgerTransactionEntity> ledgerByKey = new ConcurrentHashMap<>();
        AtomicLong idGen = new AtomicLong(1);

        HirrCreditAccountPositionRepository syncAcctRepo = mock(HirrCreditAccountPositionRepository.class);
        HirrCreditLedgerTransactionRepository syncTxRepo = mock(HirrCreditLedgerTransactionRepository.class);
        HirrCreditReservationRepository syncResRepo = mock(HirrCreditReservationRepository.class);
        HirrCreditDomainAuditLogRepository noopAuditRepo = mock(HirrCreditDomainAuditLogRepository.class);
        CompanyMemberRepository noopMemberRepo = mock(CompanyMemberRepository.class);
        ApplicationEventPublisher noopPublisher = mock(ApplicationEventPublisher.class);

        when(syncAcctRepo.findWithLockById(100L)).thenReturn(Optional.of(sharedWallet));
        when(syncAcctRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(syncTxRepo.findByIdempotencyKey(any())).thenAnswer(inv -> Optional.ofNullable(ledgerByKey.get(inv.getArgument(0))));
        when(syncTxRepo.save(any(HirrCreditLedgerTransactionEntity.class))).thenAnswer(inv -> {
            HirrCreditLedgerTransactionEntity tx = inv.getArgument(0);
            tx.setId(idGen.getAndIncrement());
            ledgerByKey.put(tx.getIdempotencyKey(), tx);
            return tx;
        });
        when(syncResRepo.findByIdempotencyKey(any())).thenAnswer(inv -> Optional.ofNullable(reservationsByKey.get(inv.getArgument(0))));
        when(syncResRepo.save(any(HirrCreditReservationEntity.class))).thenAnswer(inv -> {
            HirrCreditReservationEntity res = inv.getArgument(0);
            res.setId(idGen.getAndIncrement());
            reservationsByKey.put(res.getIdempotencyKey(), res);
            return res;
        });

        HirrCreditLedgerServiceImpl realLedgerService = new HirrCreditLedgerServiceImpl(
                syncAcctRepo, syncTxRepo, noopAuditRepo, noopMemberRepo
        );
        HirrCreditReservationServiceImpl realReservationService = new HirrCreditReservationServiceImpl(
                syncResRepo, syncAcctRepo, realLedgerService, syncTxRepo, noopAuditRepo, noopMemberRepo, noopPublisher
        );

        int threads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    CreateCreditReservationRequest req = CreateCreditReservationRequest.builder()
                            .accountPositionId(100L)
                            .amount(new BigDecimal("80.00"))
                            .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                            .businessOperationType("CONCURRENT_CHECKOUT")
                            .businessOperationReference("ORD-" + idx)
                            .idempotencyKey("CONC-RES-" + idx)
                            .build();
                    // Simulate PostgreSQL PESSIMISTIC_WRITE row lock on wallet position
                    synchronized (walletRowLock) {
                        realReservationService.createReservation(req, userAuth);
                    }
                    successCount.incrementAndGet();
                } catch (ReferralDomainException ex) {
                    failureCount.incrementAndGet();
                } catch (Exception ex) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(5, TimeUnit.SECONDS);
        executor.shutdownNow();

        // Only 1 thread can reserve 80.00 out of 100.00; the other 4 MUST fail with insufficient available credits
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(4);
        assertThat(sharedWallet.getAvailableCredits()).isEqualByComparingTo("20.00");
        assertThat(sharedWallet.getReservedCredits()).isEqualByComparingTo("80.00");
        // Posted balance (Available + Reserved) invariant remains 100.00
        assertThat(sharedWallet.getAvailableCredits().add(sharedWallet.getReservedCredits()))
                .isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("Concurrency protection: concurrent consumption, release, and reversal preserve exact balance invariants")
    void shouldPreserveBalanceInvariantsAcrossFullAtomicLifecycleAndConcurrentReversals() throws InterruptedException {
        HirrCreditAccountPositionEntity sharedWallet = HirrCreditAccountPositionEntity.builder()
                .id(100L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .frozenForFraud(false)
                .build();

        Object dbLock = new Object();
        Map<String, HirrCreditReservationEntity> reservationsByRef = new ConcurrentHashMap<>();
        Map<String, HirrCreditReservationEntity> reservationsByIdem = new ConcurrentHashMap<>();
        Map<String, HirrCreditLedgerTransactionEntity> ledgerByRef = new ConcurrentHashMap<>();
        Map<String, HirrCreditLedgerTransactionEntity> ledgerByIdem = new ConcurrentHashMap<>();
        List<HirrCreditLedgerTransactionEntity> allLedgerTxs = Collections.synchronizedList(new ArrayList<>());
        AtomicLong idGen = new AtomicLong(1);

        HirrCreditAccountPositionRepository syncAcctRepo = mock(HirrCreditAccountPositionRepository.class);
        HirrCreditLedgerTransactionRepository syncTxRepo = mock(HirrCreditLedgerTransactionRepository.class);
        HirrCreditReservationRepository syncResRepo = mock(HirrCreditReservationRepository.class);
        HirrCreditDomainAuditLogRepository noopAuditRepo = mock(HirrCreditDomainAuditLogRepository.class);
        CompanyMemberRepository noopMemberRepo = mock(CompanyMemberRepository.class);
        ApplicationEventPublisher noopPublisher = mock(ApplicationEventPublisher.class);

        when(syncAcctRepo.findWithLockById(100L)).thenReturn(Optional.of(sharedWallet));
        when(syncAcctRepo.findById(100L)).thenReturn(Optional.of(sharedWallet));
        when(syncAcctRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(syncTxRepo.findByIdempotencyKey(any())).thenAnswer(inv -> Optional.ofNullable(ledgerByIdem.get(inv.getArgument(0))));
        when(syncTxRepo.findByTransactionReference(any())).thenAnswer(inv -> Optional.ofNullable(ledgerByRef.get(inv.getArgument(0))));
        when(syncTxRepo.findByCompensatedTransactionIdOrderByCreatedAtAsc(any())).thenAnswer(inv -> {
            Long origId = inv.getArgument(0);
            synchronized (allLedgerTxs) {
                return allLedgerTxs.stream()
                        .filter(t -> origId.equals(t.getCompensatedTransactionId()))
                        .toList();
            }
        });
        when(syncTxRepo.save(any(HirrCreditLedgerTransactionEntity.class))).thenAnswer(inv -> {
            HirrCreditLedgerTransactionEntity tx = inv.getArgument(0);
            if (tx.getId() == null) {
                tx.setId(idGen.getAndIncrement());
            }
            ledgerByRef.put(tx.getTransactionReference(), tx);
            ledgerByIdem.put(tx.getIdempotencyKey(), tx);
            allLedgerTxs.add(tx);
            return tx;
        });

        when(syncResRepo.findByIdempotencyKey(any())).thenAnswer(inv -> Optional.ofNullable(reservationsByIdem.get(inv.getArgument(0))));
        when(syncResRepo.findWithLockByReservationReference(any())).thenAnswer(inv -> Optional.ofNullable(reservationsByRef.get(inv.getArgument(0))));
        when(syncResRepo.save(any(HirrCreditReservationEntity.class))).thenAnswer(inv -> {
            HirrCreditReservationEntity res = inv.getArgument(0);
            if (res.getId() == null) {
                res.setId(idGen.getAndIncrement());
            }
            reservationsByRef.put(res.getReservationReference(), res);
            reservationsByIdem.put(res.getIdempotencyKey(), res);
            return res;
        });

        HirrCreditLedgerServiceImpl realLedgerService = new HirrCreditLedgerServiceImpl(
                syncAcctRepo, syncTxRepo, noopAuditRepo, noopMemberRepo
        );
        HirrCreditReservationServiceImpl realReservationService = new HirrCreditReservationServiceImpl(
                syncResRepo, syncAcctRepo, realLedgerService, syncTxRepo, noopAuditRepo, noopMemberRepo, noopPublisher
        );

        // 1. Reserve 200.00 credits
        CreditReservationDto resDto = realReservationService.createReservation(
                CreateCreditReservationRequest.builder()
                        .accountPositionId(100L)
                        .amount(new BigDecimal("200.00"))
                        .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                        .businessOperationType("FEATURED_LISTING")
                        .businessOperationReference("JOB-555")
                        .idempotencyKey("FULL-FLOW-RES-1")
                        .build(),
                userAuth
        );
        assertThat(sharedWallet.getAvailableCredits()).isEqualByComparingTo("300.00");
        assertThat(sharedWallet.getReservedCredits()).isEqualByComparingTo("200.00");

        // 2. Consume 200.00 credits
        CreditConsumptionResultDto consDto = realReservationService.consumeReservation(
                ConsumeCreditReservationRequest.builder()
                        .reservationReference(resDto.getReservationReference())
                        .idempotencyKey("FULL-FLOW-CONS-1")
                        .build(),
                userAuth
        );
        assertThat(sharedWallet.getAvailableCredits()).isEqualByComparingTo("300.00");
        assertThat(sharedWallet.getReservedCredits()).isEqualByComparingTo("0.00");
        assertThat(sharedWallet.getRedeemedCredits()).isEqualByComparingTo("200.00");

        // 3. Simulate 4 concurrent threads attempting to reverse 150.00 each from the 200.00 consumption
        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger revSuccess = new AtomicInteger(0);
        AtomicInteger revRejected = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    ReverseCreditTransactionRequest revReq = ReverseCreditTransactionRequest.builder()
                            .originalTransactionReference(consDto.getConsumptionLedgerTxReference())
                            .reversalAmount(new BigDecimal("150.00"))
                            .reversalReasonType(CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE)
                            .reversalReasonNotes("Concurrent reversal test " + idx)
                            .idempotencyKey("CONC-REV-" + idx)
                            .build();
                    synchronized (dbLock) {
                        realReservationService.reverseTransaction(revReq, adminAuth);
                    }
                    revSuccess.incrementAndGet();
                } catch (ReferralDomainException ex) {
                    revRejected.incrementAndGet();
                } catch (Exception ex) {
                    revRejected.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(5, TimeUnit.SECONDS);
        executor.shutdownNow();

        // Only 1 reversal of 150.00 can succeed (leaving 50.00 max reversible, so other 150.00 requests fail!)
        assertThat(revSuccess.get()).isEqualTo(1);
        assertThat(revRejected.get()).isEqualTo(3);
        assertThat(sharedWallet.getAvailableCredits()).isEqualByComparingTo("450.00");
        assertThat(sharedWallet.getRedeemedCredits()).isEqualByComparingTo("50.00");
    }
}
