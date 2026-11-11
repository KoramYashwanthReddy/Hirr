package com.hyrrapp.modules.referral.ledger.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.entity.ReferralFinancialTransactionClassificationEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountMappingEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAuditLogEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import com.hyrrapp.modules.referral.ledger.enums.TransactionClassificationStatus;
import com.hyrrapp.modules.referral.ledger.repository.ReferralFinancialTransactionClassificationRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountMappingRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerAccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralLedgerAccountServiceImpl implements ReferralLedgerAccountService {

    private final ReferralLedgerAccountRepository accountRepository;
    private final ReferralFinancialTransactionClassificationRepository classificationRepository;
    private final ReferralLedgerAccountMappingRepository mappingRepository;
    private final ReferralLedgerAuditLogRepository auditLogRepository;
    private final ReferralLedgerEntryRepository entryRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher eventPublisher;

    // ── Account Hierarchy & Management ──

    @Override
    @Transactional
    public LedgerAccountDto createAccount(Long companyId, CreateLedgerAccountRequest request, Long actorUserId) {
        String code = request.getAccountCode().trim().toUpperCase();

        if (accountRepository.existsByAccountCodeAndCompany(code, companyId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_ACCOUNT_CODE, "Account code already exists: " + code);
        }

        String currency = request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "USD";
        currencyPrecisionService.validateSupportedCurrency(currency);

        String path = "/" + code + "/";
        if (request.getParentAccountId() != null) {
            ReferralLedgerAccountEntity parent = accountRepository.findById(request.getParentAccountId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_ACCOUNT_PARENT, "Parent account not found: " + request.getParentAccountId()));

            validateParentTenantScope(companyId, parent);
            path = parent.getAccountPath() + code + "/";
        }

        ReferralLedgerAccountEntity entity = ReferralLedgerAccountEntity.builder()
                .companyId(companyId)
                .accountCode(code)
                .accountName(request.getAccountName().trim())
                .accountType(request.getAccountType())
                .accountSubtype(request.getAccountSubtype())
                .parentAccountId(request.getParentAccountId())
                .accountPath(path)
                .currency(currency)
                .status(AccountStatus.ACTIVE)
                .isPostingAllowed(Boolean.TRUE.equals(request.getIsPostingAllowed()))
                .isSystemAccount(false)
                .description(request.getDescription())
                .build();

        ReferralLedgerAccountEntity saved = accountRepository.save(entity);

        recordAuditLog(companyId, EventType.LEDGER_ACCOUNT_CREATED.name(), "ACCOUNT", saved.getAccountCode(), saved.getId(), actorUserId, "Created account " + saved.getAccountCode());
        publishDomainEvent(EventType.LEDGER_ACCOUNT_CREATED, companyId, "ACCOUNT", saved.getId(), Map.of("accountCode", saved.getAccountCode(), "accountType", saved.getAccountType().name()));

        return mapToAccountDto(saved);
    }

    @Override
    @Transactional
    public LedgerAccountDto updateAccount(Long companyId, Long accountId, UpdateLedgerAccountRequest request, Long actorUserId) {
        ReferralLedgerAccountEntity entity = getAuthorizedAccount(companyId, accountId);

        // Check reparenting
        if (request.getParentAccountId() != null && !request.getParentAccountId().equals(entity.getParentAccountId())) {
            ReferralLedgerAccountEntity newParent = accountRepository.findById(request.getParentAccountId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_ACCOUNT_PARENT, "New parent account not found: " + request.getParentAccountId()));

            validateParentTenantScope(companyId, newParent);

            // Circular hierarchy check
            if (newParent.getId().equals(entity.getId())) {
                throw new BusinessException(ErrorCode.CIRCULAR_ACCOUNT_HIERARCHY, "Account cannot be its own parent");
            }
            if (newParent.getAccountPath().startsWith(entity.getAccountPath())) {
                throw new BusinessException(ErrorCode.CIRCULAR_ACCOUNT_HIERARCHY, "Cannot reparent account to its own descendant: " + newParent.getAccountCode());
            }

            String oldPathPrefix = entity.getAccountPath();
            String newPathPrefix = newParent.getAccountPath() + entity.getAccountCode() + "/";

            entity.setParentAccountId(newParent.getId());
            entity.setAccountPath(newPathPrefix);

            // Update subtree paths
            List<ReferralLedgerAccountEntity> subtree = accountRepository.findByAccountPathStartingWith(oldPathPrefix);
            for (ReferralLedgerAccountEntity child : subtree) {
                if (!child.getId().equals(entity.getId())) {
                    String updatedSubPath = newPathPrefix + child.getAccountPath().substring(oldPathPrefix.length());
                    child.setAccountPath(updatedSubPath);
                    accountRepository.save(child);
                }
            }
        }

        if (request.getAccountName() != null && !request.getAccountName().isBlank()) {
            entity.setAccountName(request.getAccountName().trim());
        }
        if (request.getAccountSubtype() != null) {
            entity.setAccountSubtype(request.getAccountSubtype().trim());
        }
        if (request.getStatus() != null && request.getStatus() != entity.getStatus()) {
            entity.setStatus(request.getStatus());
            publishDomainEvent(EventType.LEDGER_ACCOUNT_STATUS_CHANGED, companyId, "ACCOUNT", entity.getId(), Map.of("newStatus", request.getStatus().name()));
        }
        if (request.getIsPostingAllowed() != null) {
            entity.setIsPostingAllowed(request.getIsPostingAllowed());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription().trim());
        }

        ReferralLedgerAccountEntity saved = accountRepository.save(entity);
        recordAuditLog(companyId, EventType.LEDGER_ACCOUNT_UPDATED.name(), "ACCOUNT", saved.getAccountCode(), saved.getId(), actorUserId, "Updated account metadata");

        return mapToAccountDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerAccountDto getAccountById(Long companyId, Long accountId) {
        return mapToAccountDto(getAuthorizedAccount(companyId, accountId));
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerAccountDto getAccountByCode(Long companyId, String accountCode) {
        String code = accountCode.trim().toUpperCase();
        List<ReferralLedgerAccountEntity> candidates = accountRepository.findResolvableAccounts(code, companyId);
        if (candidates.isEmpty()) {
            throw new BusinessException(ErrorCode.LEDGER_ACCOUNT_NOT_FOUND, "Account not found: " + code);
        }
        return mapToAccountDto(candidates.get(0));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerAccountDto> listAccounts(Long companyId) {
        return accountRepository.findByCompanyIdOrCompanyIdIsNullOrderByAccountCodeAsc(companyId).stream()
                .map(this::mapToAccountDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerAccountTreeNodeDto> getAccountTree(Long companyId) {
        List<ReferralLedgerAccountEntity> all = accountRepository.findByCompanyIdOrCompanyIdIsNullOrderByAccountCodeAsc(companyId);

        Map<Long, LedgerAccountTreeNodeDto> map = new HashMap<>();
        List<LedgerAccountTreeNodeDto> roots = new ArrayList<>();

        for (ReferralLedgerAccountEntity e : all) {
            LedgerAccountTreeNodeDto node = LedgerAccountTreeNodeDto.builder()
                    .id(e.getId())
                    .companyId(e.getCompanyId())
                    .accountCode(e.getAccountCode())
                    .accountName(e.getAccountName())
                    .accountType(e.getAccountType())
                    .accountSubtype(e.getAccountSubtype())
                    .parentAccountId(e.getParentAccountId())
                    .accountPath(e.getAccountPath())
                    .currency(e.getCurrency())
                    .status(e.getStatus())
                    .isPostingAllowed(e.getIsPostingAllowed())
                    .isSystemAccount(e.getIsSystemAccount())
                    .description(e.getDescription())
                    .children(new ArrayList<>())
                    .build();
            map.put(e.getId(), node);
        }

        for (LedgerAccountTreeNodeDto node : map.values()) {
            if (node.getParentAccountId() == null || !map.containsKey(node.getParentAccountId())) {
                roots.add(node);
            } else {
                map.get(node.getParentAccountId()).getChildren().add(node);
            }
        }

        roots.sort(Comparator.comparing(LedgerAccountTreeNodeDto::getAccountCode));
        return roots;
    }

    @Override
    @Transactional
    public void deleteAccount(Long companyId, Long accountId, Long actorUserId) {
        ReferralLedgerAccountEntity entity = getAuthorizedAccount(companyId, accountId);

        if (Boolean.TRUE.equals(entity.getIsSystemAccount())) {
            throw new BusinessException(ErrorCode.ACCOUNT_CANNOT_BE_DELETED, "System standard accounts cannot be deleted");
        }

        if (accountRepository.existsByParentAccountId(accountId)) {
            throw new BusinessException(ErrorCode.ACCOUNT_CANNOT_BE_DELETED, "Cannot delete account with existing child accounts");
        }

        if (entryRepository.existsByAccountCode(entity.getAccountCode())) {
            throw new BusinessException(ErrorCode.ACCOUNT_CANNOT_BE_DELETED, "Cannot delete account referenced in posted ledger history");
        }

        accountRepository.delete(entity);
        recordAuditLog(companyId, "LEDGER_ACCOUNT_DELETED", "ACCOUNT", entity.getAccountCode(), entity.getId(), actorUserId, "Deleted account " + entity.getAccountCode());
    }

    // ── Transaction Classification ──

    @Override
    @Transactional
    public TransactionClassificationDto createClassification(CreateTransactionClassificationRequest request, Long actorUserId) {
        String code = request.getClassificationCode().trim().toUpperCase();

        if (classificationRepository.existsByClassificationCode(code)) {
            throw new BusinessException(ErrorCode.DUPLICATE_CLASSIFICATION_CODE, "Transaction classification code already exists: " + code);
        }

        ReferralFinancialTransactionClassificationEntity entity = ReferralFinancialTransactionClassificationEntity.builder()
                .classificationCode(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .sourceModule(request.getSourceModule().trim().toUpperCase())
                .status(TransactionClassificationStatus.ACTIVE)
                .build();

        ReferralFinancialTransactionClassificationEntity saved = classificationRepository.save(entity);

        recordAuditLog(null, EventType.TRANSACTION_CLASSIFICATION_CREATED.name(), "TRANSACTION_CLASSIFICATION", saved.getClassificationCode(), saved.getId(), actorUserId, "Created transaction classification " + saved.getClassificationCode());
        publishDomainEvent(EventType.TRANSACTION_CLASSIFICATION_CREATED, null, "TRANSACTION_CLASSIFICATION", saved.getId(), Map.of("code", saved.getClassificationCode()));

        return mapToClassificationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionClassificationDto getClassification(String classificationCode) {
        String code = classificationCode.trim().toUpperCase();
        ReferralFinancialTransactionClassificationEntity entity = classificationRepository.findByClassificationCode(code)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_CLASSIFICATION_NOT_FOUND, "Classification not found: " + code));
        return mapToClassificationDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionClassificationDto> listClassifications() {
        return classificationRepository.findAllByOrderByClassificationCodeAsc().stream()
                .map(this::mapToClassificationDto)
                .collect(Collectors.toList());
    }

    // ── Account Mapping & Resolution ──

    @Override
    @Transactional
    public AccountMappingDto createAccountMapping(Long companyId, CreateAccountMappingRequest request, Long actorUserId) {
        String code = request.getClassificationCode().trim().toUpperCase();
        ReferralFinancialTransactionClassificationEntity classification = classificationRepository.findByClassificationCode(code)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_CLASSIFICATION_NOT_FOUND, "Transaction classification not found: " + code));

        if (classification.getStatus() != TransactionClassificationStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.TRANSACTION_CLASSIFICATION_INACTIVE, "Cannot map inactive transaction classification: " + code);
        }

        String debitCode = request.getDebitAccountCode().trim().toUpperCase();
        String creditCode = request.getCreditAccountCode().trim().toUpperCase();

        if (debitCode.equalsIgnoreCase(creditCode)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Debit and Credit accounts cannot be identical");
        }

        // Validate posting accounts exist and are active
        validateAccountForPosting(companyId, debitCode, request.getCurrency());
        validateAccountForPosting(companyId, creditCode, request.getCurrency());

        Integer maxVersion = mappingRepository.findMaxVersion(code, companyId);
        int nextVersion = (maxVersion != null ? maxVersion : 0) + 1;

        ReferralLedgerAccountMappingEntity mapping = ReferralLedgerAccountMappingEntity.builder()
                .classificationCode(code)
                .companyId(companyId)
                .versionNumber(nextVersion)
                .status(MappingStatus.ACTIVE)
                .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now())
                .effectiveUntil(request.getEffectiveUntil())
                .debitAccountCode(debitCode)
                .creditAccountCode(creditCode)
                .currency(request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "USD")
                .description(request.getDescription())
                .build();

        ReferralLedgerAccountMappingEntity saved = mappingRepository.save(mapping);

        recordAuditLog(companyId, EventType.ACCOUNT_MAPPING_CREATED.name(), "ACCOUNT_MAPPING", saved.getClassificationCode(), saved.getId(), actorUserId, "Created account mapping v" + saved.getVersionNumber());
        publishDomainEvent(EventType.ACCOUNT_MAPPING_CREATED, companyId, "ACCOUNT_MAPPING", saved.getId(), Map.of("code", saved.getClassificationCode(), "version", saved.getVersionNumber()));

        return mapToMappingDto(saved);
    }

    @Override
    @Transactional
    public AccountMappingDto retireMapping(Long companyId, Long mappingId, Long actorUserId) {
        ReferralLedgerAccountMappingEntity mapping = mappingRepository.findById(mappingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_MAPPING_NOT_FOUND, "Mapping not found: " + mappingId));

        if (companyId != null && mapping.getCompanyId() != null && !mapping.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Unauthorized to retire mapping belonging to another company");
        }

        mapping.setStatus(MappingStatus.RETIRED);
        mapping.setEffectiveUntil(LocalDateTime.now());
        ReferralLedgerAccountMappingEntity saved = mappingRepository.save(mapping);

        recordAuditLog(companyId, EventType.ACCOUNT_MAPPING_RETIRED.name(), "ACCOUNT_MAPPING", saved.getClassificationCode(), saved.getId(), actorUserId, "Retired account mapping v" + saved.getVersionNumber());
        publishDomainEvent(EventType.ACCOUNT_MAPPING_RETIRED, companyId, "ACCOUNT_MAPPING", saved.getId(), Map.of("code", saved.getClassificationCode(), "version", saved.getVersionNumber()));

        return mapToMappingDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountMappingDto> listAccountMappings(Long companyId) {
        return mappingRepository.findByCompanyIdOrCompanyIdIsNullOrderByClassificationCodeAscVersionNumberDesc(companyId).stream()
                .map(this::mapToMappingDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedAccountMappingDto resolveMapping(Long companyId, String classificationCode, String currency) {
        String code = classificationCode.trim().toUpperCase();
        ReferralFinancialTransactionClassificationEntity classification = classificationRepository.findByClassificationCode(code)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_CLASSIFICATION_NOT_FOUND, "Classification not found: " + code));

        if (classification.getStatus() != TransactionClassificationStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.TRANSACTION_CLASSIFICATION_INACTIVE, "Transaction classification is inactive: " + code);
        }

        List<ReferralLedgerAccountMappingEntity> mappings = mappingRepository.findActiveEffectiveMappings(code, companyId, LocalDateTime.now());
        if (mappings.isEmpty()) {
            throw new BusinessException(ErrorCode.ACCOUNT_MAPPING_NOT_FOUND, "No active effective mapping found for classification: " + code);
        }

        ReferralLedgerAccountMappingEntity selected = mappings.get(0); // Company-specific preferred, highest version

        // Resolve display names
        String debitName = selected.getDebitAccountCode();
        String creditName = selected.getCreditAccountCode();

        List<ReferralLedgerAccountEntity> debitAccounts = accountRepository.findResolvableAccounts(selected.getDebitAccountCode(), companyId);
        if (!debitAccounts.isEmpty()) debitName = debitAccounts.get(0).getAccountName();

        List<ReferralLedgerAccountEntity> creditAccounts = accountRepository.findResolvableAccounts(selected.getCreditAccountCode(), companyId);
        if (!creditAccounts.isEmpty()) creditName = creditAccounts.get(0).getAccountName();

        return ResolvedAccountMappingDto.builder()
                .classificationCode(selected.getClassificationCode())
                .classificationName(classification.getName())
                .sourceModule(classification.getSourceModule())
                .companyId(selected.getCompanyId())
                .mappingVersion(selected.getVersionNumber())
                .debitAccountCode(selected.getDebitAccountCode())
                .debitAccountName(debitName)
                .creditAccountCode(selected.getCreditAccountCode())
                .creditAccountName(creditName)
                .currency(currency != null ? currency : selected.getCurrency())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public void validateAccountForPosting(Long companyId, String accountCode, String currency) {
        String code = accountCode.trim().toUpperCase();
        List<ReferralLedgerAccountEntity> candidates = accountRepository.findResolvableAccounts(code, companyId);
        if (candidates.isEmpty()) {
            throw new BusinessException(ErrorCode.LEDGER_ACCOUNT_NOT_FOUND, "Account does not exist: " + code);
        }

        ReferralLedgerAccountEntity account = candidates.get(0);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_INACTIVE, "Account is not active for postings: " + code);
        }
        if (!Boolean.TRUE.equals(account.getIsPostingAllowed())) {
            throw new BusinessException(ErrorCode.ACCOUNT_POSTING_NOT_ALLOWED, "Account is a grouping account and cannot accept direct postings: " + code);
        }
        if (currency != null && account.getCurrency() != null) {
            currencyPrecisionService.assertSameCurrency(currency.trim().toUpperCase(), account.getCurrency().trim().toUpperCase(), "Account Posting Validation");
        }
    }

    // ── Internal Helpers ──

    private ReferralLedgerAccountEntity getAuthorizedAccount(Long companyId, Long accountId) {
        ReferralLedgerAccountEntity entity = accountRepository.findById(accountId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LEDGER_ACCOUNT_NOT_FOUND, "Account not found with ID: " + accountId));

        if (companyId != null && entity.getCompanyId() != null && !entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_LEDGER_OPERATION, "Unauthorized access to account of another company");
        }
        return entity;
    }

    private void validateParentTenantScope(Long companyId, ReferralLedgerAccountEntity parent) {
        if (parent.getCompanyId() != null && !parent.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.INVALID_ACCOUNT_PARENT, "Cannot assign parent account belonging to another company");
        }
    }

    private void recordAuditLog(Long companyId, String eventType, String targetType, String targetRef, Long entityId, Long actorUserId, String details) {
        try {
            ReferralLedgerAuditLogEntity logEntity = ReferralLedgerAuditLogEntity.builder()
                    .companyId(companyId)
                    .eventType(eventType)
                    .targetType(targetType)
                    .targetReference(targetRef)
                    .journalId(null)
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
                    .aggregateType(entityType != null ? entityType : "LEDGER_ACCOUNT")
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

    private LedgerAccountDto mapToAccountDto(ReferralLedgerAccountEntity e) {
        return LedgerAccountDto.builder()
                .id(e.getId())
                .companyId(e.getCompanyId())
                .accountCode(e.getAccountCode())
                .accountName(e.getAccountName())
                .accountType(e.getAccountType())
                .accountSubtype(e.getAccountSubtype())
                .parentAccountId(e.getParentAccountId())
                .accountPath(e.getAccountPath())
                .currency(e.getCurrency())
                .status(e.getStatus())
                .isPostingAllowed(e.getIsPostingAllowed())
                .isSystemAccount(e.getIsSystemAccount())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private TransactionClassificationDto mapToClassificationDto(ReferralFinancialTransactionClassificationEntity e) {
        return TransactionClassificationDto.builder()
                .id(e.getId())
                .classificationCode(e.getClassificationCode())
                .name(e.getName())
                .description(e.getDescription())
                .sourceModule(e.getSourceModule())
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private AccountMappingDto mapToMappingDto(ReferralLedgerAccountMappingEntity e) {
        return AccountMappingDto.builder()
                .id(e.getId())
                .classificationCode(e.getClassificationCode())
                .companyId(e.getCompanyId())
                .versionNumber(e.getVersionNumber())
                .status(e.getStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveUntil(e.getEffectiveUntil())
                .debitAccountCode(e.getDebitAccountCode())
                .creditAccountCode(e.getCreditAccountCode())
                .currency(e.getCurrency())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
