package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditHistoryAndStatementServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HirrCreditHistoryAndStatementServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditWalletStatementRepository walletStatementRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;
    @Mock
    private HirrCreditReservationRepository reservationRepository;
    @Mock
    private HirrCreditRefundPolicyRepository refundPolicyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditHistoryAndStatementServiceImpl historyService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;
    private UserPrincipal otherUserPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private Authentication adminAuth;
    private Authentication userAuth;
    private Authentication otherUserAuth;
    private Authentication companyAdminAuth;

    private HirrCreditAccountPositionEntity userWallet;
    private HirrCreditAccountPositionEntity companyWallet;

    @BeforeEach
    void setUp() {
        adminPrincipal = new UserPrincipal(
                1L, "admin", "admin@hirrapp.com", "pass", "System Admin",
                Role.ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        userPrincipal = new UserPrincipal(
                101L, "john", "john@hirrapp.com", "pass", "John Doe",
                Role.USER, true, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());

        otherUserPrincipal = new UserPrincipal(
                999L, "mallory", "mallory@bad.com", "pass", "Mallory",
                Role.USER, true, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        otherUserAuth = new UsernamePasswordAuthenticationToken(otherUserPrincipal, null, otherUserPrincipal.getAuthorities());

        companyAdminPrincipal = new UserPrincipal(
                201L, "compAdmin", "admin@acme.com", "pass", "Acme Admin",
                Role.COMPANY_ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        userWallet = HirrCreditAccountPositionEntity.builder()
                .id(10L)
                .accountReference("W-USER-101")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .availableCredits(new BigDecimal("120.00"))
                .pendingCredits(new BigDecimal("50.00"))
                .reservedCredits(new BigDecimal("20.00"))
                .redeemedCredits(new BigDecimal("200.00"))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .recoveryRestrictionActive(false)
                .build();

        companyWallet = HirrCreditAccountPositionEntity.builder()
                .id(20L)
                .accountReference("W-COMP-501")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(501L)
                .availableCredits(new BigDecimal("1000.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(new BigDecimal("100.00"))
                .redeemedCredits(new BigDecimal("500.00"))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .recoveryRestrictionActive(false)
                .build();

        when(accountPositionRepository.findByAccountReference("W-USER-101")).thenReturn(Optional.of(userWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 101L)).thenReturn(Optional.of(userWallet));
        when(accountPositionRepository.findByAccountReference("W-COMP-501")).thenReturn(Optional.of(companyWallet));
        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, 501L)).thenReturn(Optional.of(companyWallet));

        CompanyMember companyMember = CompanyMember.builder()
                .companyId(501L)
                .userId(201L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(companyMember));

        when(walletStatementRepository.save(any(HirrCreditWalletStatementEntity.class))).thenAnswer(inv -> {
            HirrCreditWalletStatementEntity s = inv.getArgument(0);
            if (s.getId() == null) s.setId(777L);
            return s;
        });
    }

    // =========================================================================
    // 1. TRANSACTION HISTORY QUERY & PROJECTION
    // =========================================================================

    @Test
    @DisplayName("Transaction history: returns projected item with display descriptions and stripped internal audit metadata")
    void getTransactionHistory_success() {
        LocalDateTime now = LocalDateTime.now();
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(1L)
                .transactionReference("CTX-001")
                .accountPositionId(10L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .creditQuantity(new BigDecimal("50.00"))
                .signedCreditDelta(new BigDecimal("50.00"))
                .availableBefore(new BigDecimal("50.00"))
                .availableAfter(new BigDecimal("100.00"))
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(BigDecimal.ZERO)
                .reservedBefore(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .transactionStatus("COMMITTED")
                .creditAwardReference("CAWD-001")
                .reason("Milestone reward earned")
                .createdAt(now)
                .build();

        Page<HirrCreditLedgerTransactionEntity> pagedResult = new PageImpl<>(List.of(tx));
        when(ledgerTransactionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagedResult);

        Page<CreditTransactionItemDto> history = historyService.getTransactionHistory(
                "W-USER-101", null, new CreditTransactionHistoryQueryRequest(), PageRequest.of(0, 20), userAuth
        );

        assertThat(history.getTotalElements()).isEqualTo(1);
        CreditTransactionItemDto item = history.getContent().get(0);
        assertThat(item.getTransactionReference()).isEqualTo("CTX-001");
        assertThat(item.getDisplayCategory()).isEqualTo(CreditTransactionDisplayCategory.CREDIT_EARNED);
        assertThat(item.getDisplayTitle()).isEqualTo("Referral Reward Earned");
        assertThat(item.getDirection()).isEqualTo("CREDIT");
        assertThat(item.getCreditAmount()).isEqualByComparingTo("50.00");
        assertThat(item.getAvailableBalanceAfter()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("Transaction history: cross-wallet access by unprivileged user is rejected")
    void getTransactionHistory_crossWalletAccess_rejected() {
        assertThatThrownBy(() -> historyService.getTransactionHistory(
                "W-USER-101", null, new CreditTransactionHistoryQueryRequest(), PageRequest.of(0, 20), otherUserAuth
        )).isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("User cannot access another user's credit wallet");
    }

    // =========================================================================
    // 2. TRANSACTION DETAIL & AUDIT PRIVILEGE SEPARATION
    // =========================================================================

    @Test
    @DisplayName("Transaction detail: strips privileged audit evidence for normal user")
    void getTransactionDetail_normalUser_stripsPrivilegedEvidence() {
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(2L)
                .transactionReference("CTX-002")
                .accountPositionId(10L)
                .ownerUserId(101L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("25.00"))
                .signedCreditDelta(new BigDecimal("-25.00"))
                .availableBefore(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("75.00"))
                .actorUserId(99999L)
                .actorRole("SYSTEM_SCHEDULER")
                .idempotencyKey("RAW-IDEM-SECRET-KEY")
                .sourceEventReference("EVT-INTERNAL-999")
                .reason("Internal fraud check bypassed; consumed quota")
                .createdAt(LocalDateTime.now())
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-002")).thenReturn(Optional.of(tx));
        when(accountPositionRepository.findById(10L)).thenReturn(Optional.of(userWallet));

        CreditTransactionDetailDto detail = historyService.getTransactionDetail("CTX-002", userAuth);

        assertThat(detail.getTransactionReference()).isEqualTo("CTX-002");
        assertThat(detail.isPrivilegedEvidenceIncluded()).isFalse();
        assertThat(detail.getIdempotencyKey()).isNull();
        assertThat(detail.getActorUserId()).isNull();
        assertThat(detail.getActorRole()).isNull();
        assertThat(detail.getSourceEventReference()).isNull();
    }

    @Test
    @DisplayName("Transaction detail: includes privileged audit evidence for platform admin")
    void getTransactionDetail_adminUser_includesPrivilegedEvidence() {
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(3L)
                .transactionReference("CTX-003")
                .accountPositionId(10L)
                .ownerUserId(101L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("25.00"))
                .signedCreditDelta(new BigDecimal("-25.00"))
                .availableBefore(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("75.00"))
                .actorUserId(1L)
                .actorRole("ADMIN")
                .idempotencyKey("RAW-IDEM-SECRET-KEY")
                .sourceEventReference("EVT-INTERNAL-999")
                .reason("Admin audit detail")
                .createdAt(LocalDateTime.now())
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-003")).thenReturn(Optional.of(tx));
        when(accountPositionRepository.findById(10L)).thenReturn(Optional.of(userWallet));

        CreditTransactionDetailDto detail = historyService.getTransactionDetail("CTX-003", adminAuth);

        assertThat(detail.getTransactionReference()).isEqualTo("CTX-003");
        assertThat(detail.isPrivilegedEvidenceIncluded()).isTrue();
        assertThat(detail.getIdempotencyKey()).isEqualTo("RAW-IDEM-SECRET-KEY");
        assertThat(detail.getActorUserId()).isEqualTo(1L);
        assertThat(detail.getActorRole()).isEqualTo("ADMIN");
        assertThat(detail.getSourceEventReference()).isEqualTo("EVT-INTERNAL-999");
    }

    // =========================================================================
    // 3. WALLET STATEMENT MATHEMATICAL CORRECTNESS
    // =========================================================================

    @Test
    @DisplayName("Statement generation: correctly calculates opening balance, movements, and closing balance")
    void generateWalletStatement_mathematicalCorrectness() {
        LocalDateTime t0 = LocalDateTime.of(2026, 10, 1, 0, 0);
        LocalDateTime t1 = LocalDateTime.of(2026, 10, 5, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 10, 15, 12, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 10, 20, 15, 0);

        // Transaction prior to period (sets opening balance: available=50.00)
        HirrCreditLedgerTransactionEntity priorTx = HirrCreditLedgerTransactionEntity.builder()
                .id(10L)
                .accountPositionId(10L)
                .availableAfter(new BigDecimal("50.00"))
                .pendingAfter(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .createdAt(t0.minusDays(2))
                .build();
        when(ledgerTransactionRepository.findAll(any(Specification.class), eq(PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt", "id")))))
                .thenReturn(new PageImpl<>(List.of(priorTx)));

        // Period transaction 1: Maturation +30.00 (available becomes 80.00)
        HirrCreditLedgerTransactionEntity tx1 = HirrCreditLedgerTransactionEntity.builder()
                .id(11L)
                .transactionReference("CTX-P1")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("30.00"))
                .availableBefore(new BigDecimal("50.00"))
                .availableAfter(new BigDecimal("80.00"))
                .pendingBefore(new BigDecimal("30.00"))
                .pendingAfter(BigDecimal.ZERO)
                .reservedBefore(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .createdAt(t1)
                .build();

        // Period transaction 2: Reservation -20.00 (available becomes 60.00, reserved becomes 20.00)
        HirrCreditLedgerTransactionEntity tx2 = HirrCreditLedgerTransactionEntity.builder()
                .id(12L)
                .transactionReference("CTX-P2")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .creditQuantity(new BigDecimal("20.00"))
                .availableBefore(new BigDecimal("80.00"))
                .availableAfter(new BigDecimal("60.00"))
                .reservedBefore(BigDecimal.ZERO)
                .reservedAfter(new BigDecimal("20.00"))
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(BigDecimal.ZERO)
                .createdAt(t2)
                .build();

        // Period transaction 3: Consumption of the 20.00 (reserved becomes 0.00, available remains 60.00)
        HirrCreditLedgerTransactionEntity tx3 = HirrCreditLedgerTransactionEntity.builder()
                .id(13L)
                .transactionReference("CTX-P3")
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("20.00"))
                .availableBefore(new BigDecimal("60.00"))
                .availableAfter(new BigDecimal("60.00"))
                .reservedBefore(new BigDecimal("20.00"))
                .reservedAfter(BigDecimal.ZERO)
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(BigDecimal.ZERO)
                .createdAt(t3)
                .build();

        when(ledgerTransactionRepository.findAll(any(Specification.class), eq(Sort.by(Sort.Direction.ASC, "createdAt", "id"))))
                .thenReturn(List.of(tx1, tx2, tx3));

        GenerateCreditStatementRequest req = GenerateCreditStatementRequest.builder()
                .walletReference("W-USER-101")
                .periodType(CreditStatementPeriodType.CUSTOM_RANGE)
                .customStartDate(t0)
                .customEndDate(t0.plusDays(30))
                .includeTransactions(true)
                .build();

        CreditWalletStatementDto stmt = historyService.generateWalletStatement(req, userAuth);

        // Verification of Opening + Movements = Closing
        assertThat(stmt.getOpeningAvailableCredits()).isEqualByComparingTo("50.00");
        assertThat(stmt.getTotalCreditsMatured()).isEqualByComparingTo("30.00");
        assertThat(stmt.getTotalCreditsConsumed()).isEqualByComparingTo("20.00");
        // Net available delta = +30 (maturation) - 20 (reservation hold) = +10.00
        assertThat(stmt.getNetAvailableDelta()).isEqualByComparingTo("10.00");
        assertThat(stmt.getClosingAvailableCredits()).isEqualByComparingTo("60.00");
        assertThat(stmt.getTotalTransactionsCount()).isEqualTo(3);
        assertThat(stmt.getTransactions()).hasSize(3);
    }

    // =========================================================================
    // 4. CSV EXPORT & FORMULA INJECTION PREVENTION
    // =========================================================================

    @Test
    @DisplayName("CSV export: escapes leading spreadsheet formula characters (=, +, -, @) to prevent injection")
    void exportStatementCsv_formulaInjectionMitigation() {
        LocalDateTime now = LocalDateTime.now();
        HirrCreditLedgerTransactionEntity maliciousTx = HirrCreditLedgerTransactionEntity.builder()
                .id(20L)
                .transactionReference("=cmd|'/C calc'!A0") // Malicious formula
                .accountPositionId(10L)
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("10.00"))
                .signedCreditDelta(new BigDecimal("-10.00"))
                .availableBefore(new BigDecimal("100.00"))
                .availableAfter(new BigDecimal("90.00"))
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(BigDecimal.ZERO)
                .reservedBefore(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .reason("@SUM(1+1)") // Malicious reason
                .sourceEventReference("+dangerousPayload")
                .createdAt(now)
                .build();

        when(ledgerTransactionRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(Page.empty());
        when(ledgerTransactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(maliciousTx));

        GenerateCreditStatementRequest req = GenerateCreditStatementRequest.builder()
                .walletReference("W-USER-101")
                .periodType(CreditStatementPeriodType.LAST_30_DAYS)
                .build();

        byte[] csvBytes = historyService.exportStatementCsv(req, userAuth);
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

        // Verify that dangerous characters are prepended with single-quote escaping
        assertThat(csvContent).contains("'=cmd|'/C calc'!A0");
        assertThat(csvContent).contains("'+dangerousPayload");
    }
}

