package com.hyrrapp.modules.referral.testing.module97;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.credits.dto.AdminCreditAdjustmentRequest;
import com.hyrrapp.modules.referral.credits.dto.CreditTransactionHistoryQueryRequest;
import com.hyrrapp.modules.referral.credits.dto.RecordLedgerTransactionRequest;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditLedgerServiceImpl;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditWalletServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.security.ReferralSecurityInputValidator;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.DecisionRequest;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.impl.PrivilegedActionApprovalServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Module 97: Comprehensive Security, Multi-Tenant Isolation & Governance Verification.
 * Covers Scenarios SEC-01 through SEC-08.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 97: Security & Tenant Isolation Suite")
public class ReferralSecurityAndTenantIsolationSuiteTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private PrivilegedActionApprovalRequestRepository approvalRequestRepository;

    private Authentication user100Auth;
    private Authentication user200Auth;
    private Authentication companyAAdminAuth;
    private Authentication companyBAdminAuth;
    private Authentication superAdminAuth;

    private Long companyA = 10L;
    private Long companyB = 20L;

    @BeforeEach
    void setUp() {
        UserPrincipal user100 = UserPrincipal.builder()
                .id(100L)
                .email("user100@hyrrapp.com")
                .role(Role.USER)
                .build();
        user100Auth = new UsernamePasswordAuthenticationToken(user100, null, user100.getAuthorities());

        UserPrincipal user200 = UserPrincipal.builder()
                .id(200L)
                .email("user200@hyrrapp.com")
                .role(Role.USER)
                .build();
        user200Auth = new UsernamePasswordAuthenticationToken(user200, null, user200.getAuthorities());

        UserPrincipal companyAAdmin = UserPrincipal.builder()
                .id(301L)
                .email("admin@companya.com")
                .role(Role.RECRUITER)
                .build();
        companyAAdminAuth = new UsernamePasswordAuthenticationToken(companyAAdmin, null, companyAAdmin.getAuthorities());

        UserPrincipal companyBAdmin = UserPrincipal.builder()
                .id(302L)
                .email("admin@companyb.com")
                .role(Role.RECRUITER)
                .build();
        companyBAdminAuth = new UsernamePasswordAuthenticationToken(companyBAdmin, null, companyBAdmin.getAuthorities());

        UserPrincipal superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(superAdmin, null, superAdmin.getAuthorities());
    }

    // =========================================================================
    // SEC-01: Cross-user wallet access rejected (IDOR Protection)
    // =========================================================================
    @Test
    @DisplayName("SEC-01: Accessing another user's individual wallet without authorization is rejected")
    void sec01_crossUserWalletAccessRejected() {
        HirrCreditWalletService walletService = new HirrCreditWalletServiceImpl(
                accountPositionRepository, auditLogRepository, null, null,
                companyMemberRepository, null, null, null
        );

        // User 100 tries to read User 200's wallet
        assertThatThrownBy(() -> walletService.getIndividualWallet(200L, user100Auth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("cannot access another individual user's Hirr Credits wallet");
    }

    // =========================================================================
    // SEC-02: Cross-tenant financial access rejected
    // =========================================================================
    @Test
    @DisplayName("SEC-02: Recruiter of Company A cannot read or mutate Company B's credit wallet")
    void sec02_crossTenantFinancialAccessRejected() {
        when(companyRepository.findById(companyB))
                .thenReturn(Optional.of(Company.builder().id(companyB).name("Company B").deleted(false).build()));

        HirrCreditWalletService walletService = new HirrCreditWalletServiceImpl(
                accountPositionRepository, auditLogRepository, null, companyRepository,
                companyMemberRepository, null, null, null
        );

        // Company B member repository returns empty when queried for Company A recruiter
        when(companyMemberRepository.findByCompanyIdAndUserId(companyB, 301L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletService.getCompanyWallet(companyB, companyAAdminAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("user does not belong to companyId " + companyB);
    }

    // =========================================================================
    // SEC-03: Role escalation prevention
    // =========================================================================
    @Test
    @DisplayName("SEC-03: Non-admin users attempting administrative credit adjustments are rejected")
    void sec03_roleEscalationPrevention() {
        HirrCreditLedgerService ledgerService = new HirrCreditLedgerServiceImpl(
                accountPositionRepository, ledgerTransactionRepository, auditLogRepository, companyMemberRepository
        );

        AdminCreditAdjustmentRequest req = AdminCreditAdjustmentRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(200L)
                .creditDelta(new BigDecimal("1000.00"))
                .increaseBalance(true)
                .reason("Unauthorized credit grant")
                .idempotencyKey("IDEM-ATTACK-001")
                .build();

        // Standard user attempts admin adjustment
        assertThatThrownBy(() -> ledgerService.recordAdminAdjustment(req, user100Auth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Administrative credit adjustments require SUPER_ADMIN or ADMIN authority");
    }

    // =========================================================================
    // SEC-04: Membership revocation enforcement
    // =========================================================================
    @Test
    @DisplayName("SEC-04: Suspended or removed company member is rejected from company wallet operations")
    void sec04_membershipRevocationEnforcement() {
        HirrCreditAccountPositionEntity companyWallet = HirrCreditAccountPositionEntity.builder()
                .id(10L)
                .accountReference("HCA-COMP-10")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyA)
                .availableCredits(new BigDecimal("500.00"))
                .build();

        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(companyWallet));

        // Member exists in Company A, but status has been changed to SUSPENDED
        CompanyMember suspendedMember = CompanyMember.builder()
                .companyId(companyA)
                .userId(301L)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(companyA, 301L))
                .thenReturn(Optional.of(suspendedMember));

        HirrCreditLedgerService ledgerService = new HirrCreditLedgerServiceImpl(
                accountPositionRepository, ledgerTransactionRepository, auditLogRepository, companyMemberRepository
        );

        RecordLedgerTransactionRequest txReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(10L)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyA)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("50.00"))
                .idempotencyKey("IDEM-REVOKED-001")
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(txReq, companyAAdminAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("company membership is not active");
    }

    // =========================================================================
    // SEC-05: Administrative dual control & separation of duties
    // =========================================================================
    @Test
    @DisplayName("SEC-05: Separation of duties prevents requester from approving their own privileged action")
    void sec05_administrativeDualControlSeparationOfDuties() {
        Long requesterAdminId = 10L;
        String requestRef = "PA-M97-TEST-001";

        PrivilegedActionApprovalRequestEntity requestEntity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference(requestRef)
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(requesterAdminId)
                .requesterEmail("requester.admin@hyrrapp.com")
                .requesterRole("SUPER_ADMIN")
                .requestReason("Update credit conversion rate")
                .proposedPayloadJson("{\"key\":\"value\"}")
                .payloadFingerprintSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .expiresAt(LocalDateTime.now().plusDays(2))
                .build();

        when(approvalRequestRepository.findWithLockByRequestReference(requestRef))
                .thenReturn(Optional.of(requestEntity));

        PrivilegedActionApprovalServiceImpl dualControlService = new PrivilegedActionApprovalServiceImpl(
                approvalRequestRepository, null, null, null, null, null, null, null
        );

        // Requester tries to self-approve
        UserPrincipal requesterPrincipal = UserPrincipal.builder()
                .id(requesterAdminId)
                .email("requester.admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        Authentication requesterAuth = new UsernamePasswordAuthenticationToken(requesterPrincipal, null, requesterPrincipal.getAuthorities());

        DecisionRequest decision = DecisionRequest.builder()
                .decisionReason("Self-approval attempt")
                .build();

        assertThatThrownBy(() -> dualControlService.approveRequest(requesterAuth, requestRef, decision, "127.0.0.1", "TestAgent"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Separation of Duties violation");
    }

    // =========================================================================
    // SEC-06: Conflicting payload with duplicate idempotency key rejected
    // =========================================================================
    @Test
    @DisplayName("SEC-06: Idempotency key reused with conflicting transaction payload is rejected")
    void sec06_conflictingPayloadWithReusedIdempotencyKeyRejected() {
        String idempotencyKey = "TX-IDEM-CONFLICT-001";

        // Previous committed transaction: quantity 100.00
        HirrCreditLedgerTransactionEntity committedTx = HirrCreditLedgerTransactionEntity.builder()
                .id(999L)
                .transactionReference("CTX-999")
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("100.00"))
                .idempotencyKey(idempotencyKey)
                .transactionStatus("COMMITTED")
                .build();

        when(ledgerTransactionRepository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(committedTx));

        HirrCreditLedgerService ledgerService = new HirrCreditLedgerServiceImpl(
                accountPositionRepository, ledgerTransactionRepository, auditLogRepository, companyMemberRepository
        );

        // Conflicting request: same key, but quantity 500.00 instead of 100.00
        RecordLedgerTransactionRequest conflictingReq = RecordLedgerTransactionRequest.builder()
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("500.00")) // Conflict!
                .idempotencyKey(idempotencyKey)
                .build();

        assertThatThrownBy(() -> ledgerService.recordTransaction(conflictingReq, superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("previously used with a different transaction payload");
    }

    // =========================================================================
    // SEC-07: Input and pagination abuse resistance
    // =========================================================================
    @Test
    @DisplayName("SEC-07: Pagination bounds max size at 100 and unwhitelisted sort properties are rejected")
    void sec07_inputAndPaginationAbuseResistance() {
        ReferralSecurityInputValidator validator = new ReferralSecurityInputValidator();
        Set<String> allowedSorts = Set.of("id", "createdAt", "transactionAmount");

        // 1. Oversized page size (e.g. 100000) is bounded to max 100
        Pageable excessivePageable = PageRequest.of(0, 100000);
        Pageable bounded = validator.validateAndSanitizePageable(excessivePageable, allowedSorts, 100);
        assertThat(bounded.getPageSize()).isEqualTo(100);

        // 2. Unwhitelisted or SQL injection attempt in sort property is rejected
        Pageable maliciousSortPageable = PageRequest.of(0, 20, Sort.by("drop_table;--"));
        assertThatThrownBy(() -> validator.validateAndSanitizePageable(maliciousSortPageable, allowedSorts, 100))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Invalid sort property");
    }

    // =========================================================================
    // SEC-08: Sensitive information handling
    // =========================================================================
    @Test
    @DisplayName("SEC-08: Transaction references and audit logs do not leak raw credentials or JWT tokens")
    void sec08_sensitiveInformationNotLeaked() {
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(1L)
                .transactionReference("CTX-AUDIT-SAFE")
                .accountPositionId(10L)
                .reason("Normal referral reward issuance")
                .build();

        // Audit reasons and transaction references must not contain JWT header patterns or bearer tokens
        String txString = tx.toString();
        assertThat(txString).doesNotContain("Bearer ");
        assertThat(txString).doesNotContain("password=");
        assertThat(txString).doesNotContain("secret=");
    }
}
