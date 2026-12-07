package com.hyrrapp.modules.referral.ledger.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAuditLogEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.LedgerSourceModule;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.enums.StandardAccountCode;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerAccountService;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralLedgerServiceImpl implements ReferralLedgerService {

    private final ReferralLedgerJournalRepository journalRepository;
    private final ReferralLedgerEntryRepository entryRepository;
    private final ReferralLedgerAccountRepository accountRepository;
    private final ReferralLedgerAuditLogRepository auditLogRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher eventPublisher;
    @Lazy
    private final ReferralLedgerAccountService accountService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.referral.ledger.period.repository.ReferralFinancialPeriodRepository financialPeriodRepository;

    @Override
    @Transactional(readOnly = true)
    public ValidateJournalResultDto validateProposedJournal(PostJournalRequest request) {
        if (request == null) {
            return ValidateJournalResultDto.builder()
                    .valid(false)
                    .errors(List.of("Request cannot be null"))
                    .totalDebitAmount(BigDecimal.ZERO)
                    .totalCreditAmount(BigDecimal.ZERO)
                    .entryCount(0)
                    .build();
        }

        try {
            ValidatedJournalPlan plan = evaluateJournalPlan(request);
            return ValidateJournalResultDto.builder()
                    .valid(true)
                    .errors(Collections.emptyList())
                    .totalDebitAmount(plan.totalDebits)
                    .totalCreditAmount(plan.totalCredits)
                    .currency(plan.currency)
                    .entryCount(plan.entries.size())
                    .build();
        } catch (BusinessException be) {
            return ValidateJournalResultDto.builder()
                    .valid(false)
                    .errors(List.of(be.getMessage()))
                    .totalDebitAmount(BigDecimal.ZERO)
                    .totalCreditAmount(BigDecimal.ZERO)
                    .entryCount(request.getEntries() != null ? request.getEntries().size() : 0)
                    .build();
        } catch (Exception e) {
            return ValidateJournalResultDto.builder()
                    .valid(false)
                    .errors(List.of("Internal validation failure: " + e.getMessage()))
                    .totalDebitAmount(BigDecimal.ZERO)
                    .totalCreditAmount(BigDecimal.ZERO)
                    .entryCount(0)
                    .build();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public JournalDto postJournal(PostJournalRequest request, Long actorUserId) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Post journal request cannot be null");
        }

        String idempotencyKey = request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null;
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Idempotency key is required");
        }

        // 1. Idempotency Check
        Optional<ReferralLedgerJournalEntity> existingOpt = journalRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            ReferralLedgerJournalEntity existing = existingOpt.get();
            ValidatedJournalPlan tempPlan = null;
            try {
                tempPlan = evaluateJournalPlan(request);
            } catch (Exception ignored) {}

            if (isMateriallyEqual(existing, request, tempPlan)) {
                log.info("Returning idempotent replay of posted journal: {}", existing.getJournalNumber());
                return mapToDto(existing);
            } else {
                throw new BusinessException(
                        ErrorCode.IDEMPOTENCY_CONFLICT,
                        "Idempotency key " + idempotencyKey + " already exists with differing financial details"
                );
            }
        }

        // Evaluate all accounting invariants
        ValidatedJournalPlan plan = evaluateJournalPlan(request);

        LocalDateTime postingTime = LocalDateTime.now();
        if (financialPeriodRepository != null) {
            boolean closedPeriod = financialPeriodRepository.existsPeriodInStatusCoveringTimestamp(
                    request.getCompanyId(),
                    plan.currency,
                    List.of(
                            com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus.CLOSING,
                            com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus.CLOSED
                    ),
                    postingTime
            );
            if (closedPeriod) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR,
                        "Cannot post journal into a CLOSING or CLOSED financial period for company " + request.getCompanyId() + " (" + plan.currency + ")"
                );
            }
        }

        // 2. Persist journal header and entries atomically
        String journalNumber = generateJournalNumber();

        ReferralLedgerJournalEntity journal = ReferralLedgerJournalEntity.builder()
                .journalNumber(journalNumber)
                .companyId(request.getCompanyId())
                .postingStatus(PostingStatus.POSTED)
                .classificationCode(request.getClassificationCode() != null ? request.getClassificationCode().trim().toUpperCase() : null)
                .sourceModule(request.getSourceModule().trim().toUpperCase())
                .sourceEventReference(request.getSourceEventReference().trim())
                .idempotencyKey(idempotencyKey)
                .currency(plan.currency)
                .totalDebitAmount(plan.totalDebits)
                .totalCreditAmount(plan.totalCredits)
                .entryCount(plan.entries.size())
                .description(request.getDescription())
                .postedAt(postingTime)
                .postedByUserId(actorUserId)
                .build();

        for (ValidatedEntryPlan entryPlan : plan.entries) {
            ReferralLedgerEntryEntity entryEntity = ReferralLedgerEntryEntity.builder()
                    .entrySequence(entryPlan.sequence)
                    .accountCode(entryPlan.accountCode)
                    .accountName(entryPlan.accountName)
                    .direction(entryPlan.direction)
                    .amount(entryPlan.amount)
                    .currency(entryPlan.currency)
                    .companyId(request.getCompanyId())
                    .memo(entryPlan.memo)
                    .build();

            journal.addEntry(entryEntity);
        }

        ReferralLedgerJournalEntity saved;
        try {
            saved = journalRepository.save(journal);
        } catch (DataIntegrityViolationException dive) {
            // Concurrent race condition: re-query by idempotency key
            log.warn("Data integrity conflict on journal save: {}. Checking for concurrent replay...", dive.getMessage());
            Optional<ReferralLedgerJournalEntity> concurrentOpt = journalRepository.findByIdempotencyKey(idempotencyKey);
            if (concurrentOpt.isPresent()) {
                ReferralLedgerJournalEntity concurrent = concurrentOpt.get();
                if (isMateriallyEqual(concurrent, request, plan)) {
                    log.info("Concurrent race resolved with idempotent replay: {}", concurrent.getJournalNumber());
                    return mapToDto(concurrent);
                } else {
                    throw new BusinessException(
                            ErrorCode.IDEMPOTENCY_CONFLICT,
                            "Concurrent posting detected with conflicting financial parameters: " + idempotencyKey
                    );
                }
            }
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "Database constraint violation during journal posting: " + dive.getMessage());
        }

        recordAuditLog(
                saved.getCompanyId(),
                EventType.LEDGER_JOURNAL_POSTED.name(),
                "JOURNAL",
                saved.getJournalNumber(),
                saved.getId(),
                actorUserId,
                String.format("Posted balanced journal %s with %d entries, total=%s %s", saved.getJournalNumber(), saved.getEntryCount(), saved.getTotalDebitAmount(), saved.getCurrency())
        );

        publishDomainEvent(
                EventType.LEDGER_JOURNAL_POSTED,
                saved.getCompanyId(),
                "JOURNAL",
                saved.getId(),
                Map.of(
                        "journalNumber", saved.getJournalNumber(),
                        "sourceModule", saved.getSourceModule(),
                        "sourceEventReference", saved.getSourceEventReference(),
                        "amount", saved.getTotalDebitAmount().toPlainString(),
                        "currency", saved.getCurrency()
                )
        );

        return mapToDto(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public JournalDto postClassifiedTransaction(PostClassifiedTransactionRequest request, Long actorUserId) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Post classified transaction request cannot be null");
        }

        String classificationCode = request.getClassificationCode().trim().toUpperCase();
        String currency = request.getCurrency().trim().toUpperCase();
        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(request.getAmount(), currency);

        // Resolve account mapping from Module 47
        ResolvedAccountMappingDto mapping = accountService.resolveMapping(request.getCompanyId(), classificationCode, currency);

        PostJournalRequest journalRequest = PostJournalRequest.builder()
                .companyId(request.getCompanyId())
                .classificationCode(classificationCode)
                .sourceModule(request.getSourceModule().trim().toUpperCase())
                .sourceEventReference(request.getSourceEventReference().trim())
                .idempotencyKey(request.getIdempotencyKey().trim())
                .currency(currency)
                .description(request.getDescription() != null ? request.getDescription() : mapping.getClassificationName())
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode(mapping.getDebitAccountCode())
                                .accountName(mapping.getDebitAccountName())
                                .direction(EntryDirection.DEBIT)
                                .amount(request.getAmount())
                                .currency(currency)
                                .companyId(request.getCompanyId())
                                .memo(request.getMemo() != null ? request.getMemo() : mapping.getClassificationName() + " (Debit)")
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode(mapping.getCreditAccountCode())
                                .accountName(mapping.getCreditAccountName())
                                .direction(EntryDirection.CREDIT)
                                .amount(request.getAmount())
                                .currency(currency)
                                .companyId(request.getCompanyId())
                                .memo(request.getMemo() != null ? request.getMemo() : mapping.getClassificationName() + " (Credit)")
                                .build()
                ))
                .build();

        return postJournal(journalRequest, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public JournalDto compensateJournal(Long companyId, Long journalId, CompensateJournalRequest request, Long actorUserId) {
        ReferralLedgerJournalEntity original = journalRepository.findById(journalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.JOURNAL_NOT_FOUND, "Journal not found with ID: " + journalId));

        if (companyId != null && original.getCompanyId() != null && !original.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Unauthorized access to journal of another company");
        }

        if (original.getPostingStatus() != PostingStatus.POSTED) {
            throw new BusinessException(
                    ErrorCode.INVALID_STATUS_TRANSITION,
                    "Only POSTED journals can be compensated. Current status: " + original.getPostingStatus()
            );
        }

        if (original.getReversedByJournalId() != null) {
            throw new BusinessException(
                    ErrorCode.JOURNAL_ALREADY_REVERSED,
                    "Journal has already been compensated by journal ID: " + original.getReversedByJournalId()
            );
        }

        String reason = (request != null && request.getReason() != null) ? request.getReason().trim() : "Compensation reversal";
        String reversalJournalNumber = "JRN-REV-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String reversalIdempotencyKey = "REV-" + original.getIdempotencyKey() + "-" + System.currentTimeMillis();

        ReferralLedgerJournalEntity reversalJournal = ReferralLedgerJournalEntity.builder()
                .journalNumber(reversalJournalNumber)
                .companyId(original.getCompanyId())
                .postingStatus(PostingStatus.POSTED)
                .classificationCode(original.getClassificationCode())
                .sourceModule(LedgerSourceModule.COMPENSATION.name())
                .sourceEventReference(original.getJournalNumber())
                .idempotencyKey(reversalIdempotencyKey)
                .currency(original.getCurrency())
                .totalDebitAmount(original.getTotalCreditAmount())
                .totalCreditAmount(original.getTotalDebitAmount())
                .entryCount(original.getEntryCount())
                .description("Compensating reversal of " + original.getJournalNumber() + ": " + reason)
                .reversalOfJournalId(original.getId())
                .compensationReason(reason)
                .postedAt(LocalDateTime.now())
                .postedByUserId(actorUserId)
                .build();

        // Invert every entry: DEBIT -> CREDIT, CREDIT -> DEBIT
        List<ReferralLedgerEntryEntity> originalEntries = entryRepository.findByJournalIdOrderByEntrySequenceAsc(original.getId());
        for (int i = 0; i < originalEntries.size(); i++) {
            ReferralLedgerEntryEntity origEntry = originalEntries.get(i);
            ReferralLedgerEntryEntity invertedEntry = ReferralLedgerEntryEntity.builder()
                    .entrySequence(i + 1)
                    .accountCode(origEntry.getAccountCode())
                    .accountName(origEntry.getAccountName())
                    .direction(origEntry.getDirection().invert())
                    .amount(origEntry.getAmount())
                    .currency(origEntry.getCurrency())
                    .companyId(origEntry.getCompanyId())
                    .memo("Reversal of entry #" + origEntry.getEntrySequence() + " in " + original.getJournalNumber())
                    .build();

            reversalJournal.addEntry(invertedEntry);
        }

        ReferralLedgerJournalEntity savedReversal = journalRepository.save(reversalJournal);

        // Update original journal to COMPENSATED and link to reversal
        original.setReversedByJournalId(savedReversal.getId());
        original.setPostingStatus(PostingStatus.COMPENSATED);
        original.setCompensationReason(reason);
        journalRepository.save(original);

        recordAuditLog(
                original.getCompanyId(),
                EventType.LEDGER_JOURNAL_COMPENSATED.name(),
                "JOURNAL",
                savedReversal.getJournalNumber(),
                savedReversal.getId(),
                actorUserId,
                String.format("Compensated journal %s with reversal journal %s. Reason: %s", original.getJournalNumber(), savedReversal.getJournalNumber(), reason)
        );

        publishDomainEvent(
                EventType.LEDGER_JOURNAL_COMPENSATED,
                original.getCompanyId(),
                "JOURNAL",
                savedReversal.getId(),
                Map.of(
                        "originalJournalNumber", original.getJournalNumber(),
                        "reversalJournalNumber", savedReversal.getJournalNumber(),
                        "reason", reason
                )
        );

        return mapToDto(savedReversal);
    }

    @Override
    @Transactional(readOnly = true)
    public JournalDto getJournalById(Long companyId, Long journalId) {
        ReferralLedgerJournalEntity entity = journalRepository.findById(journalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.JOURNAL_NOT_FOUND, "Journal not found with ID: " + journalId));

        if (companyId != null && entity.getCompanyId() != null && !entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Unauthorized access to journal of another company");
        }

        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public JournalDto getJournalByNumber(Long companyId, String journalNumber) {
        ReferralLedgerJournalEntity entity = journalRepository.findByJournalNumber(journalNumber)
                .orElseThrow(() -> new BusinessException(ErrorCode.JOURNAL_NOT_FOUND, "Journal not found with reference: " + journalNumber));

        if (companyId != null && entity.getCompanyId() != null && !entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Unauthorized access to journal of another company");
        }

        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JournalDto> searchJournals(
            Long companyId,
            PostingStatus status,
            String sourceModule,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Pageable pageable
    ) {
        Specification<ReferralLedgerJournalEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (status != null) {
                predicates.add(cb.equal(root.get("postingStatus"), status));
            }
            if (sourceModule != null && !sourceModule.isBlank()) {
                predicates.add(cb.equal(root.get("sourceModule"), sourceModule.trim()));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("postedAt"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("postedAt"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return journalRepository.findAll(spec, pageable).map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountBalanceSummaryDto> getCompanyAccountBalances(Long companyId) {
        List<ReferralLedgerEntryRepository.AccountBalanceProjection> projections =
                entryRepository.calculatePostedBalancesByCompany(companyId);

        return projections.stream()
                .map(p -> buildAccountBalanceSummary(companyId, p))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AccountBalanceSummaryDto getAccountBalance(Long companyId, String accountCode, String currency) {
        List<ReferralLedgerEntryRepository.AccountBalanceProjection> projections =
                entryRepository.calculatePostedBalanceForAccount(companyId, accountCode.trim().toUpperCase(), currency.trim().toUpperCase());

        if (projections.isEmpty()) {
            return AccountBalanceSummaryDto.builder()
                    .companyId(companyId)
                    .accountCode(accountCode)
                    .accountName(accountCode)
                    .currency(currency)
                    .totalDebit(BigDecimal.ZERO)
                    .totalCredit(BigDecimal.ZERO)
                    .netBalance(BigDecimal.ZERO)
                    .normalBalanceDirection("DEBIT")
                    .typedBalance(BigDecimal.ZERO)
                    .build();
        }

        return buildAccountBalanceSummary(companyId, projections.get(0));
    }

    private AccountBalanceSummaryDto buildAccountBalanceSummary(Long companyId, ReferralLedgerEntryRepository.AccountBalanceProjection p) {
        BigDecimal debit = p.getTotalDebit() != null ? p.getTotalDebit() : BigDecimal.ZERO;
        BigDecimal credit = p.getTotalCredit() != null ? p.getTotalCredit() : BigDecimal.ZERO;
        BigDecimal net = debit.subtract(credit);

        // Determine normal balance
        String normalDir = "DEBIT";
        BigDecimal typedBalance = net;

        List<ReferralLedgerAccountEntity> accts = accountRepository.findResolvableAccounts(p.getAccountCode(), companyId);
        if (!accts.isEmpty()) {
            ReferralLedgerAccountEntity acct = accts.get(0);
            if (acct.getAccountType() != null && acct.getAccountType().getNormalBalance() != null) {
                normalDir = acct.getAccountType().getNormalBalance().name();
                typedBalance = acct.getAccountType().getNormalBalance() == EntryDirection.CREDIT ? credit.subtract(debit) : debit.subtract(credit);
            }
        } else {
            // Check standard account code
            StandardAccountCode std = StandardAccountCode.fromCode(p.getAccountCode());
            if (std != null && std.getCode().startsWith("2") || std != null && std.getCode().startsWith("4")) {
                normalDir = "CREDIT";
                typedBalance = credit.subtract(debit);
            }
        }

        return AccountBalanceSummaryDto.builder()
                .companyId(companyId)
                .accountCode(p.getAccountCode())
                .accountName(p.getAccountName())
                .currency(p.getCurrency())
                .totalDebit(debit)
                .totalCredit(credit)
                .netBalance(net)
                .normalBalanceDirection(normalDir)
                .typedBalance(typedBalance)
                .build();
    }

    // ── Dedicated Business Event Posting Integrations ──

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postFundingDepositJournal(PostFundingJournalRequest request, Long actorUserId) {
        String currency = request.getCurrency().trim().toUpperCase();
        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(request.getAmount(), currency);

        PostJournalRequest postRequest = PostJournalRequest.builder()
                .companyId(request.getCompanyId())
                .classificationCode("REFERRAL_FUNDING_DEPOSIT")
                .sourceModule(LedgerSourceModule.REFERRAL_FUNDING.name())
                .sourceEventReference(request.getTransactionReference().trim())
                .idempotencyKey("FUNDING-" + request.getTransactionReference().trim())
                .currency(currency)
                .description(request.getDescription() != null ? request.getDescription() : "Funding deposit: " + request.getTransactionReference())
                .entries(List.of(
                        PostJournalEntryRequest.builder()
                                .accountCode(StandardAccountCode.CASH_ESCROW_CLEARING.getCode())
                                .accountName(StandardAccountCode.CASH_ESCROW_CLEARING.getDefaultName())
                                .direction(EntryDirection.DEBIT)
                                .amount(request.getAmount())
                                .currency(currency)
                                .companyId(request.getCompanyId())
                                .memo("Funding deposit clearing")
                                .build(),
                        PostJournalEntryRequest.builder()
                                .accountCode(StandardAccountCode.COMPANY_REFERRAL_LIABILITY.getCode())
                                .accountName(StandardAccountCode.COMPANY_REFERRAL_LIABILITY.getDefaultName())
                                .direction(EntryDirection.CREDIT)
                                .amount(request.getAmount())
                                .currency(currency)
                                .companyId(request.getCompanyId())
                                .memo("Company available referral balance liability")
                                .build()
                ))
                .build();

        return postJournal(postRequest, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postRewardClearanceJournal(PostRewardJournalRequest request, Long actorUserId) {
        String currency = request.getCurrency().trim().toUpperCase();
        currencyPrecisionService.validateSupportedCurrency(currency);

        BigDecimal gross = request.getGrossRewardAmount();
        BigDecimal netPayable = request.getNetPayableRewardAmount();
        BigDecimal tax = request.getWithholdingTaxAmount() != null ? request.getWithholdingTaxAmount() : BigDecimal.ZERO;
        BigDecimal commission = request.getPlatformCommissionAmount() != null ? request.getPlatformCommissionAmount() : BigDecimal.ZERO;

        currencyPrecisionService.validateInputPrecision(gross, currency);
        currencyPrecisionService.validateInputPrecision(netPayable, currency);
        if (tax.compareTo(BigDecimal.ZERO) > 0) currencyPrecisionService.validateInputPrecision(tax, currency);
        if (commission.compareTo(BigDecimal.ZERO) > 0) currencyPrecisionService.validateInputPrecision(commission, currency);

        BigDecimal expectedGross = netPayable.add(tax).add(commission);
        if (gross.compareTo(expectedGross) != 0) {
            throw new BusinessException(
                    ErrorCode.UNBALANCED_JOURNAL_ENTRY,
                    String.format("Reward financial distribution mismatch: Gross [%s] != NetPayable [%s] + Tax [%s] + Commission [%s]",
                            gross, netPayable, tax, commission)
        );
        }

        List<PostJournalEntryRequest> entries = new ArrayList<>();

        // Debit: Company Referral Liability (decreases company funds)
        entries.add(PostJournalEntryRequest.builder()
                .accountCode(StandardAccountCode.COMPANY_REFERRAL_LIABILITY.getCode())
                .accountName(StandardAccountCode.COMPANY_REFERRAL_LIABILITY.getDefaultName())
                .direction(EntryDirection.DEBIT)
                .amount(gross)
                .currency(currency)
                .companyId(request.getCompanyId())
                .memo("Referral bounty settlement for " + request.getRewardObligationReference())
                .build());

        // Credit: Net Reward Payable to Candidate/Referrer
        entries.add(PostJournalEntryRequest.builder()
                .accountCode(StandardAccountCode.REWARD_PAYABLE.getCode())
                .accountName(StandardAccountCode.REWARD_PAYABLE.getDefaultName())
                .direction(EntryDirection.CREDIT)
                .amount(netPayable)
                .currency(currency)
                .companyId(request.getCompanyId())
                .memo("Net payable to recipient user " + request.getRecipientUserId())
                .build());

        // Credit: Tax Withholding Payable (if any)
        if (tax.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(PostJournalEntryRequest.builder()
                    .accountCode(StandardAccountCode.WITHHOLDING_TAX_PAYABLE.getCode())
                    .accountName(StandardAccountCode.WITHHOLDING_TAX_PAYABLE.getDefaultName())
                    .direction(EntryDirection.CREDIT)
                    .amount(tax)
                    .currency(currency)
                    .companyId(request.getCompanyId())
                    .memo("Tax withholding under classification " + request.getClassificationReference())
                    .build());
        }

        // Credit: Platform Commission Revenue (if any)
        if (commission.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(PostJournalEntryRequest.builder()
                    .accountCode(StandardAccountCode.PLATFORM_COMMISSION_REVENUE.getCode())
                    .accountName(StandardAccountCode.PLATFORM_COMMISSION_REVENUE.getDefaultName())
                    .direction(EntryDirection.CREDIT)
                    .amount(commission)
                    .currency(currency)
                    .companyId(request.getCompanyId())
                    .memo("Platform fee revenue for " + request.getRewardObligationReference())
                    .build());
        }

        PostJournalRequest postRequest = PostJournalRequest.builder()
                .companyId(request.getCompanyId())
                .classificationCode("BOUNTY_CONSUMPTION")
                .sourceModule(LedgerSourceModule.REWARD_CLASSIFICATION.name())
                .sourceEventReference(request.getRewardObligationReference().trim())
                .idempotencyKey("REWARD-" + request.getRewardObligationReference().trim())
                .currency(currency)
                .description(request.getDescription() != null ? request.getDescription() : "Reward settlement: " + request.getRewardObligationReference())
                .entries(entries)
                .build();

        return postJournal(postRequest, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postCampaignReservationJournal(PostClassifiedTransactionRequest request, Long actorUserId) {
        request.setClassificationCode("BOUNTY_RESERVATION");
        return postClassifiedTransaction(request, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postBountyConsumptionJournal(PostClassifiedTransactionRequest request, Long actorUserId) {
        request.setClassificationCode("BOUNTY_CONSUMPTION");
        return postClassifiedTransaction(request, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postReservationReleaseJournal(PostClassifiedTransactionRequest request, Long actorUserId) {
        request.setClassificationCode("RESERVATION_RELEASE");
        return postClassifiedTransaction(request, actorUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JournalDto postUnusedRecoveryJournal(PostClassifiedTransactionRequest request, Long actorUserId) {
        request.setClassificationCode("UNUSED_BUDGET_RECOVERED");
        return postClassifiedTransaction(request, actorUserId);
    }

    // ── Internal Invariant Evaluation Pipeline ──

    private static class ValidatedJournalPlan {
        String currency;
        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;
        List<ValidatedEntryPlan> entries = new ArrayList<>();
    }

    private static class ValidatedEntryPlan {
        int sequence;
        String accountCode;
        String accountName;
        EntryDirection direction;
        BigDecimal amount;
        String currency;
        String memo;
    }

    private ValidatedJournalPlan evaluateJournalPlan(PostJournalRequest request) {
        if (request.getSourceModule() == null || request.getSourceModule().isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Source module is required");
        }
        if (request.getSourceEventReference() == null || request.getSourceEventReference().isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Source event reference is required");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Idempotency key is required");
        }

        String currency = request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "USD";
        currencyPrecisionService.validateSupportedCurrency(currency);

        if (request.getEntries() == null || request.getEntries().size() < 2) {
            throw new BusinessException(ErrorCode.INVALID_JOURNAL_ENTRY_COUNT, "A journal must contain at least 2 entries to balance");
        }

        ValidatedJournalPlan plan = new ValidatedJournalPlan();
        plan.currency = currency;

        for (int i = 0; i < request.getEntries().size(); i++) {
            PostJournalEntryRequest entryReq = request.getEntries().get(i);
            if (entryReq.getAccountCode() == null || entryReq.getAccountCode().isBlank()) {
                throw new BusinessException(ErrorCode.LEDGER_ACCOUNT_INVALID, "Entry #" + (i + 1) + " missing account code");
            }
            String acctCode = entryReq.getAccountCode().trim().toUpperCase();

            // Account existence and eligibility check
            List<ReferralLedgerAccountEntity> accts = accountRepository.findResolvableAccounts(acctCode, request.getCompanyId());
            String resolvedAccountName = entryReq.getAccountName();

            if (!accts.isEmpty()) {
                ReferralLedgerAccountEntity acct = accts.get(0);
                if (acct.getStatus() != AccountStatus.ACTIVE) {
                    throw new BusinessException(ErrorCode.ACCOUNT_INACTIVE, "Account is not active for postings: " + acctCode);
                }
                if (!Boolean.TRUE.equals(acct.getIsPostingAllowed())) {
                    throw new BusinessException(ErrorCode.ACCOUNT_POSTING_NOT_ALLOWED, "Account is a grouping account and cannot accept direct postings: " + acctCode);
                }
                if (acct.getCompanyId() != null && !acct.getCompanyId().equals(request.getCompanyId())) {
                    throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Account belongs to a different company: " + acctCode);
                }
                if (acct.getCurrency() != null && !acct.getCurrency().equalsIgnoreCase(currency)) {
                    throw new BusinessException(ErrorCode.ACCOUNT_CURRENCY_RESTRICTION_VIOLATION,
                            String.format("Account %s is restricted to currency %s, entry currency is %s", acctCode, acct.getCurrency(), currency));
                }
                if (resolvedAccountName == null || resolvedAccountName.isBlank()) {
                    resolvedAccountName = acct.getAccountName();
                }
            } else {
                StandardAccountCode std = StandardAccountCode.fromCode(acctCode);
                if (std == null) {
                    throw new BusinessException(ErrorCode.LEDGER_ACCOUNT_NOT_FOUND, "Account does not exist: " + acctCode);
                }
                if (resolvedAccountName == null || resolvedAccountName.isBlank()) {
                    resolvedAccountName = std.getDefaultName();
                }
            }

            if (entryReq.getAmount() == null || entryReq.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Entry #" + (i + 1) + " amount must be strictly greater than zero");
            }
            if (entryReq.getDirection() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Entry #" + (i + 1) + " direction must be DEBIT or CREDIT");
            }

            String entryCurrency = entryReq.getCurrency() != null ? entryReq.getCurrency().trim().toUpperCase() : currency;
            currencyPrecisionService.assertSameCurrency(entryCurrency, currency, "Journal Entry #" + (i + 1));
            currencyPrecisionService.validateInputPrecision(entryReq.getAmount(), currency);

            if (entryReq.getDirection() == EntryDirection.DEBIT) {
                plan.totalDebits = plan.totalDebits.add(entryReq.getAmount());
            } else {
                plan.totalCredits = plan.totalCredits.add(entryReq.getAmount());
            }

            ValidatedEntryPlan ep = new ValidatedEntryPlan();
            ep.sequence = i + 1;
            ep.accountCode = acctCode;
            ep.accountName = resolvedAccountName;
            ep.direction = entryReq.getDirection();
            ep.amount = entryReq.getAmount();
            ep.currency = currency;
            ep.memo = entryReq.getMemo();
            plan.entries.add(ep);
        }

        // Exact balance equality
        if (plan.totalDebits.compareTo(plan.totalCredits) != 0) {
            throw new BusinessException(
                    ErrorCode.UNBALANCED_JOURNAL_ENTRY,
                    String.format("Unbalanced journal: Total Debits [%s] != Total Credits [%s] %s", plan.totalDebits, plan.totalCredits, currency)
            );
        }

        return plan;
    }

    private boolean isMateriallyEqual(ReferralLedgerJournalEntity existing, PostJournalRequest request, ValidatedJournalPlan plan) {
        boolean companyMatches = Objects.equals(existing.getCompanyId(), request.getCompanyId());
        boolean currencyMatches = existing.getCurrency() != null && plan != null && existing.getCurrency().equalsIgnoreCase(plan.currency);
        boolean sourceModuleMatches = existing.getSourceModule() != null && request.getSourceModule() != null && existing.getSourceModule().equalsIgnoreCase(request.getSourceModule().trim());
        boolean refMatches = Objects.equals(existing.getSourceEventReference(), request.getSourceEventReference() != null ? request.getSourceEventReference().trim() : null);
        boolean entryCountMatches = request.getEntries() != null && Objects.equals(existing.getEntryCount(), request.getEntries().size());
        boolean debitsMatch = existing.getTotalDebitAmount() != null && plan != null && existing.getTotalDebitAmount().compareTo(plan.totalDebits) == 0;
        boolean creditsMatch = existing.getTotalCreditAmount() != null && plan != null && existing.getTotalCreditAmount().compareTo(plan.totalCredits) == 0;

        return companyMatches && currencyMatches && sourceModuleMatches && refMatches && entryCountMatches && debitsMatch && creditsMatch;
    }

    private void recordAuditLog(Long companyId, String eventType, String targetType, String targetRef, Long journalId, Long actorUserId, String details) {
        try {
            ReferralLedgerAuditLogEntity logEntity = ReferralLedgerAuditLogEntity.builder()
                    .companyId(companyId)
                    .eventType(eventType)
                    .targetType(targetType)
                    .targetReference(targetRef)
                    .journalId(journalId)
                    .actorUserId(actorUserId)
                    .details(details)
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception e) {
            log.error("Failed to write ledger audit log", e);
        }
    }

    private void publishDomainEvent(EventType eventType, Long companyId, String entityType, Long aggregateId, Map<String, Object> payload) {
        try {
            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType(entityType != null ? entityType : "REFERRAL_LEDGER")
                    .aggregateId(aggregateId)
                    .tenantId(companyId != null ? String.valueOf(companyId) : null)
                    .payload(payload != null ? payload : Map.of())
                    .occurredAt(LocalDateTime.now())
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("Failed to publish domain event {}: {}", eventType, e.getMessage());
        }
    }

    private String generateJournalNumber() {
        return "JRN-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private JournalDto mapToDto(ReferralLedgerJournalEntity entity) {
        List<JournalEntryDto> entryDtos = Collections.emptyList();
        if (entity.getEntries() != null && !entity.getEntries().isEmpty()) {
            entryDtos = entity.getEntries().stream()
                    .map(e -> JournalEntryDto.builder()
                            .id(e.getId())
                            .journalId(entity.getId())
                            .entrySequence(e.getEntrySequence())
                            .accountCode(e.getAccountCode())
                            .accountName(e.getAccountName())
                            .direction(e.getDirection())
                            .amount(e.getAmount())
                            .currency(e.getCurrency())
                            .companyId(e.getCompanyId())
                            .memo(e.getMemo())
                            .createdAt(e.getCreatedAt())
                            .build())
                    .collect(Collectors.toList());
        } else {
            entryDtos = entryRepository.findByJournalIdOrderByEntrySequenceAsc(entity.getId()).stream()
                    .map(e -> JournalEntryDto.builder()
                            .id(e.getId())
                            .journalId(entity.getId())
                            .entrySequence(e.getEntrySequence())
                            .accountCode(e.getAccountCode())
                            .accountName(e.getAccountName())
                            .direction(e.getDirection())
                            .amount(e.getAmount())
                            .currency(e.getCurrency())
                            .companyId(e.getCompanyId())
                            .memo(e.getMemo())
                            .createdAt(e.getCreatedAt())
                            .build())
                    .collect(Collectors.toList());
        }

        return JournalDto.builder()
                .id(entity.getId())
                .journalNumber(entity.getJournalNumber())
                .companyId(entity.getCompanyId())
                .postingStatus(entity.getPostingStatus())
                .classificationCode(entity.getClassificationCode())
                .sourceModule(entity.getSourceModule())
                .sourceEventReference(entity.getSourceEventReference())
                .idempotencyKey(entity.getIdempotencyKey())
                .currency(entity.getCurrency())
                .totalDebitAmount(entity.getTotalDebitAmount())
                .totalCreditAmount(entity.getTotalCreditAmount())
                .entryCount(entity.getEntryCount())
                .description(entity.getDescription())
                .reversalOfJournalId(entity.getReversalOfJournalId())
                .reversedByJournalId(entity.getReversedByJournalId())
                .compensationReason(entity.getCompensationReason())
                .postedAt(entity.getPostedAt())
                .postedByUserId(entity.getPostedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .entries(entryDtos)
                .build();
    }
}
