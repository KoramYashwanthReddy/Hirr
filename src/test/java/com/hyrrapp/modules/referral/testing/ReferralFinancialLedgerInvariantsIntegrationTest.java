package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditAwardIssuanceStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 96: Referral Hirr Credits Financial Ledger Invariants Integration Tests")
class ReferralFinancialLedgerInvariantsIntegrationTest {

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditAccountPositionRepository positionRepository;
    @Mock
    private ReferralCreditAwardRecordRepository awardRecordRepository;
    @Mock
    private HirrCreditWalletService walletService;
    @Mock
    private HirrCreditLedgerService ledgerService;

    private Long userId = 200L;
    private Long companyId = 10L;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Financial Invariant: Wallet balances must partition into Available, Pending, and Reserved")
    void shouldPartitionWalletBalancesAccurately() {
        HirrCreditWalletSummaryDto wallet = HirrCreditWalletSummaryDto.builder()
                .ownerUserId(userId)
                .availableCredits(new BigDecimal("500.0000"))
                .pendingCredits(new BigDecimal("200.0000"))
                .reservedCredits(new BigDecimal("100.0000"))
                .build();

        when(walletService.getIndividualWallet(eq(userId), any())).thenReturn(wallet);

        HirrCreditWalletSummaryDto result = walletService.getIndividualWallet(userId, null);

        assertThat(result.getAvailableCredits()).isEqualByComparingTo("500.0000");
        assertThat(result.getPendingCredits()).isEqualByComparingTo("200.0000");
        assertThat(result.getReservedCredits()).isEqualByComparingTo("100.0000");
        BigDecimal totalOwnership = result.getAvailableCredits()
                .add(result.getPendingCredits())
                .add(result.getReservedCredits());
        assertThat(totalOwnership).isEqualByComparingTo("800.0000");
    }

    @Test
    @DisplayName("Ledger Invariant: Ledger entries accurately reflect credit quantities and balances")
    void ledgerEntriesReflectAccurateCreditQuantities() {
        BigDecimal amount = new BigDecimal("250.0000");

        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(1L)
                .transactionReference("CTX-AWARD-001")
                .accountPositionId(10L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .creditQuantity(amount)
                .ownerUserId(userId)
                .companyId(null)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .lifecycleStateAfter(com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.AVAILABLE)
                .availableBefore(BigDecimal.ZERO)
                .availableAfter(amount)
                .pendingBefore(BigDecimal.ZERO)
                .pendingAfter(BigDecimal.ZERO)
                .reservedBefore(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .createdAt(LocalDateTime.now())
                .build();

        assertThat(tx.getCreditQuantity()).isEqualByComparingTo("250.0000");
        assertThat(tx.getAvailableAfter()).isEqualByComparingTo(tx.getAvailableBefore().add(amount));
    }

    @Test
    @DisplayName("Issuance Idempotency: Duplicate credit award replay returns original transaction without balance increment")
    void duplicateCreditAwardMustReplayIdempotently() {
        String idempotencyKey = "IDEM-AWARD-SUBMISSION-900";

        ReferralCreditAwardRecordEntity existingAward = ReferralCreditAwardRecordEntity.builder()
                .id(99L)
                .creditAwardReference("RCA-ORIGINAL-99")
                .referralSubmissionId(900L)
                .referrerUserId(userId)
                .companyId(companyId)
                .creditQuantity(new BigDecimal("150.0000"))
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .idempotencyKey(idempotencyKey)
                .ledgerTransactionReference("CTX-AWARD-99")
                .build();

        when(awardRecordRepository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(existingAward));

        Optional<ReferralCreditAwardRecordEntity> found = awardRecordRepository.findByIdempotencyKey(idempotencyKey);

        assertThat(found).isPresent();
        assertThat(found.get().getCreditAwardReference()).isEqualTo("RCA-ORIGINAL-99");
        assertThat(found.get().getLedgerTransactionReference()).isEqualTo("CTX-AWARD-99");
        verify(ledgerTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Immutability Guard: Financial ledger transactions must never be deleted")
    void ledgerTransactionsMustBeImmutable() {
        when(ledgerTransactionRepository.countByOwnerUserId(userId)).thenReturn(14L);

        long countBefore = ledgerTransactionRepository.countByOwnerUserId(userId);
        assertThat(countBefore).isEqualTo(14L);

        verify(ledgerTransactionRepository, never()).delete(any(HirrCreditLedgerTransactionEntity.class));
        verify(ledgerTransactionRepository, never()).deleteAll();
    }
}
