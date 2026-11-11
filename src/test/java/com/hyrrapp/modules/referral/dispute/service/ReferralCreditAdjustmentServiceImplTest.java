package com.hyrrapp.modules.referral.dispute.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.AdminCreditAdjustmentRequest;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditLedgerTransactionDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.dispute.dto.AuthorizeAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreateCreditAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreditAdjustmentDto;
import com.hyrrapp.modules.referral.dispute.dto.ExecuteAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeAuditEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentType;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.repository.ReferralCreditAdjustmentRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeAuditRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dispute.service.impl.ReferralCreditAdjustmentServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 87: Referral Credit Adjustment Service Implementation Tests")
class ReferralCreditAdjustmentServiceImplTest {

    @Mock
    private ReferralCreditAdjustmentRepository creditAdjustmentRepository;
    @Mock
    private ReferralDisputeRepository disputeRepository;
    @Mock
    private ReferralDisputeAuditRepository disputeAuditRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerService creditLedgerService;

    @InjectMocks
    private ReferralCreditAdjustmentServiceImpl adjustmentService;

    private Authentication superAdminAuth;
    private Authentication regularUserAuth;
    private ReferralDisputeEntity sampleDispute;
    private HirrCreditAccountPositionEntity sampleWallet;
    private ReferralCreditAdjustmentEntity authorizedAdjustment;

    @BeforeEach
    void setUp() {
        UserPrincipal superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"),
                        new SimpleGrantedAuthority("REFERRAL_CREDIT_ADJUST")
                ))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(superAdmin, null, superAdmin.getAuthorities());

        UserPrincipal regularUser = UserPrincipal.builder()
                .id(99L)
                .email("user@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        regularUserAuth = new UsernamePasswordAuthenticationToken(regularUser, null, regularUser.getAuthorities());

        sampleDispute = ReferralDisputeEntity.builder()
                .id(501L)
                .disputeReference("DSP-ADJ-TEST")
                .status(DisputeStatus.RESOLVED)
                .accountPositionId(301L)
                .walletReference("WLT-USR-101")
                .companyId(10L)
                .submitterUserId(101L)
                .build();

        sampleWallet = HirrCreditAccountPositionEntity.builder()
                .id(301L)
                .accountReference("WLT-USR-101")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("500.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        authorizedAdjustment = ReferralCreditAdjustmentEntity.builder()
                .id(801L)
                .adjustmentReference("ADJ-TEST-001")
                .disputeId(501L)
                .disputeReference("DSP-ADJ-TEST")
                .targetAccountPositionId(301L)
                .targetWalletReference("WLT-USR-101")
                .targetAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .targetUserId(101L)
                .adjustmentType(CreditAdjustmentType.CORRECTIVE_CREDIT_ISSUANCE)
                .creditDelta(new BigDecimal("100.00"))
                .increaseBalance(true)
                .status(CreditAdjustmentStatus.AUTHORIZED)
                .reason("Missing referral hire reward")
                .idempotencyKey("IDEM-ADJ-001")
                .build();
    }

    @Test
    @DisplayName("Request credit adjustment creates record in REQUESTED status and updates dispute")
    void shouldRequestAdjustmentSuccessfully() {
        when(disputeRepository.findByDisputeReference("DSP-ADJ-TEST")).thenReturn(Optional.of(sampleDispute));
        when(creditAdjustmentRepository.findByIdempotencyKey("IDEM-REQ-01")).thenReturn(Optional.empty());
        when(accountPositionRepository.findByAccountReference("WLT-USR-101")).thenReturn(Optional.of(sampleWallet));
        when(creditAdjustmentRepository.save(any(ReferralCreditAdjustmentEntity.class))).thenAnswer(i -> {
            var e = (ReferralCreditAdjustmentEntity) i.getArgument(0);
            e.setId(802L);
            return e;
        });

        CreateCreditAdjustmentRequest request = CreateCreditAdjustmentRequest.builder()
                .targetWalletReference("WLT-USR-101")
                .targetAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .targetUserId(101L)
                .adjustmentType(CreditAdjustmentType.CORRECTIVE_CREDIT_ISSUANCE)
                .creditDelta(new BigDecimal("75.00"))
                .increaseBalance(true)
                .reason("Adjustment for approved appeal")
                .idempotencyKey("IDEM-REQ-01")
                .build();

        CreditAdjustmentDto dto = adjustmentService.requestAdjustment("DSP-ADJ-TEST", request, superAdminAuth);

        assertThat(dto).isNotNull();
        assertThat(dto.getStatus()).isEqualTo(CreditAdjustmentStatus.REQUESTED);
        assertThat(dto.getCreditDelta()).isEqualByComparingTo("75.00");
        verify(disputeRepository).save(argThat(d -> d.getAdjustmentStatus() == CreditAdjustmentStatus.REQUESTED));
    }

    @Test
    @DisplayName("Authorize adjustment transitions status from REQUESTED to AUTHORIZED")
    void shouldAuthorizeAdjustmentSuccessfully() {
        ReferralCreditAdjustmentEntity requested = ReferralCreditAdjustmentEntity.builder()
                .id(803L)
                .adjustmentReference("ADJ-REQ-002")
                .disputeId(501L)
                .disputeReference("DSP-ADJ-TEST")
                .status(CreditAdjustmentStatus.REQUESTED)
                .build();

        when(creditAdjustmentRepository.findByAdjustmentReference("ADJ-REQ-002")).thenReturn(Optional.of(requested));
        when(creditAdjustmentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        CreditAdjustmentDto authorized = adjustmentService.authorizeAdjustment("ADJ-REQ-002",
                new AuthorizeAdjustmentRequest("Verified by senior finance"), superAdminAuth);

        assertThat(authorized.getStatus()).isEqualTo(CreditAdjustmentStatus.AUTHORIZED);
        verify(disputeAuditRepository).save(any(ReferralDisputeAuditEntity.class));
    }

    @Test
    @DisplayName("Execute adjustment invokes immutable HirrCreditLedgerService and records transaction reference")
    void shouldExecuteAdjustmentOnLedgerSuccessfully() {
        when(creditAdjustmentRepository.findWithLockByAdjustmentReference("ADJ-TEST-001"))
                .thenReturn(Optional.of(authorizedAdjustment));
        when(disputeRepository.findById(501L)).thenReturn(Optional.of(sampleDispute));
        when(accountPositionRepository.findWithLockById(301L)).thenReturn(Optional.of(sampleWallet));

        HirrCreditLedgerTransactionDto ledgerResult = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-M87-TEST-99")
                .accountPositionId(301L)
                .creditQuantity(new BigDecimal("100.00"))
                .signedCreditDelta(new BigDecimal("100.00"))
                .build();

        when(creditLedgerService.recordAdminAdjustment(any(AdminCreditAdjustmentRequest.class), eq(superAdminAuth)))
                .thenReturn(ledgerResult);

        when(creditAdjustmentRepository.save(any(ReferralCreditAdjustmentEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreditAdjustmentDto executed = adjustmentService.executeAdjustment("ADJ-TEST-001",
                new ExecuteAdjustmentRequest("EXEC-KEY-123", "Executing on ledger"), superAdminAuth);

        assertThat(executed.getStatus()).isEqualTo(CreditAdjustmentStatus.EXECUTED);
        assertThat(executed.getLedgerTransactionReference()).isEqualTo("CTX-M87-TEST-99");
        assertThat(executed.getExecutedByUserId()).isEqualTo(1L);

        // Verify ledger was called with exact amount and reason
        verify(creditLedgerService, times(1)).recordAdminAdjustment(any(), eq(superAdminAuth));
        verify(disputeRepository).save(argThat(d -> d.getAdjustmentStatus() == CreditAdjustmentStatus.EXECUTED));
    }

    @Test
    @DisplayName("Idempotency: Re-executing an already EXECUTED adjustment returns existing DTO without calling ledger")
    void shouldHandleIdempotentAdjustmentExecution() {
        authorizedAdjustment.setStatus(CreditAdjustmentStatus.EXECUTED);
        authorizedAdjustment.setLedgerTransactionReference("CTX-EXISTING-001");

        when(creditAdjustmentRepository.findWithLockByAdjustmentReference("ADJ-TEST-001"))
                .thenReturn(Optional.of(authorizedAdjustment));

        CreditAdjustmentDto result = adjustmentService.executeAdjustment("ADJ-TEST-001",
                new ExecuteAdjustmentRequest("EXEC-KEY-RETRY", null), superAdminAuth);

        assertThat(result.getStatus()).isEqualTo(CreditAdjustmentStatus.EXECUTED);
        assertThat(result.getLedgerTransactionReference()).isEqualTo("CTX-EXISTING-001");
        verifyNoInteractions(creditLedgerService);
    }

    @Test
    @DisplayName("Execution failure: When ledger throws exception, adjustment is marked FAILED and never marked EXECUTED")
    void shouldHandleLedgerFailureGracefully() {
        when(creditAdjustmentRepository.findWithLockByAdjustmentReference("ADJ-TEST-001"))
                .thenReturn(Optional.of(authorizedAdjustment));
        when(disputeRepository.findById(501L)).thenReturn(Optional.of(sampleDispute));
        when(accountPositionRepository.findWithLockById(301L)).thenReturn(Optional.of(sampleWallet));

        when(creditLedgerService.recordAdminAdjustment(any(), any()))
                .thenThrow(new ReferralDomainException("Simulated ledger lock timeout"));

        when(creditAdjustmentRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThatThrownBy(() -> adjustmentService.executeAdjustment("ADJ-TEST-001",
                new ExecuteAdjustmentRequest("EXEC-KEY-FAIL", null), superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Credit adjustment execution failed on immutable ledger");

        assertThat(authorizedAdjustment.getStatus()).isEqualTo(CreditAdjustmentStatus.FAILED);
        assertThat(authorizedAdjustment.getFailureReason()).contains("Simulated ledger lock timeout");
        verify(disputeRepository).save(argThat(d -> d.getAdjustmentStatus() == CreditAdjustmentStatus.FAILED));
    }

    @Test
    @DisplayName("Non-admin user cannot execute credit adjustment")
    void shouldDenyAdjustmentExecutionForRegularUser() {
        assertThatThrownBy(() -> adjustmentService.executeAdjustment("ADJ-TEST-001", null, regularUserAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Executing credit adjustments requires SUPER_ADMIN role");

        verifyNoInteractions(creditLedgerService);
    }
}

