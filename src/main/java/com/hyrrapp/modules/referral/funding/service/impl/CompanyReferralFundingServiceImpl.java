package com.hyrrapp.modules.referral.funding.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.funding.dto.*;
import com.hyrrapp.modules.referral.funding.entity.*;
import com.hyrrapp.modules.referral.funding.enums.FundingAccountStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import com.hyrrapp.modules.referral.funding.repository.*;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyReferralFundingServiceImpl implements CompanyReferralFundingService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyReferralFundingAccountRepository accountRepository;
    private final CompanyReferralFundingTransactionRepository transactionRepository;
    private final CompanyReferralFundingIdempotencyRepository idempotencyRepository;
    private final CompanyReferralBalanceAuditLogRepository auditLogRepository;
    private final DomainEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;

    private static final String DEFAULT_CURRENCY = "USD";

    @Override
    @Transactional
    public CompanyReferralFundingAccountDto getOrCreateFundingAccount(Long companyId, String currency, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, false);
        String curr = resolveCurrency(currency);
        CompanyReferralFundingAccountEntity account = accountRepository.findByCompanyIdAndCurrency(companyId, curr)
                .orElseGet(() -> createAccountInternal(companyId, curr, resolveUserId(authentication)));
        return toAccountDto(account);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyReferralBalanceDto getFundingBalance(Long companyId, String currency, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, false);
        String curr = resolveCurrency(currency);
        CompanyReferralFundingAccountEntity account = accountRepository.findByCompanyIdAndCurrency(companyId, curr)
                .orElseGet(() -> createAccountInternal(companyId, curr, resolveUserId(authentication)));

        return CompanyReferralBalanceDto.builder()
                .companyId(companyId)
                .fundingAccountId(account.getId())
                .accountNumber(account.getAccountNumber())
                .currency(account.getCurrency())
                .availableBalance(account.getAvailableBalance())
                .reservedBalance(account.getReservedBalance())
                .restrictedBalance(account.getRestrictedBalance())
                .totalFundedBalance(account.getTotalFundedBalance())
                .lifetimeFunded(account.getLifetimeFunded())
                .lifetimeDisbursed(account.getLifetimeDisbursed())
                .accountStatus(account.getStatus().name())
                .asOfTimestamp(LocalDateTime.now())
                .isOperational(account.getStatus() == FundingAccountStatus.ACTIVE)
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CompanyReferralFundingTransactionDto initiateFundingTransaction(Long companyId, InitiateFundingRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, true);
        String curr = resolveCurrency(request.getCurrency());
        validateFundingAmount(request.getAmount(), curr);

        Long actorId = resolveUserId(authentication);

        // 1. Idempotency Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String key = request.getIdempotencyKey().trim();
            Optional<CompanyReferralFundingIdempotencyEntity> existingIdem = idempotencyRepository.findByIdempotencyKey(key);
            if (existingIdem.isPresent()) {
                log.info("Idempotent funding request hit for key: {}", key);
                CompanyReferralFundingTransactionEntity existingTx = transactionRepository
                        .findByTransactionReference(existingIdem.get().getTransactionReference())
                        .orElse(null);
                if (existingTx != null) {
                    return toTransactionDto(existingTx);
                }
            }
        }

        CompanyReferralFundingAccountEntity account = accountRepository.findByCompanyIdAndCurrency(companyId, curr)
                .orElseGet(() -> createAccountInternal(companyId, curr, actorId));

        if (account.getStatus() != FundingAccountStatus.ACTIVE) {
            throw new IllegalStateException("Company referral funding account is " + account.getStatus() + ". Funding operations are prohibited.");
        }

        String txRef = "TX-RF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FundingMethod method = request.getFundingMethod() != null ? request.getFundingMethod() : FundingMethod.GATEWAY_CHECKOUT;

        String provider = request.isSimulation() ? "SIMULATED_GATEWAY" : "RAZORPAY_ENTERPRISE";
        String gatewayOrderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        CompanyReferralFundingTransactionEntity tx = CompanyReferralFundingTransactionEntity.builder()
                .transactionReference(txRef)
                .fundingAccount(account)
                .companyId(companyId)
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.INITIATED)
                .amount(request.getAmount().setScale(2, RoundingMode.HALF_UP))
                .currency(curr)
                .fundingMethod(method)
                .paymentGatewayProvider(provider)
                .gatewayOrderId(gatewayOrderId)
                .idempotencyKey(request.getIdempotencyKey())
                .notes(request.getNotes())
                .initiatedByUserId(actorId)
                .build();

        CompanyReferralFundingTransactionEntity savedTx = transactionRepository.save(tx);

        // Record Idempotency mapping
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            CompanyReferralFundingIdempotencyEntity idem = CompanyReferralFundingIdempotencyEntity.builder()
                    .idempotencyKey(request.getIdempotencyKey().trim())
                    .companyId(companyId)
                    .transactionReference(txRef)
                    .status("INITIATED")
                    .expiresAt(LocalDateTime.now().plusDays(7))
                    .build();
            idempotencyRepository.save(idem);
        }

        publishDomainEvent(EventType.COMPANY_REFERRAL_FUNDING_INITIATED, savedTx, actorId);
        return toTransactionDto(savedTx);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CompanyReferralFundingTransactionDto confirmFundingTransaction(Long companyId, String transactionReference, ConfirmFundingRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, true);
        Long actorId = resolveUserId(authentication);

        CompanyReferralFundingTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Funding transaction not found: " + transactionReference));

        if (!tx.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Transaction does not belong to specified company");
        }

        // Idempotent duplicate confirmation protection
        if (tx.getStatus() == FundingTransactionStatus.SUCCEEDED) {
            log.warn("Transaction {} has already been confirmed as SUCCEEDED. Idempotently returning record.", transactionReference);
            return toTransactionDto(tx);
        }

        if (tx.getStatus() == FundingTransactionStatus.FAILED || tx.getStatus() == FundingTransactionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot confirm funding transaction in status: " + tx.getStatus());
        }

        // Acquire pessimistic write lock on account to prevent race condition during balance credit
        CompanyReferralFundingAccountEntity account = accountRepository.findWithLockById(tx.getFundingAccount().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found with ID: " + tx.getFundingAccount().getId()));

        if (account.getStatus() != FundingAccountStatus.ACTIVE) {
            throw new IllegalStateException("Account is in status " + account.getStatus() + ". Cannot credit funds.");
        }

        BigDecimal prevTotalFunded = account.getTotalFundedBalance();
        BigDecimal prevAvailable = account.getAvailableBalance();
        BigDecimal prevReserved = account.getReservedBalance();

        // Atomically credit account
        account.creditDeposit(tx.getAmount());
        accountRepository.save(account);

        // Finalize transaction
        tx.setStatus(FundingTransactionStatus.SUCCEEDED);
        tx.setGatewayPaymentId(request.getGatewayPaymentId());
        if (request.getGatewayOrderId() != null) tx.setGatewayOrderId(request.getGatewayOrderId());
        if (request.getGatewaySignature() != null) tx.setGatewaySignature(request.getGatewaySignature());
        tx.setVerifiedByUserId(actorId);
        tx.setVerifiedAt(LocalDateTime.now());
        if (request.getVerificationNotes() != null) {
            tx.setNotes((tx.getNotes() != null ? tx.getNotes() + " | " : "") + request.getVerificationNotes());
        }

        CompanyReferralFundingTransactionEntity savedTx = transactionRepository.save(tx);

        // Record immutable balance audit log
        CompanyReferralBalanceAuditLogEntity auditLog = CompanyReferralBalanceAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .fundingAccountId(account.getId())
                .companyId(companyId)
                .transactionId(savedTx.getId())
                .actionType("DEPOSIT_CREDITED")
                .previousTotalFunded(prevTotalFunded)
                .newTotalFunded(account.getTotalFundedBalance())
                .previousAvailable(prevAvailable)
                .newAvailable(account.getAvailableBalance())
                .previousReserved(prevReserved)
                .newReserved(account.getReservedBalance())
                .deltaAmount(tx.getAmount())
                .currency(account.getCurrency())
                .actorUserId(actorId)
                .actorEmail(authentication != null ? authentication.getName() : "system")
                .reason("Verified company deposit confirmation: " + transactionReference)
                .build();
        auditLogRepository.save(auditLog);

        publishDomainEvent(EventType.COMPANY_REFERRAL_FUNDING_SUCCEEDED, savedTx, actorId);
        log.info("Company {} referral funding account {} credited with {} {}. New available: {}",
                companyId, account.getAccountNumber(), tx.getAmount(), account.getCurrency(), account.getAvailableBalance());

        return toTransactionDto(savedTx);
    }

    @Override
    @Transactional
    public CompanyReferralFundingTransactionDto cancelFundingTransaction(Long companyId, String transactionReference, String reason, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, true);
        Long actorId = resolveUserId(authentication);

        CompanyReferralFundingTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Funding transaction not found: " + transactionReference));

        if (!tx.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Transaction does not belong to specified company");
        }

        if (tx.getStatus() == FundingTransactionStatus.SUCCEEDED) {
            throw new IllegalStateException("Cannot cancel an already completed and credited transaction. Use adjustment or reversal instead.");
        }

        tx.setStatus(FundingTransactionStatus.CANCELLED);
        tx.setFailureReason(reason != null ? reason : "Cancelled by user");
        CompanyReferralFundingTransactionEntity savedTx = transactionRepository.save(tx);

        publishDomainEvent(EventType.COMPANY_REFERRAL_FUNDING_CANCELLED, savedTx, actorId);
        return toTransactionDto(savedTx);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyReferralFundingTransactionDto getTransaction(Long companyId, String transactionReference, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, false);
        CompanyReferralFundingTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Funding transaction not found: " + transactionReference));

        if (!tx.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Transaction does not belong to specified company");
        }
        return toTransactionDto(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompanyReferralFundingTransactionDto> getTransactionHistory(
            Long companyId,
            FundingTransactionStatus status,
            String currency,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable,
            Authentication authentication) {

        validateCompanyAccess(companyId, authentication, false);
        Specification<CompanyReferralFundingTransactionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (currency != null && !currency.isBlank()) {
                predicates.add(cb.equal(root.get("currency"), currency.trim()));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return transactionRepository.findAll(spec, pageable)
                .map(this::toTransactionDto);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CompanyReferralFundingAccountDto adjustBalance(Long companyId, AdjustBalanceRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication, true);
        User actor = userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found"));
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Only platform administrators can perform manual balance adjustments");
        }
        Long actorId = resolveUserId(authentication);
        String curr = resolveCurrency(request.getCurrency());
        validateFundingAmount(request.getAmount(), curr);

        CompanyReferralFundingAccountEntity account = accountRepository.findWithLockByCompanyIdAndCurrency(companyId, curr)
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found for company " + companyId + " in " + curr));

        BigDecimal prevTotal = account.getTotalFundedBalance();
        BigDecimal prevAvail = account.getAvailableBalance();
        BigDecimal prevRes = account.getReservedBalance();

        BigDecimal delta = currencyPrecisionService.roundToCurrencyPrecision(request.getAmount(), curr, RoundingMode.HALF_UP);
        if (request.getAdjustmentType() == FundingTransactionType.REVERSAL || request.getAdjustmentType() == FundingTransactionType.REFUND) {
            account.debitAdjustment(delta);
        } else {
            account.creditDeposit(delta);
        }

        CompanyReferralFundingAccountEntity saved = accountRepository.save(account);

        // Record adjustment transaction
        String txRef = "TX-ADJ-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CompanyReferralFundingTransactionEntity tx = CompanyReferralFundingTransactionEntity.builder()
                .transactionReference(txRef)
                .fundingAccount(saved)
                .companyId(companyId)
                .transactionType(request.getAdjustmentType())
                .status(FundingTransactionStatus.SUCCEEDED)
                .amount(delta)
                .currency(curr)
                .fundingMethod(FundingMethod.MANUAL_WIRE)
                .notes(request.getReason())
                .initiatedByUserId(actorId)
                .verifiedByUserId(actorId)
                .verifiedAt(LocalDateTime.now())
                .build();
        transactionRepository.save(tx);

        // Audit Log
        CompanyReferralBalanceAuditLogEntity audit = CompanyReferralBalanceAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .fundingAccountId(saved.getId())
                .companyId(companyId)
                .transactionId(tx.getId())
                .actionType("BALANCE_ADJUSTMENT_" + request.getAdjustmentType().name())
                .previousTotalFunded(prevTotal)
                .newTotalFunded(saved.getTotalFundedBalance())
                .previousAvailable(prevAvail)
                .newAvailable(saved.getAvailableBalance())
                .previousReserved(prevRes)
                .newReserved(saved.getReservedBalance())
                .deltaAmount(delta)
                .currency(curr)
                .actorUserId(actorId)
                .actorEmail(authentication != null ? authentication.getName() : "system")
                .reason(request.getReason())
                .build();
        auditLogRepository.save(audit);

        publishDomainEvent(EventType.COMPANY_REFERRAL_BALANCE_ADJUSTED, tx, actorId);
        return toAccountDto(saved);
    }

    // Module 38 Preparation Methods: Campaign Budget Allocation & Reservation
    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void reserveFunds(Long companyId, String currency, BigDecimal amount, String reservationReference) {
        String curr = resolveCurrency(currency);
        CompanyReferralFundingAccountEntity account = accountRepository.findWithLockByCompanyIdAndCurrency(companyId, curr)
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found for company " + companyId + " in " + curr));

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Reservation amount must be positive");
        }

        if (account.getAvailableBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient available referral funds to reserve budget: requested "
                    + amount + " " + curr + ", available: " + account.getAvailableBalance() + " " + curr);
        }

        BigDecimal prevAvail = account.getAvailableBalance();
        BigDecimal prevRes = account.getReservedBalance();

        account.setReservedBalance(account.getReservedBalance().add(amount));
        account.recalculateAvailableBalance();
        accountRepository.save(account);

        CompanyReferralBalanceAuditLogEntity audit = CompanyReferralBalanceAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .fundingAccountId(account.getId())
                .companyId(companyId)
                .actionType("CAMPAIGN_BUDGET_RESERVED")
                .previousTotalFunded(account.getTotalFundedBalance())
                .newTotalFunded(account.getTotalFundedBalance())
                .previousAvailable(prevAvail)
                .newAvailable(account.getAvailableBalance())
                .previousReserved(prevRes)
                .newReserved(account.getReservedBalance())
                .deltaAmount(amount)
                .currency(curr)
                .reason("Reserved for campaign budget allocation: " + reservationReference)
                .build();
        auditLogRepository.save(audit);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void releaseReservation(Long companyId, String currency, BigDecimal amount, String reservationReference) {
        String curr = resolveCurrency(currency);
        CompanyReferralFundingAccountEntity account = accountRepository.findWithLockByCompanyIdAndCurrency(companyId, curr)
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found for company " + companyId + " in " + curr));

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Release amount must be positive");
        }

        if (account.getReservedBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Cannot release more than active reserved balance. Reserved: "
                    + account.getReservedBalance() + ", Requested release: " + amount);
        }

        BigDecimal prevAvail = account.getAvailableBalance();
        BigDecimal prevRes = account.getReservedBalance();

        account.setReservedBalance(account.getReservedBalance().subtract(amount));
        account.recalculateAvailableBalance();
        accountRepository.save(account);

        CompanyReferralBalanceAuditLogEntity audit = CompanyReferralBalanceAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .fundingAccountId(account.getId())
                .companyId(companyId)
                .actionType("CAMPAIGN_BUDGET_RELEASED")
                .previousTotalFunded(account.getTotalFundedBalance())
                .newTotalFunded(account.getTotalFundedBalance())
                .previousAvailable(prevAvail)
                .newAvailable(account.getAvailableBalance())
                .previousReserved(prevRes)
                .newReserved(account.getReservedBalance())
                .deltaAmount(amount)
                .currency(curr)
                .reason("Released campaign budget reservation: " + reservationReference)
                .build();
        auditLogRepository.save(audit);
    }

    // --- Private Helper Methods ---

    private void validateCompanyAccess(Long companyId, Authentication authentication, boolean requiresFundingMutationPermission) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required");
        }

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required to access company financial records");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found for active credentials: " + userEmail));

        // System super-admins and admins have platform-wide access
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        // Enforce tenant isolation via company membership
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Access denied: You do not belong to company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Insufficient financial privileges: Only Company Owners and Admins can access referral funding");
        }
    }

    private void validateFundingAmount(BigDecimal amount, String currency) {
        if (amount == null) {
            throw new BadRequestException("Funding amount is mandatory");
        }
        if (amount.compareTo(BigDecimal.valueOf(1.00)) < 0) {
            throw new BadRequestException("Minimum funding amount is 1.00");
        }
        if (amount.compareTo(BigDecimal.valueOf(10_000_000.00)) > 0) {
            throw new BadRequestException("Amount exceeds single transaction limit of 10,000,000.00");
        }
        currencyPrecisionService.validateInputPrecision(amount, currency);
    }

    private CompanyReferralFundingAccountEntity createAccountInternal(Long companyId, String currency, Long actorId) {
        String acctNum = "RFA-COMP-" + companyId + "-" + currency + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        CompanyReferralFundingAccountEntity newAccount = CompanyReferralFundingAccountEntity.builder()
                .companyId(companyId)
                .accountNumber(acctNum)
                .currency(currency)
                .status(FundingAccountStatus.ACTIVE)
                .totalFundedBalance(BigDecimal.ZERO)
                .reservedBalance(BigDecimal.ZERO)
                .restrictedBalance(BigDecimal.ZERO)
                .availableBalance(BigDecimal.ZERO)
                .lifetimeFunded(BigDecimal.ZERO)
                .lifetimeDisbursed(BigDecimal.ZERO)
                .createdByUserId(actorId)
                .build();

        CompanyReferralFundingAccountEntity saved = accountRepository.save(newAccount);
        log.info("Initialized new referral funding account {} for company {}", acctNum, companyId);
        return saved;
    }

    private String resolveCurrency(String inputCurrency) {
        String curr = (inputCurrency == null || inputCurrency.isBlank()) ? DEFAULT_CURRENCY : inputCurrency.trim().toUpperCase();
        currencyPrecisionService.validateSupportedCurrency(curr);
        return curr;
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .map(User::getId)
                .orElse(null);
    }

    private void publishDomainEvent(EventType eventType, CompanyReferralFundingTransactionEntity tx, Long actorId) {
        if (eventPublisher == null) return;
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("transactionReference", tx.getTransactionReference());
            payload.put("companyId", tx.getCompanyId());
            payload.put("fundingAccountId", tx.getFundingAccount().getId());
            payload.put("amount", tx.getAmount());
            payload.put("currency", tx.getCurrency());
            payload.put("status", tx.getStatus().name());
            payload.put("timestamp", LocalDateTime.now().toString());

            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("CompanyReferralFundingTransaction")
                    .aggregateId(tx.getId())
                    .userId(actorId)
                    .tenantId(String.valueOf(tx.getCompanyId()))
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .build();

            eventPublisher.publish(event);
        } catch (Exception ex) {
            log.warn("Failed to publish domain event {}: {}", eventType, ex.getMessage());
        }
    }

    private CompanyReferralFundingAccountDto toAccountDto(CompanyReferralFundingAccountEntity entity) {
        return CompanyReferralFundingAccountDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .accountNumber(entity.getAccountNumber())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .totalFundedBalance(entity.getTotalFundedBalance())
                .reservedBalance(entity.getReservedBalance())
                .restrictedBalance(entity.getRestrictedBalance())
                .availableBalance(entity.getAvailableBalance())
                .lifetimeFunded(entity.getLifetimeFunded())
                .lifetimeDisbursed(entity.getLifetimeDisbursed())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CompanyReferralFundingTransactionDto toTransactionDto(CompanyReferralFundingTransactionEntity entity) {
        return CompanyReferralFundingTransactionDto.builder()
                .id(entity.getId())
                .transactionReference(entity.getTransactionReference())
                .fundingAccountId(entity.getFundingAccount().getId())
                .companyId(entity.getCompanyId())
                .transactionType(entity.getTransactionType())
                .status(entity.getStatus())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .fundingMethod(entity.getFundingMethod())
                .paymentGatewayProvider(entity.getPaymentGatewayProvider())
                .gatewayOrderId(entity.getGatewayOrderId())
                .gatewayPaymentId(entity.getGatewayPaymentId())
                .idempotencyKey(entity.getIdempotencyKey())
                .failureReason(entity.getFailureReason())
                .notes(entity.getNotes())
                .initiatedByUserId(entity.getInitiatedByUserId())
                .verifiedByUserId(entity.getVerifiedByUserId())
                .verifiedAt(entity.getVerifiedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

