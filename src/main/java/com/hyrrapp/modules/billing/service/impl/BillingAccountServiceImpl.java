package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.BillingAccountNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.InvalidBillingAccountConfigurationException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingAccountServiceImpl implements BillingAccountService {

    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public BillingAccountDto getOrCreateIndividualAccount(Long userId, String actorEmail) {
        if (userId == null) {
            throw new InvalidBillingAccountConfigurationException("User ID cannot be null for individual billing account");
        }

        Optional<BillingAccountEntity> existing = billingAccountRepository.findByUserIdAndAccountType(
                userId, BillingAccountType.INDIVIDUAL);
        if (existing.isPresent()) {
            return mapToDto(existing.get());
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BillingAccountNotFoundException("User not found with ID: " + userId));

        String accountNumber = String.format("BA-IND-%d-%s", user.getId(),
                UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        String name = (user.getFirstName() != null ? user.getFirstName() : "") + " "
                + (user.getLastName() != null ? user.getLastName() : "");
        name = name.trim().isEmpty() ? user.getName() : name.trim();
        if (name == null || name.isBlank()) {
            name = "User " + user.getId();
        }

        BillingAccountEntity account = BillingAccountEntity.builder()
                .accountNumber(accountNumber)
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(user.getId())
                .companyId(null)
                .billingName(name)
                .billingEmail(user.getEmail())
                .currency("INR")
                .status(BillingAccountStatus.ACTIVE)
                .createdBy(actorEmail != null ? actorEmail : "system")
                .updatedBy(actorEmail != null ? actorEmail : "system")
                .build();

        BillingAccountEntity saved = billingAccountRepository.save(account);
        logAudit(actorEmail, "CREATE_BILLING_ACCOUNT", "BillingAccount", saved.getId().toString(),
                "Created individual billing account " + saved.getAccountNumber() + " for user " + user.getId());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public BillingAccountDto getOrCreateCompanyAccount(Long companyId, String actorEmail) {
        if (companyId == null) {
            throw new InvalidBillingAccountConfigurationException("Company ID cannot be null for company billing account");
        }

        Optional<BillingAccountEntity> existing = billingAccountRepository.findByCompanyIdAndAccountType(
                companyId, BillingAccountType.COMPANY);
        if (existing.isPresent()) {
            return mapToDto(existing.get());
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new BillingAccountNotFoundException("Company not found with ID: " + companyId));

        String accountNumber = String.format("BA-CMP-%d-%s", company.getId(),
                UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        String email = company.getEmail() != null ? company.getEmail() : company.getContactEmail();
        if (email == null || email.isBlank()) {
            email = "billing@company-" + company.getId() + ".local";
        }

        BillingAccountEntity account = BillingAccountEntity.builder()
                .accountNumber(accountNumber)
                .accountType(BillingAccountType.COMPANY)
                .companyId(company.getId())
                .userId(null)
                .billingName(company.getName())
                .billingEmail(email)
                .billingPhone(company.getPhone() != null ? company.getPhone() : company.getContactPhone())
                .billingAddress(company.getAddress())
                .currency("INR")
                .status(BillingAccountStatus.ACTIVE)
                .createdBy(actorEmail != null ? actorEmail : "system")
                .updatedBy(actorEmail != null ? actorEmail : "system")
                .build();

        BillingAccountEntity saved = billingAccountRepository.save(account);
        logAudit(actorEmail, "CREATE_BILLING_ACCOUNT", "BillingAccount", saved.getId().toString(),
                "Created company billing account " + saved.getAccountNumber() + " for company " + company.getId());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAccountDto getBillingAccountById(Long accountId) {
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException(accountId));
        return mapToDto(account);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAccountDto getBillingAccountByNumber(String accountNumber) {
        BillingAccountEntity account = billingAccountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found: " + accountNumber));
        return mapToDto(account);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAccountDto getBillingAccountForUser(Long userId) {
        BillingAccountEntity account = billingAccountRepository.findByUserIdAndAccountType(userId, BillingAccountType.INDIVIDUAL)
                .orElseThrow(() -> new BillingAccountNotFoundException("No individual billing account found for user: " + userId));
        return mapToDto(account);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAccountDto getBillingAccountForCompany(Long companyId) {
        BillingAccountEntity account = billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                .orElseThrow(() -> new BillingAccountNotFoundException("No company billing account found for company: " + companyId));
        return mapToDto(account);
    }

    @Override
    @Transactional
    public BillingAccountDto updateBillingContact(Long accountId, UpdateBillingContactRequest request, String actorEmail) {
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException(accountId));

        if (request.getBillingName() == null || request.getBillingName().trim().isEmpty()) {
            throw new InvalidBillingAccountConfigurationException("Billing contact name cannot be empty");
        }
        if (request.getBillingEmail() == null || !request.getBillingEmail().contains("@")) {
            throw new InvalidBillingAccountConfigurationException("A valid billing contact email is required");
        }

        account.setBillingName(request.getBillingName().trim());
        account.setBillingEmail(request.getBillingEmail().trim().toLowerCase());
        account.setBillingPhone(request.getBillingPhone() != null ? request.getBillingPhone().trim() : null);
        account.setBillingAddress(request.getBillingAddress() != null ? request.getBillingAddress().trim() : null);
        account.setTaxId(request.getTaxId() != null ? request.getTaxId().trim() : null);
        account.setUpdatedBy(actorEmail);

        BillingAccountEntity saved = billingAccountRepository.save(account);
        logAudit(actorEmail, "UPDATE_BILLING_CONTACT", "BillingAccount", saved.getId().toString(),
                "Updated billing contact details for " + saved.getAccountNumber());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingAccountDto> getAllBillingAccounts(BillingAccountType type, BillingAccountStatus status, String search) {
        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        return billingAccountRepository.filterAccounts(type, status, searchTerm).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingMemberDto> getBillingMembers(Long accountId) {
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException(accountId));

        if (account.getAccountType() == BillingAccountType.INDIVIDUAL) {
            User user = userRepository.findById(account.getUserId()).orElse(null);
            if (user == null) {
                return Collections.emptyList();
            }
            return List.of(BillingMemberDto.builder()
                    .userId(user.getId())
                    .fullName(user.getFirstName() + " " + user.getLastName())
                    .email(user.getEmail())
                    .role("ACCOUNT_OWNER")
                    .status("ACTIVE")
                    .canManageBilling(true)
                    .canViewInvoices(true)
                    .build());
        }

        if (account.getAccountType() == BillingAccountType.COMPANY) {
            List<CompanyMember> members = companyMemberRepository.findByCompanyId(account.getCompanyId());
            return members.stream().map(m -> {
                User u = m.getUser();
                boolean isManager = m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN;
                return BillingMemberDto.builder()
                        .userId(u != null ? u.getId() : null)
                        .fullName(u != null ? u.getFirstName() + " " + u.getLastName() : "Unknown")
                        .email(u != null ? u.getEmail() : "Unknown")
                        .role(m.getRole() != null ? m.getRole().name() : "MEMBER")
                        .status(m.getStatus() != null ? m.getStatus().name() : "ACTIVE")
                        .canManageBilling(isManager)
                        .canViewInvoices(isManager)
                        .build();
            }).toList();
        }

        return Collections.emptyList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionEntity> getSubscriptionsForAccount(Long accountId) {
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException(accountId));

        List<SubscriptionEntity> byAccount = subscriptionRepository.findByBillingAccountId(accountId);
        if (!byAccount.isEmpty()) {
            return byAccount;
        }

        // Fallback resolution by tenant reference if legacy migration not yet executed
        if (account.getAccountType() == BillingAccountType.COMPANY && account.getCompanyId() != null) {
            return subscriptionRepository.findByCompanyId(account.getCompanyId());
        }
        if (account.getAccountType() == BillingAccountType.INDIVIDUAL && account.getUserId() != null) {
            return subscriptionRepository.findByUserId(account.getUserId());
        }

        return Collections.emptyList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceEntity> getInvoicesForAccount(Long accountId) {
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException(accountId));

        List<InvoiceEntity> byAccount = invoiceRepository.findByBillingAccountId(accountId);
        if (!byAccount.isEmpty()) {
            return byAccount;
        }

        // Fallback resolution by tenant reference
        if (account.getAccountType() == BillingAccountType.COMPANY && account.getCompanyId() != null) {
            return invoiceRepository.findByCompanyId(account.getCompanyId());
        }
        if (account.getAccountType() == BillingAccountType.INDIVIDUAL && account.getUserId() != null) {
            return invoiceRepository.findByUserId(account.getUserId());
        }

        return Collections.emptyList();
    }

    @Override
    @Transactional
    public ReconciliationReportDto reconcileLegacyOwnership(String actorEmail) {
        log.info("Starting legacy billing ownership reconciliation by {}", actorEmail);

        long subscriptionsScanned = 0;
        long subscriptionsLinked = 0;
        long invoicesScanned = 0;
        long invoicesLinked = 0;
        long newAccounts = 0;
        List<String> ambiguousRecords = new ArrayList<>();

        // 1. Reconcile Subscriptions
        List<SubscriptionEntity> allSubscriptions = subscriptionRepository.findAll();
        subscriptionsScanned = allSubscriptions.size();

        for (SubscriptionEntity sub : allSubscriptions) {
            if (sub.getBillingAccountId() != null) {
                continue;
            }

            if (sub.getCompanyId() != null) {
                BillingAccountDto acc = getOrCreateCompanyAccount(sub.getCompanyId(), actorEmail);
                sub.setBillingAccountId(acc.getId());
                subscriptionRepository.save(sub);
                subscriptionsLinked++;
            } else if (sub.getUserId() != null) {
                BillingAccountDto acc = getOrCreateIndividualAccount(sub.getUserId(), actorEmail);
                sub.setBillingAccountId(acc.getId());
                subscriptionRepository.save(sub);
                subscriptionsLinked++;
            } else {
                ambiguousRecords.add("Subscription #" + sub.getId() + " (status=" + sub.getStatus() + "): missing both companyId and userId");
            }
        }

        // 2. Reconcile Invoices
        List<InvoiceEntity> allInvoices = invoiceRepository.findAll();
        invoicesScanned = allInvoices.size();

        for (InvoiceEntity inv : allInvoices) {
            if (inv.getBillingAccountId() != null) {
                continue;
            }

            if (inv.getCompanyId() != null) {
                BillingAccountDto acc = getOrCreateCompanyAccount(inv.getCompanyId(), actorEmail);
                inv.setBillingAccountId(acc.getId());
                invoiceRepository.save(inv);
                invoicesLinked++;
            } else if (inv.getUserId() != null) {
                BillingAccountDto acc = getOrCreateIndividualAccount(inv.getUserId(), actorEmail);
                inv.setBillingAccountId(acc.getId());
                invoiceRepository.save(inv);
                invoicesLinked++;
            } else {
                ambiguousRecords.add("Invoice #" + inv.getId() + " (" + inv.getInvoiceNumber() + "): missing both companyId and userId");
            }
        }

        logAudit(actorEmail, "RECONCILE_BILLING_OWNERSHIP", "BillingAccount", "ALL",
                String.format("Reconciliation complete. Linked %d subscriptions, %d invoices. Ambiguous records: %d",
                        subscriptionsLinked, invoicesLinked, ambiguousRecords.size()));

        return ReconciliationReportDto.builder()
                .executedAt(LocalDateTime.now())
                .totalSubscriptionsScanned(subscriptionsScanned)
                .subscriptionsLinkedToAccount(subscriptionsLinked)
                .totalInvoicesScanned(invoicesScanned)
                .invoicesLinkedToAccount(invoicesLinked)
                .newlyCreatedAccountsCount(newAccounts)
                .ambiguousRecordsCount(ambiguousRecords.size())
                .ambiguousRecordDetails(ambiguousRecords)
                .build();
    }

    private BillingAccountDto mapToDto(BillingAccountEntity entity) {
        long subCount = subscriptionRepository.findByBillingAccountId(entity.getId()).size();
        if (subCount == 0) {
            if (entity.getAccountType() == BillingAccountType.COMPANY && entity.getCompanyId() != null) {
                subCount = subscriptionRepository.findByCompanyId(entity.getCompanyId()).size();
            } else if (entity.getAccountType() == BillingAccountType.INDIVIDUAL && entity.getUserId() != null) {
                subCount = subscriptionRepository.findByUserId(entity.getUserId()).size();
            }
        }

        long invCount = invoiceRepository.findByBillingAccountId(entity.getId()).size();
        if (invCount == 0) {
            if (entity.getAccountType() == BillingAccountType.COMPANY && entity.getCompanyId() != null) {
                invCount = invoiceRepository.findByCompanyId(entity.getCompanyId()).size();
            } else if (entity.getAccountType() == BillingAccountType.INDIVIDUAL && entity.getUserId() != null) {
                invCount = invoiceRepository.findByUserId(entity.getUserId()).size();
            }
        }

        return BillingAccountDto.builder()
                .id(entity.getId())
                .accountNumber(entity.getAccountNumber())
                .accountType(entity.getAccountType())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .billingName(entity.getBillingName())
                .billingEmail(entity.getBillingEmail())
                .billingPhone(entity.getBillingPhone())
                .billingAddress(entity.getBillingAddress())
                .taxId(entity.getTaxId())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .activeSubscriptionCount(subCount)
                .totalInvoiceCount(invCount)
                .build();
    }

    private void logAudit(String actor, String action, String targetType, String targetId, String details) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actor != null ? actor : "system")
                    .action(action)
                    .targetEntity(targetType)
                    .targetEntityId(targetId)
                    .safeSummary(details)
                    .ipAddress("127.0.0.1")
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to persist billing audit log for action: {}", action, e);
        }
    }
}
