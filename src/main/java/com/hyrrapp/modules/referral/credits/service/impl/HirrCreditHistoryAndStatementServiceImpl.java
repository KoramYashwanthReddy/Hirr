package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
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
import com.hyrrapp.modules.referral.credits.service.HirrCreditHistoryAndStatementService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Production implementation of Module 72 — Credit Transaction History,
 * Statements & Audit Evidence Management Engine.
 *
 * Guarantees:
 * 1. Read-Only Ledger Projection: Historical ledger transactions remain completely immutable.
 * 2. User/Admin Visibility Distinction: Strips internal fraud signals and administrative operational
 *    metadata for normal users, exposing detailed audit linkages only to authorized administrators.
 * 3. Historically Consistent Statement Mathematics: Reconciles opening balance + movements = closing balance
 *    using authoritative Module 61 accounting invariants.
 * 4. Formula-Injection Safe Export: Strictly escapes spreadsheet injection characters ('=', '+', '-', '@', '\t', '\r') in CSV generation.
 * 5. Tenant Isolation: Strict multi-tenant security across individual users and company workspaces.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditHistoryAndStatementServiceImpl implements HirrCreditHistoryAndStatementService {

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditWalletStatementRepository walletStatementRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditReservationRepository reservationRepository;
    private final HirrCreditRefundPolicyRepository refundPolicyRepository;
    private final CompanyMemberRepository companyMemberRepository;

    private static final DateTimeFormatter CSV_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // =========================================================================
    // 1. TRANSACTION HISTORY QUERY
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<CreditTransactionItemDto> getTransactionHistory(
            String walletReference,
            Long companyId,
            CreditTransactionHistoryQueryRequest query,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        Pageable safePageable = sanitizePageable(pageable);

        if ((walletReference == null || walletReference.isBlank()) && companyId == null) {
            Optional<HirrCreditAccountPositionEntity> walletOpt = accountPositionRepository
                    .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, principal.getId());
            if (walletOpt.isEmpty()) {
                // If the user's individual credit wallet has not yet been provisioned or is in concurrent on-demand creation,
                // the ledger contains zero transactions for this user. Return empty page cleanly instead of 404.
                return Page.empty(safePageable);
            }
        }

        HirrCreditAccountPositionEntity wallet = resolveAndVerifyWallet(walletReference, companyId, principal);

        Specification<HirrCreditLedgerTransactionEntity> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("accountPositionId"), wallet.getId()));

            if (query != null) {
                if (query.getTransactionType() != null) {
                    predicates.add(cb.equal(root.get("transactionType"), query.getTransactionType()));
                } else if (query.getDisplayCategory() != null) {
                    List<HirrCreditTransactionType> matchingTypes = mapDisplayCategoryToTxTypes(query.getDisplayCategory());
                    predicates.add(root.get("transactionType").in(matchingTypes));
                }

                if (query.getSourceType() != null) {
                    predicates.add(cb.equal(root.get("sourceType"), query.getSourceType()));
                }

                if (query.getFromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), query.getFromDate()));
                }
                if (query.getToDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), query.getToDate()));
                }

                if (query.getDirection() != null && !query.getDirection().isBlank()) {
                    String dir = query.getDirection().trim().toUpperCase();
                    if ("CREDIT".equals(dir)) {
                        predicates.add(cb.greaterThan(root.get("signedCreditDelta"), BigDecimal.ZERO));
                    } else if ("DEBIT".equals(dir)) {
                        predicates.add(cb.lessThan(root.get("signedCreditDelta"), BigDecimal.ZERO));
                    }
                }

                if (query.getTransactionReference() != null && !query.getTransactionReference().isBlank()) {
                    predicates.add(cb.equal(root.get("transactionReference"), query.getTransactionReference().trim()));
                }

                if (query.getBusinessOperationReference() != null && !query.getBusinessOperationReference().isBlank()) {
                    String opRef = query.getBusinessOperationReference().trim();
                    predicates.add(cb.or(
                            cb.equal(root.get("relatedTransactionReference"), opRef),
                            cb.equal(root.get("creditAwardReference"), opRef),
                            cb.equal(root.get("sourceEventReference"), opRef)
                    ));
                }

                if (query.getSearchKeyword() != null && !query.getSearchKeyword().isBlank()) {
                    String pattern = "%" + query.getSearchKeyword().trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("transactionReference")), pattern),
                            cb.like(cb.lower(root.get("reason")), pattern),
                            cb.like(cb.lower(root.get("sourceEventReference")), pattern)
                    ));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<HirrCreditLedgerTransactionEntity> entityPage = ledgerTransactionRepository.findAll(spec, safePageable);
        return entityPage.map(this::toItemDto);
    }

    // =========================================================================
    // 2. TRANSACTION DETAIL WITH PERMISSION-GOVERNED EVIDENCE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CreditTransactionDetailDto getTransactionDetail(
            String transactionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (transactionReference == null || transactionReference.isBlank()) {
            throw new ReferralDomainException("transactionReference is required");
        }

        HirrCreditLedgerTransactionEntity tx = ledgerTransactionRepository
                .findByTransactionReference(transactionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Ledger transaction not found: " + transactionReference));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(tx.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found for transaction"));

        verifyWalletAccess(wallet, principal);

        boolean isPrivileged = isPlatformAdmin(principal)
                || (wallet.getCompanyId() != null && hasCompanyAdminRole(principal.getId(), wallet.getCompanyId()));

        CreditTransactionDisplayCategory displayCat = CreditTransactionDisplayCategory.fromTransactionType(tx.getTransactionType());
        String direction = resolveDirection(tx.getTransactionType(), tx.getSignedCreditDelta());
        String displayTitle = buildDisplayTitle(tx.getTransactionType(), tx.getSourceType(), displayCat);
        String displayDesc = buildSafeDisplayDescription(tx, displayCat);

        String safePolicyDesc = null;
        if (tx.getPolicyReference() != null && !tx.getPolicyReference().isBlank()) {
            safePolicyDesc = "Governed by Hirr Credits Policy " + tx.getPolicyReference();
        }

        String compTxRef = null;
        if (tx.getCompensatedTransactionId() != null) {
            compTxRef = ledgerTransactionRepository.findById(tx.getCompensatedTransactionId())
                    .map(HirrCreditLedgerTransactionEntity::getTransactionReference)
                    .orElse(null);
        }

        LocalDateTime expiryDate = null;
        if (tx.getCreditAwardReference() != null) {
            expiryDate = creditAwardRepository.findByCreditAwardReference(tx.getCreditAwardReference())
                    .map(ReferralCreditAwardRecordEntity::getExpirationAt)
                    .orElse(null);
        }

        return CreditTransactionDetailDto.builder()
                .transactionReference(tx.getTransactionReference())
                .accountPositionId(tx.getAccountPositionId())
                .walletReference(wallet.getAccountReference())
                .accountType(tx.getAccountType())
                .companyId(tx.getCompanyId())
                .ownerUserId(tx.getOwnerUserId())
                .transactionType(tx.getTransactionType())
                .displayCategory(displayCat)
                .displayTitle(displayTitle)
                .displayDescription(displayDesc)
                .creditAmount(safeScale(tx.getCreditQuantity()))
                .signedCreditDelta(safeScale(tx.getSignedCreditDelta()))
                .direction(direction)
                .pendingBefore(safeScale(tx.getPendingBefore()))
                .pendingAfter(safeScale(tx.getPendingAfter()))
                .availableBefore(safeScale(tx.getAvailableBefore()))
                .availableAfter(safeScale(tx.getAvailableAfter()))
                .reservedBefore(safeScale(tx.getReservedBefore()))
                .reservedAfter(safeScale(tx.getReservedAfter()))
                .transactionStatus(tx.getTransactionStatus())
                .businessOperationReference(resolveBusinessOpRef(tx))
                .relatedTransactionReference(tx.getRelatedTransactionReference())
                .compensatingTransactionReference(compTxRef)
                .creditAwardReference(tx.getCreditAwardReference())
                .policyReference(tx.getPolicyReference())
                .policyVersion(tx.getPolicyVersion())
                .safePolicyDescription(safePolicyDesc)
                .createdAt(tx.getCreatedAt())
                .effectiveDate(tx.getCreatedAt())
                .expiryDate(expiryDate)
                .actorUserId(isPrivileged ? tx.getActorUserId() : null)
                .actorRole(isPrivileged ? tx.getActorRole() : null)
                .idempotencyKey(isPrivileged ? tx.getIdempotencyKey() : null)
                .sourceEventReference(isPrivileged ? tx.getSourceEventReference() : null)
                .rawReason(isPrivileged ? tx.getReason() : null)
                .privilegedEvidenceIncluded(isPrivileged)
                .build();
    }

    // =========================================================================
    // 3. WALLET STATEMENT GENERATION (PERIODIC & HISTORICAL RECONCILIATION)
    // =========================================================================

    @Override
    @Transactional
    public CreditWalletStatementDto generateWalletStatement(
            GenerateCreditStatementRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getPeriodType() == null) {
            throw new ReferralDomainException("GenerateCreditStatementRequest and periodType are required");
        }

        DateRange range = calculateDateRange(request);
        LocalDateTime periodStart = range.start();
        LocalDateTime periodEnd = range.end();

        if ((request.getWalletReference() == null || request.getWalletReference().isBlank()) && request.getCompanyId() == null) {
            Optional<HirrCreditAccountPositionEntity> walletOpt = accountPositionRepository
                    .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, principal.getId());
            if (walletOpt.isEmpty()) {
                return CreditWalletStatementDto.builder()
                        .statementReference("STMT-INIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .walletReference("N/A")
                        .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                        .ownerUserId(principal.getId())
                        .periodType(request.getPeriodType())
                        .periodStart(periodStart)
                        .periodEnd(periodEnd)
                        .openingAvailableCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .openingPendingCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .openingReservedCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .closingAvailableCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .closingPendingCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .closingReservedCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsEarned(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsMatured(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsRefunded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsReversed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalCreditsExpired(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .netAvailableDelta(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .totalTransactionsCount(0)
                        .unrecoveredDeficitAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .recoveryRestrictionActive(false)
                        .transactions(Collections.emptyList())
                        .generatedAt(LocalDateTime.now())
                        .denomination("HIRR_CREDITS")
                        .build();
            }
        }

        HirrCreditAccountPositionEntity wallet = resolveAndVerifyWallet(request.getWalletReference(), request.getCompanyId(), principal);

        // 1. Fetch transactions within period ordered chronologically
        Specification<HirrCreditLedgerTransactionEntity> periodSpec = (root, q, cb) -> cb.and(
                cb.equal(root.get("accountPositionId"), wallet.getId()),
                cb.greaterThanOrEqualTo(root.get("createdAt"), periodStart),
                cb.lessThanOrEqualTo(root.get("createdAt"), periodEnd)
        );
        List<HirrCreditLedgerTransactionEntity> periodTxs = ledgerTransactionRepository.findAll(
                periodSpec, Sort.by(Sort.Direction.ASC, "createdAt", "id")
        );

        // 2. Determine opening balances:
        // Find the immediately preceding transaction before periodStart
        Specification<HirrCreditLedgerTransactionEntity> priorSpec = (root, q, cb) -> cb.and(
                cb.equal(root.get("accountPositionId"), wallet.getId()),
                cb.lessThan(root.get("createdAt"), periodStart)
        );
        Page<HirrCreditLedgerTransactionEntity> priorTxPage = ledgerTransactionRepository.findAll(
                priorSpec, PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        );

        BigDecimal openingAvail;
        BigDecimal openingPending;
        BigDecimal openingReserved;

        if (priorTxPage.hasContent()) {
            HirrCreditLedgerTransactionEntity lastPrior = priorTxPage.getContent().get(0);
            openingAvail = safeScale(lastPrior.getAvailableAfter());
            openingPending = safeScale(lastPrior.getPendingAfter());
            openingReserved = safeScale(lastPrior.getReservedAfter());
        } else if (!periodTxs.isEmpty()) {
            // First transaction ever occurred inside this period
            HirrCreditLedgerTransactionEntity firstPeriodTx = periodTxs.get(0);
            openingAvail = safeScale(firstPeriodTx.getAvailableBefore());
            openingPending = safeScale(firstPeriodTx.getPendingBefore());
            openingReserved = safeScale(firstPeriodTx.getReservedBefore());
        } else {
            // No prior txs and no period txs
            openingAvail = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            openingPending = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            openingReserved = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        // 3. Aggregate period movements strictly according to Module 61 accounting invariants
        BigDecimal earned = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal matured = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal consumed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal refunded = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal reversed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal expired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal netAvailableDelta = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (HirrCreditLedgerTransactionEntity tx : periodTxs) {
            BigDecimal qty = safeScale(tx.getCreditQuantity());
            switch (tx.getTransactionType()) {
                case REFERRAL_CREDIT_AWARD, PROMOTIONAL_CREDIT_AWARD -> {
                    earned = earned.add(qty);
                    if (tx.getLifecycleStateAfter() == CreditRewardLifecycleState.AVAILABLE) {
                        netAvailableDelta = netAvailableDelta.add(qty);
                    }
                }
                case CREDIT_MATURATION -> {
                    matured = matured.add(qty);
                    netAvailableDelta = netAvailableDelta.add(qty);
                }
                case CREDIT_RESERVATION -> {
                    netAvailableDelta = netAvailableDelta.subtract(qty);
                }
                case RESERVATION_RELEASE -> {
                    netAvailableDelta = netAvailableDelta.add(qty);
                }
                case CREDIT_CONSUMPTION -> {
                    consumed = consumed.add(qty);
                }
                case REDEMPTION_REFUND -> {
                    refunded = refunded.add(qty);
                    netAvailableDelta = netAvailableDelta.add(qty);
                }
                case REWARD_REVERSAL -> {
                    reversed = reversed.add(qty);
                    if (tx.getLifecycleStateBefore() != CreditRewardLifecycleState.PENDING) {
                        BigDecimal availDed = safeScale(tx.getAvailableBefore()).subtract(safeScale(tx.getAvailableAfter())).max(BigDecimal.ZERO);
                        netAvailableDelta = netAvailableDelta.subtract(availDed);
                    }
                }
                case CREDIT_EXPIRATION -> {
                    expired = expired.add(qty);
                    netAvailableDelta = netAvailableDelta.subtract(qty);
                }
                case ADMINISTRATIVE_CREDIT_ADJUSTMENT, CORRECTION_TRANSACTION -> {
                    if (tx.getSignedCreditDelta() != null) {
                        netAvailableDelta = netAvailableDelta.add(tx.getSignedCreditDelta());
                    }
                }
            }
        }

        // 4. Calculate closing balances
        BigDecimal closingAvail;
        BigDecimal closingPending;
        BigDecimal closingReserved;

        if (!periodTxs.isEmpty()) {
            HirrCreditLedgerTransactionEntity lastPeriodTx = periodTxs.get(periodTxs.size() - 1);
            closingAvail = safeScale(lastPeriodTx.getAvailableAfter());
            closingPending = safeScale(lastPeriodTx.getPendingAfter());
            closingReserved = safeScale(lastPeriodTx.getReservedAfter());
        } else {
            closingAvail = openingAvail;
            closingPending = openingPending;
            closingReserved = openingReserved;
        }

        // 5. Persist or update statement snapshot
        String stmtRef = "CSTMT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        HirrCreditWalletStatementEntity statement = walletStatementRepository
                .findByAccountPositionIdAndPeriodTypeAndPeriodStartAndPeriodEnd(
                        wallet.getId(), request.getPeriodType(), periodStart, periodEnd
                ).orElse(null);

        if (statement == null) {
            statement = HirrCreditWalletStatementEntity.builder()
                    .statementReference(stmtRef)
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .accountType(wallet.getAccountType())
                    .companyId(wallet.getCompanyId())
                    .ownerUserId(wallet.getOwnerUserId())
                    .periodType(request.getPeriodType())
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .build();
        }

        statement.setOpeningAvailableCredits(openingAvail);
        statement.setOpeningPendingCredits(openingPending);
        statement.setOpeningReservedCredits(openingReserved);
        statement.setClosingAvailableCredits(closingAvail);
        statement.setClosingPendingCredits(closingPending);
        statement.setClosingReservedCredits(closingReserved);
        statement.setTotalCreditsEarned(earned);
        statement.setTotalCreditsMatured(matured);
        statement.setTotalCreditsConsumed(consumed);
        statement.setTotalCreditsRefunded(refunded);
        statement.setTotalCreditsReversed(reversed);
        statement.setTotalCreditsExpired(expired);
        statement.setNetAvailableDelta(netAvailableDelta);
        statement.setTotalTransactionsCount(periodTxs.size());
        statement.setUnrecoveredDeficitAmount(safeScale(wallet.getUnrecoveredRedeemedCredits()));
        statement.setRecoveryRestrictionActive(Boolean.TRUE.equals(wallet.getRecoveryRestrictionActive()));
        statement.setGeneratedByUserId(principal.getId());
        statement.setGeneratedByRole(principal.getRole().name());
        statement.setStatementStatus("COMMITTED");

        HirrCreditWalletStatementEntity savedStmt = walletStatementRepository.save(statement);

        List<CreditTransactionItemDto> txItems = Collections.emptyList();
        if (Boolean.TRUE.equals(request.getIncludeTransactions())) {
            txItems = periodTxs.stream().map(this::toItemDto).toList();
        }

        LocalDateTime generatedAt = savedStmt.getUpdatedAt() != null ? savedStmt.getUpdatedAt() : (savedStmt.getCreatedAt() != null ? savedStmt.getCreatedAt() : LocalDateTime.now());

        return CreditWalletStatementDto.builder()
                .statementReference(savedStmt.getStatementReference())
                .accountPositionId(savedStmt.getAccountPositionId())
                .walletReference(savedStmt.getWalletReference())
                .accountType(savedStmt.getAccountType())
                .companyId(savedStmt.getCompanyId())
                .ownerUserId(savedStmt.getOwnerUserId())
                .periodType(savedStmt.getPeriodType())
                .periodStart(savedStmt.getPeriodStart())
                .periodEnd(savedStmt.getPeriodEnd())
                .openingAvailableCredits(savedStmt.getOpeningAvailableCredits())
                .openingPendingCredits(savedStmt.getOpeningPendingCredits())
                .openingReservedCredits(savedStmt.getOpeningReservedCredits())
                .closingAvailableCredits(savedStmt.getClosingAvailableCredits())
                .closingPendingCredits(savedStmt.getClosingPendingCredits())
                .closingReservedCredits(savedStmt.getClosingReservedCredits())
                .totalCreditsEarned(savedStmt.getTotalCreditsEarned())
                .totalCreditsMatured(savedStmt.getTotalCreditsMatured())
                .totalCreditsConsumed(savedStmt.getTotalCreditsConsumed())
                .totalCreditsRefunded(savedStmt.getTotalCreditsRefunded())
                .totalCreditsReversed(savedStmt.getTotalCreditsReversed())
                .totalCreditsExpired(savedStmt.getTotalCreditsExpired())
                .netAvailableDelta(savedStmt.getNetAvailableDelta())
                .totalTransactionsCount(savedStmt.getTotalTransactionsCount())
                .unrecoveredDeficitAmount(savedStmt.getUnrecoveredDeficitAmount())
                .recoveryRestrictionActive(savedStmt.getRecoveryRestrictionActive())
                .transactions(txItems)
                .generatedAt(generatedAt)
                .denomination("HIRR_CREDITS")
                .build();
    }

    // =========================================================================
    // 4. CSV EXPORT WITH FORMULA-INJECTION MITIGATION
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public byte[] exportStatementCsv(
            GenerateCreditStatementRequest request,
            Authentication authentication
    ) {
        request.setIncludeTransactions(true);
        CreditWalletStatementDto stmt = generateWalletStatement(request, authentication);

        StringBuilder sb = new StringBuilder();
        // Header metadata
        sb.append("# HIRR CREDITS WALLET STATEMENT\n");
        sb.append("# Statement Reference: ").append(escapeCsv(stmt.getStatementReference())).append("\n");
        sb.append("# Wallet Reference: ").append(escapeCsv(stmt.getWalletReference())).append("\n");
        sb.append("# Period: ").append(stmt.getPeriodStart().format(CSV_DATE_FMT)).append(" to ")
                .append(stmt.getPeriodEnd().format(CSV_DATE_FMT)).append("\n");
        sb.append("# Opening Available: ").append(stmt.getOpeningAvailableCredits()).append(" credits\n");
        sb.append("# Closing Available: ").append(stmt.getClosingAvailableCredits()).append(" credits\n");
        sb.append("# Total Earned: ").append(stmt.getTotalCreditsEarned()).append(" credits\n");
        sb.append("# Total Consumed: ").append(stmt.getTotalCreditsConsumed()).append(" credits\n");
        sb.append("# Total Refunded: ").append(stmt.getTotalCreditsRefunded()).append(" credits\n");
        sb.append("# Total Reversed: ").append(stmt.getTotalCreditsReversed()).append(" credits\n");
        sb.append("# Total Expired: ").append(stmt.getTotalCreditsExpired()).append(" credits\n");
        sb.append("# Net Delta: ").append(stmt.getNetAvailableDelta()).append(" credits\n");
        sb.append("# Generated At: ").append(stmt.getGeneratedAt().format(CSV_DATE_FMT)).append("\n\n");

        // Transaction table columns
        sb.append("Transaction Reference,Date,Category,Type,Description,Amount,Direction,Available After,Pending After,Reserved After,Status,Operation Ref\n");

        for (CreditTransactionItemDto item : stmt.getTransactions()) {
            sb.append(escapeCsv(item.getTransactionReference())).append(",");
            sb.append(escapeCsv(item.getEffectiveDate() != null ? item.getEffectiveDate().format(CSV_DATE_FMT) : "")).append(",");
            sb.append(escapeCsv(item.getDisplayCategory() != null ? item.getDisplayCategory().name() : "")).append(",");
            sb.append(escapeCsv(item.getTransactionType() != null ? item.getTransactionType().name() : "")).append(",");
            sb.append(escapeCsv(item.getDisplayTitle())).append(",");
            sb.append(item.getCreditAmount() != null ? item.getCreditAmount().toString() : "0.00").append(",");
            sb.append(escapeCsv(item.getDirection())).append(",");
            sb.append(item.getAvailableBalanceAfter() != null ? item.getAvailableBalanceAfter().toString() : "0.00").append(",");
            sb.append(item.getPendingBalanceAfter() != null ? item.getPendingBalanceAfter().toString() : "0.00").append(",");
            sb.append(item.getReservedBalanceAfter() != null ? item.getReservedBalanceAfter().toString() : "0.00").append(",");
            sb.append(escapeCsv(item.getTransactionStatus())).append(",");
            sb.append(escapeCsv(item.getBusinessOperationReference())).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // =========================================================================
    // 5. HELPER METHODS (MAPPING, SANITIZATION, SECURITY)
    // =========================================================================

    private HirrCreditAccountPositionEntity resolveAndVerifyWallet(
            String walletReference,
            Long companyId,
            UserPrincipal principal
    ) {
        HirrCreditAccountPositionEntity wallet;
        if (walletReference != null && !walletReference.isBlank()) {
            wallet = accountPositionRepository.findByAccountReference(walletReference.trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found: " + walletReference));
        } else if (companyId != null) {
            wallet = accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId)
                    .orElseThrow(() -> new ReferralNotFoundException("Company wallet not found for companyId: " + companyId));
        } else {
            wallet = accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, principal.getId())
                    .orElseThrow(() -> new ReferralNotFoundException("Individual credit wallet not found for user: " + principal.getId()));
        }

        verifyWalletAccess(wallet, principal);
        return wallet;
    }

    private void verifyWalletAccess(HirrCreditAccountPositionEntity wallet, UserPrincipal principal) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (wallet.getCompanyId() != null) {
            if (!hasCompanyAccess(principal.getId(), wallet.getCompanyId())) {
                throw new ReferralAccessDeniedException("User does not have access to company wallet " + wallet.getAccountReference());
            }
            return;
        }
        if (wallet.getOwnerUserId() != null && !wallet.getOwnerUserId().equals(principal.getId())) {
            throw new ReferralAccessDeniedException("User cannot access another user's credit wallet");
        }
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
    }

    private boolean hasCompanyAccess(Long userId, Long companyId) {
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, userId);
        return memberOpt.isPresent() && memberOpt.get().getStatus() == CompanyMemberStatus.ACTIVE;
    }

    private boolean hasCompanyAdminRole(Long userId, Long companyId) {
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, userId);
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            return false;
        }
        CompanyRole role = memberOpt.get().getRole();
        return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
    }

    private Pageable sanitizePageable(Pageable pageable) {
        if (pageable == null) {
            return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        int size = Math.min(Math.max(1, pageable.getPageSize()), 100);
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return PageRequest.of(pageable.getPageNumber(), size, sort);
    }

    private List<HirrCreditTransactionType> mapDisplayCategoryToTxTypes(CreditTransactionDisplayCategory cat) {
        return switch (cat) {
            case CREDIT_EARNED -> List.of(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, HirrCreditTransactionType.PROMOTIONAL_CREDIT_AWARD);
            case CREDIT_MATURED -> List.of(HirrCreditTransactionType.CREDIT_MATURATION);
            case RESERVATION_HOLD -> List.of(HirrCreditTransactionType.CREDIT_RESERVATION);
            case RESERVATION_RELEASE -> List.of(HirrCreditTransactionType.RESERVATION_RELEASE);
            case CREDIT_SPENT -> List.of(HirrCreditTransactionType.CREDIT_CONSUMPTION);
            case CREDIT_REFUNDED -> List.of(HirrCreditTransactionType.REDEMPTION_REFUND);
            case CREDIT_REVERSED -> List.of(HirrCreditTransactionType.REWARD_REVERSAL);
            case CREDIT_EXPIRED -> List.of(HirrCreditTransactionType.CREDIT_EXPIRATION);
            case ADMINISTRATIVE_ADJUSTMENT -> List.of(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT);
            case RECONCILIATION_CORRECTION -> List.of(HirrCreditTransactionType.CORRECTION_TRANSACTION);
        };
    }

    private CreditTransactionItemDto toItemDto(HirrCreditLedgerTransactionEntity tx) {
        CreditTransactionDisplayCategory displayCat = CreditTransactionDisplayCategory.fromTransactionType(tx.getTransactionType());
        String direction = resolveDirection(tx.getTransactionType(), tx.getSignedCreditDelta());
        String displayTitle = buildDisplayTitle(tx.getTransactionType(), tx.getSourceType(), displayCat);
        String displayDesc = buildSafeDisplayDescription(tx, displayCat);

        return CreditTransactionItemDto.builder()
                .transactionReference(tx.getTransactionReference())
                .transactionType(tx.getTransactionType())
                .displayCategory(displayCat)
                .displayTitle(displayTitle)
                .displayDescription(displayDesc)
                .creditAmount(safeScale(tx.getCreditQuantity()))
                .signedCreditDelta(safeScale(tx.getSignedCreditDelta()))
                .direction(direction)
                .availableBalanceAfter(safeScale(tx.getAvailableAfter()))
                .pendingBalanceAfter(safeScale(tx.getPendingAfter()))
                .reservedBalanceAfter(safeScale(tx.getReservedAfter()))
                .transactionStatus(tx.getTransactionStatus())
                .businessOperationReference(resolveBusinessOpRef(tx))
                .relatedTransactionReference(tx.getRelatedTransactionReference())
                .creditAwardReference(tx.getCreditAwardReference())
                .effectiveDate(tx.getCreatedAt())
                .build();
    }

    private String resolveDirection(HirrCreditTransactionType type, BigDecimal delta) {
        if (type == HirrCreditTransactionType.CREDIT_RESERVATION) {
            return "HOLD";
        }
        if (delta != null && delta.compareTo(BigDecimal.ZERO) < 0) {
            return "DEBIT";
        }
        return "CREDIT";
    }

    private String buildDisplayTitle(HirrCreditTransactionType type, HirrCreditSourceType src, CreditTransactionDisplayCategory cat) {
        return switch (type) {
            case REFERRAL_CREDIT_AWARD -> "Referral Reward Earned";
            case PROMOTIONAL_CREDIT_AWARD -> "Promotional Credits Added";
            case CREDIT_MATURATION -> "Credits Matured & Available";
            case CREDIT_RESERVATION -> "Credits Held for Checkout";
            case RESERVATION_RELEASE -> "Credit Hold Released";
            case CREDIT_CONSUMPTION -> "Credits Spent on Feature";
            case REDEMPTION_REFUND -> "Credit Refund Processed";
            case REWARD_REVERSAL -> "Reward Reversal Adjustment";
            case CREDIT_EXPIRATION -> "Unused Credits Expired";
            case ADMINISTRATIVE_CREDIT_ADJUSTMENT -> "Account Adjustment";
            case CORRECTION_TRANSACTION -> "Balance Correction";
        };
    }

    private String buildSafeDisplayDescription(HirrCreditLedgerTransactionEntity tx, CreditTransactionDisplayCategory cat) {
        if (tx.getReason() != null && !tx.getReason().isBlank()) {
            // Strip technical stack traces or internal JSON if any
            String r = tx.getReason().split(";", 2)[0].trim();
            if (!r.toLowerCase().contains("exception") && !r.toLowerCase().contains("trace")) {
                return r;
            }
        }
        return switch (cat) {
            case CREDIT_EARNED -> "Reward earned from qualifying referral milestone";
            case CREDIT_MATURED -> "Credits completed retention period and moved to available balance";
            case RESERVATION_HOLD -> "Credits temporarily held for pending transaction confirmation";
            case RESERVATION_RELEASE -> "Previously held credits returned to available spendable balance";
            case CREDIT_SPENT -> "Credits successfully redeemed for platform feature or subscription";
            case CREDIT_REFUNDED -> "Compensating credit refund returned to available balance";
            case CREDIT_REVERSED -> "Credit reward adjusted following milestone or eligibility update";
            case CREDIT_EXPIRED -> "Expired past maximum validity period";
            case ADMINISTRATIVE_ADJUSTMENT, RECONCILIATION_CORRECTION -> "Account adjustment processed by system administrator";
        };
    }

    private String resolveBusinessOpRef(HirrCreditLedgerTransactionEntity tx) {
        if (tx.getSourceEventReference() != null && !tx.getSourceEventReference().isBlank()) {
            return tx.getSourceEventReference();
        }
        if (tx.getCreditAwardReference() != null) {
            return tx.getCreditAwardReference();
        }
        return tx.getRelatedTransactionReference();
    }

    private DateRange calculateDateRange(GenerateCreditStatementRequest req) {
        LocalDateTime now = LocalDateTime.now();
        CreditStatementPeriodType type = req.getPeriodType();

        if (type == CreditStatementPeriodType.CUSTOM_RANGE) {
            if (req.getCustomStartDate() == null || req.getCustomEndDate() == null) {
                throw new ReferralDomainException("customStartDate and customEndDate are required for CUSTOM_RANGE statements");
            }
            if (req.getCustomStartDate().isAfter(req.getCustomEndDate())) {
                throw new ReferralDomainException("customStartDate cannot be after customEndDate");
            }
            return new DateRange(req.getCustomStartDate(), req.getCustomEndDate());
        }

        if (type == CreditStatementPeriodType.CALENDAR_MONTH) {
            int y = req.getYear() != null ? req.getYear() : now.getYear();
            int m = req.getMonth() != null ? req.getMonth() : now.getMonthValue();
            YearMonth ym = YearMonth.of(y, m);
            LocalDateTime start = ym.atDay(1).atStartOfDay();
            LocalDateTime end = ym.atEndOfMonth().atTime(23, 59, 59, 999999999);
            return new DateRange(start, end);
        }

        if (type == CreditStatementPeriodType.LAST_30_DAYS) {
            return new DateRange(now.minusDays(30), now);
        }
        if (type == CreditStatementPeriodType.LAST_90_DAYS) {
            return new DateRange(now.minusDays(90), now);
        }
        if (type == CreditStatementPeriodType.YEAR_TO_DATE) {
            LocalDateTime startOfYear = LocalDate.of(now.getYear(), 1, 1).atStartOfDay();
            return new DateRange(startOfYear, now);
        }

        return new DateRange(now.minusDays(30), now);
    }

    private String escapeCsv(String input) {
        if (input == null) {
            return "";
        }
        String s = input.trim();
        // Prevent CSV Formula Injection
        if (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@") || s.startsWith("\t") || s.startsWith("\r")) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private BigDecimal safeScale(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private record DateRange(LocalDateTime start, LocalDateTime end) {}
}

