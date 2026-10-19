package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.BillingAccountNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.dto.BillingMemberDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.organization.dto.*;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationBillingServiceImpl implements OrganizationBillingService {

    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingAccountService billingAccountService;
    private final OrganizationBillingProfileRepository profileRepository;
    private final BillingOwnershipTransferRepository transferRepository;
    private final TenantDiagnosticsLogRepository diagnosticsLogRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final QuotaEvaluationService quotaEvaluationService;

    @Override
    @Transactional
    public OrganizationBillingOverviewDto getOrganizationBillingOverview(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new TenantAccessViolationException("Organization not found: " + companyId));

        // Get or create BillingAccount
        BillingAccountDto accountDto = billingAccountService.getOrCreateCompanyAccount(companyId, actor.getEmail());
        BillingAccountEntity account = billingAccountRepository.findById(accountDto.getId())
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found"));

        // Get or create BillingProfile
        OrganizationBillingProfileEntity profile = profileRepository.findByCompanyId(companyId)
                .orElseGet(() -> createDefaultProfile(company, account));

        // Determine caller's role in this company
        String callerRole = resolveCallerCompanyRole(actor, companyId);

        // Fetch active subscription
        SubscriptionEntity activeSub = subscriptionRepository.findActiveByBillingAccountId(account.getId())
                .orElseGet(() -> subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE).orElse(null));

        OrganizationBillingOverviewDto.SubscriptionSummaryDto subSummary = null;
        if (activeSub != null) {
            String planName = "Standard Enterprise";
            String planCode = "ENT-STD";
            BigDecimal price = activeSub.getCurrentPrice();
            String billingInterval = activeSub.getBillingInterval() != null ? activeSub.getBillingInterval().name() : "MONTHLY";

            if (activeSub.getPlanId() != null) {
                Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(activeSub.getPlanId());
                if (planOpt.isPresent()) {
                    planName = planOpt.get().getName();
                    planCode = planOpt.get().getCode();
                    if (price == null) {
                        price = planOpt.get().getPrice();
                    }
                }
            }

            subSummary = OrganizationBillingOverviewDto.SubscriptionSummaryDto.builder()
                    .subscriptionId(activeSub.getId())
                    .planId(activeSub.getPlanId())
                    .planName(planName)
                    .planCode(planCode)
                    .status(activeSub.getStatus() != null ? activeSub.getStatus().name() : "ACTIVE")
                    .currentPeriodStart(activeSub.getCurrentPeriodStart())
                    .currentPeriodEnd(activeSub.getCurrentPeriodEnd())
                    .autoRenew(activeSub.getAutoRenew())
                    .price(price)
                    .billingInterval(billingInterval)
                    .build();
        }

        // Fetch billing members
        List<BillingMemberDto> billingMembers = billingAccountService.getBillingMembers(account.getId());

        // Fetch recent invoices (top 5)
        List<InvoiceEntity> invoices = invoiceRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        List<OrganizationBillingOverviewDto.InvoiceSummaryItemDto> invoiceSummaries = new ArrayList<>();
        int invoiceLimit = Math.min(invoices.size(), 5);
        for (int i = 0; i < invoiceLimit; i++) {
            InvoiceEntity inv = invoices.get(i);
            invoiceSummaries.add(OrganizationBillingOverviewDto.InvoiceSummaryItemDto.builder()
                    .invoiceId(inv.getId())
                    .invoiceNumber(inv.getInvoiceNumber())
                    .totalAmount(inv.getTotalAmount())
                    .currency(inv.getCurrency() != null ? inv.getCurrency() : "INR")
                    .status(inv.getStatus() != null ? inv.getStatus().name() : "ISSUED")
                    .invoiceDate(inv.getCreatedAt())
                    .dueDate(inv.getDueDate())
                    .pdfUrl("/api/v1/billing/invoices/" + inv.getId() + "/download")
                    .build());
        }

        // Fetch recent payments (top 5)
        List<PaymentTransactionEntity> payments = paymentTransactionRepository.findByCustomerIdAndCustomerType(companyId, PlanAudience.COMPANY);
        payments.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        List<OrganizationBillingOverviewDto.PaymentSummaryItemDto> paymentSummaries = new ArrayList<>();
        int paymentLimit = Math.min(payments.size(), 5);
        for (int i = 0; i < paymentLimit; i++) {
            PaymentTransactionEntity pt = payments.get(i);
            paymentSummaries.add(OrganizationBillingOverviewDto.PaymentSummaryItemDto.builder()
                    .paymentId(pt.getId())
                    .transactionReference(pt.getTransactionNo())
                    .amount(pt.getAmount())
                    .currency(pt.getCurrency() != null ? pt.getCurrency() : "INR")
                    .status(pt.getStatus() != null ? pt.getStatus().name() : "SUCCEEDED")
                    .paymentMethod(pt.getProvider() != null ? pt.getProvider().name() : "RAZORPAY")
                    .transactionDate(pt.getCreatedAt())
                    .build());
        }

        // Quota & usage summaries
        List<OrganizationBillingOverviewDto.UsageMetricSummaryDto> usageSummaries = new ArrayList<>();
        try {
            AccountQuotaSummaryDto quotaSummary = quotaEvaluationService.getAccountQuotaSummary(companyId, auth);
            if (quotaSummary != null && quotaSummary.getQuotas() != null) {
                quotaSummary.getQuotas().forEach(m -> {
                    BigDecimal pct = BigDecimal.ZERO;
                    if (m.getConfiguredLimit() != null && m.getConfiguredLimit().compareTo(BigDecimal.ZERO) > 0 && m.getCurrentUsage() != null) {
                        pct = m.getCurrentUsage().multiply(BigDecimal.valueOf(100)).divide(m.getConfiguredLimit(), 1, RoundingMode.HALF_UP);
                    }
                    usageSummaries.add(OrganizationBillingOverviewDto.UsageMetricSummaryDto.builder()
                            .metricKey(m.getMetricKey())
                            .metricName(m.getDisplayName() != null ? m.getDisplayName() : m.getMetricKey())
                            .currentUsage(m.getCurrentUsage())
                            .quotaLimit(m.getConfiguredLimit())
                            .unit(m.getMeasurementUnit() != null ? m.getMeasurementUnit() : "unit")
                            .percentageUsed(pct)
                            .isExceeded(m.isQuotaExceeded())
                            .build());
                });
            }
        } catch (Exception e) {
            log.debug("Usage summary retrieval skipped for company {}: {}", companyId, e.getMessage());
        }

        // Determine available actions based on permissions
        List<String> actions = new ArrayList<>();
        actions.add("CAN_VIEW_OVERVIEW");
        actions.add("CAN_VIEW_INVOICES");
        if ("COMPANY_OWNER".equals(callerRole) || "SUPER_ADMIN".equals(callerRole) || "ADMIN".equals(callerRole)) {
            actions.add("CAN_UPDATE_PROFILE");
            actions.add("CAN_TRANSFER_OWNERSHIP");
            actions.add("CAN_MANAGE_SUBSCRIPTION");
        } else if ("COMPANY_ADMIN".equals(callerRole)) {
            actions.add("CAN_UPDATE_PROFILE");
            actions.add("CAN_MANAGE_SUBSCRIPTION");
        }

        return OrganizationBillingOverviewDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .billingAccountId(account.getId())
                .accountNumber(account.getAccountNumber())
                .accountStatus(account.getStatus().name())
                .currency(account.getCurrency())
                .callerRole(callerRole)
                .activeSubscription(subSummary)
                .billingProfile(mapProfileToDto(profile))
                .billingMembers(billingMembers)
                .recentInvoices(invoiceSummaries)
                .recentPayments(paymentSummaries)
                .usageSummaries(usageSummaries)
                .availableActions(actions)
                .build();
    }

    @Override
    @Transactional
    public OrganizationBillingProfileDto getOrganizationBillingProfile(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new TenantAccessViolationException("Organization not found: " + companyId));

        BillingAccountDto accountDto = billingAccountService.getOrCreateCompanyAccount(companyId, actor.getEmail());
        BillingAccountEntity account = billingAccountRepository.findById(accountDto.getId())
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found"));

        OrganizationBillingProfileEntity profile = profileRepository.findByCompanyId(companyId)
                .orElseGet(() -> createDefaultProfile(company, account));

        return mapProfileToDto(profile);
    }

    @Override
    @Transactional
    public OrganizationBillingProfileDto updateOrganizationBillingProfile(Long companyId, OrganizationBillingProfileRequest request, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new TenantAccessViolationException("Organization not found: " + companyId));

        BillingAccountDto accountDto = billingAccountService.getOrCreateCompanyAccount(companyId, actor.getEmail());
        BillingAccountEntity account = billingAccountRepository.findById(accountDto.getId())
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found"));

        OrganizationBillingProfileEntity profile = profileRepository.findByCompanyId(companyId)
                .orElseGet(() -> createDefaultProfile(company, account));

        // Update profile fields
        profile.setLegalCompanyName(request.getLegalCompanyName().trim());
        profile.setTaxId(request.getTaxId() != null ? request.getTaxId().trim() : null);
        profile.setTaxIdType(request.getTaxIdType() != null ? request.getTaxIdType().trim() : "GSTIN");
        profile.setBillingContactName(request.getBillingContactName().trim());
        profile.setBillingContactEmail(request.getBillingContactEmail().trim().toLowerCase());
        profile.setBillingContactPhone(request.getBillingContactPhone() != null ? request.getBillingContactPhone().trim() : null);
        profile.setBillingAddressLine1(request.getBillingAddressLine1().trim());
        profile.setBillingAddressLine2(request.getBillingAddressLine2() != null ? request.getBillingAddressLine2().trim() : null);
        profile.setCity(request.getCity().trim());
        profile.setStateOrProvince(request.getStateOrProvince() != null ? request.getStateOrProvince().trim() : null);
        profile.setPostalCode(request.getPostalCode().trim());
        if (request.getCountryCode() != null && !request.getCountryCode().isBlank()) {
            profile.setCountryCode(request.getCountryCode().trim().toUpperCase());
        }
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            profile.setCurrency(request.getCurrency().trim().toUpperCase());
        }
        if (request.getNotes() != null) {
            profile.setNotes(request.getNotes().trim());
        }
        profile = profileRepository.save(profile);

        // Keep underlying billing account synchronized
        account.setBillingName(profile.getLegalCompanyName());
        account.setBillingEmail(profile.getBillingContactEmail());
        account.setBillingPhone(profile.getBillingContactPhone());
        account.setBillingAddress(profile.getBillingAddressLine1() + (profile.getCity() != null ? ", " + profile.getCity() : ""));
        account.setTaxId(profile.getTaxId());
        account.setCurrency(profile.getCurrency());
        account.setUpdatedBy(actor.getEmail());
        billingAccountRepository.save(account);

        // Audit log
        recordAuditLog(actor, "UPDATE_ORGANIZATION_BILLING_PROFILE", "OrganizationBillingProfile",
                profile.getId().toString(), "Updated billing profile for company " + company.getName(), "SUCCESS");

        log.info("Tenant isolation: Successfully updated billing profile for company #{} by user {}", companyId, actor.getEmail());
        return mapProfileToDto(profile);
    }

    @Override
    @Transactional
    public OwnershipTransferResponseDto initiateOwnershipTransfer(Long companyId, OwnershipTransferRequest request, Authentication auth) {
        // Enforce strict owner requirement!
        billingOwnershipGuard.assertCompanyOwner(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new TenantAccessViolationException("Organization not found: " + companyId));

        BillingAccountDto accountDto = billingAccountService.getOrCreateCompanyAccount(companyId, actor.getEmail());
        BillingAccountEntity account = billingAccountRepository.findById(accountDto.getId())
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found"));

        // Validate target user
        User targetUser = userRepository.findById(request.getTargetOwnerUserId())
                .orElseThrow(() -> new IllegalArgumentException("Target owner user not found: " + request.getTargetOwnerUserId()));

        if (Objects.equals(actor.getId(), targetUser.getId())) {
            throw new IllegalArgumentException("Cannot transfer ownership to yourself");
        }

        // Verify target user is active member of this company
        companyMemberRepository.findByCompanyIdAndUserId(companyId, targetUser.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("Target user must be an active member of this organization"));

        // Cancel existing pending transfers
        List<BillingOwnershipTransferEntity> pendingTransfers = transferRepository.findByCompanyIdAndStatus(companyId, BillingOwnershipTransferStatus.PENDING);
        for (BillingOwnershipTransferEntity pt : pendingTransfers) {
            pt.setStatus(BillingOwnershipTransferStatus.CANCELLED);
            transferRepository.save(pt);
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        BillingOwnershipTransferEntity transfer = BillingOwnershipTransferEntity.builder()
                .company(company)
                .billingAccount(account)
                .transferToken(token)
                .currentOwnerUser(actor)
                .targetOwnerUser(targetUser)
                .targetOwnerEmail(targetUser.getEmail())
                .reason(request.getReason() != null ? request.getReason().trim() : "Ownership handover")
                .status(BillingOwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        transfer = transferRepository.save(transfer);

        String transferIdStr = transfer.getId() != null ? transfer.getId().toString() : transfer.getTransferToken();
        recordAuditLog(actor, "INITIATE_BILLING_OWNERSHIP_TRANSFER", "BillingOwnershipTransfer",
                transferIdStr, "Initiated ownership transfer for company " + company.getName() + " to " + targetUser.getEmail(), "SUCCESS");


        log.info("Billing ownership transfer initiated for company #{} from {} to {}", companyId, actor.getEmail(), targetUser.getEmail());
        return mapTransferToDto(transfer);
    }

    @Override
    @Transactional
    public OwnershipTransferResponseDto acceptOwnershipTransfer(String transferToken, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        BillingOwnershipTransferEntity transfer = transferRepository.findByTransferToken(transferToken)
                .orElseThrow(() -> new TenantAccessViolationException("Transfer request not found or token invalid"));

        if (transfer.getStatus() != BillingOwnershipTransferStatus.PENDING) {
            throw new IllegalStateException("Ownership transfer is not pending (status: " + transfer.getStatus() + ")");
        }

        if (transfer.getExpiresAt().isBefore(LocalDateTime.now())) {
            transfer.setStatus(BillingOwnershipTransferStatus.EXPIRED);
            transferRepository.save(transfer);
            throw new IllegalStateException("Ownership transfer request has expired");
        }

        // Verify that caller is the target user
        if (!Objects.equals(actor.getId(), transfer.getTargetOwnerUser().getId())) {
            log.warn("SECURITY ALERT: User {} attempted to accept ownership transfer meant for {}",
                    actor.getEmail(), transfer.getTargetOwnerUser().getEmail());
            throw new TenantAccessViolationException("Access denied: You are not the designated recipient of this ownership transfer");
        }

        Long companyId = transfer.getCompany().getId();

        // Promote target member to COMPANY_OWNER
        CompanyMember targetMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new TenantAccessViolationException("Target user is no longer an active member of this organization"));

        targetMember.setRole(CompanyRole.COMPANY_OWNER);
        companyMemberRepository.save(targetMember);

        // Downgrade previous owner to COMPANY_ADMIN (if still active member)
        companyMemberRepository.findByCompanyIdAndUserId(companyId, transfer.getCurrentOwnerUser().getId())
                .ifPresent(prevOwnerMember -> {
                    prevOwnerMember.setRole(CompanyRole.COMPANY_ADMIN);
                    companyMemberRepository.save(prevOwnerMember);
                });

        // Update transfer status
        transfer.setStatus(BillingOwnershipTransferStatus.ACCEPTED);
        transfer.setCompletedAt(LocalDateTime.now());
        transfer = transferRepository.save(transfer);

        // Update billing contact in organization profile
        profileRepository.findByCompanyId(companyId).ifPresent(p -> {
            String contactName = actor.getName() != null ? actor.getName()
                    : (actor.getFirstName() != null ? actor.getFirstName() + " " + actor.getLastName() : actor.getEmail());
            p.setBillingContactName(contactName);
            p.setBillingContactEmail(actor.getEmail());
            profileRepository.save(p);
        });

        recordAuditLog(actor, "ACCEPT_BILLING_OWNERSHIP_TRANSFER", "BillingOwnershipTransfer",
                transfer.getId() != null ? transfer.getId().toString() : "TRANSFER", "Accepted billing ownership for company #" + companyId, "SUCCESS");

        log.info("Billing ownership transferred successfully for company #{} to {}", companyId, actor.getEmail());
        return mapTransferToDto(transfer);
    }

    @Override
    @Transactional
    public OwnershipTransferResponseDto cancelOwnershipTransfer(Long companyId, Long transferId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        BillingOwnershipTransferEntity transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new TenantAccessViolationException("Transfer request not found: " + transferId));

        if (!Objects.equals(transfer.getCompany().getId(), companyId)) {
            throw new TenantAccessViolationException("Transfer request does not belong to this organization");
        }

        boolean isSuperAdmin = billingOwnershipGuard.isPlatformAdmin(actor);
        boolean isInitiator = Objects.equals(actor.getId(), transfer.getCurrentOwnerUser().getId());

        if (!isSuperAdmin && !isInitiator) {
            billingOwnershipGuard.assertCompanyOwner(auth, companyId);
        }

        transfer.setStatus(BillingOwnershipTransferStatus.CANCELLED);
        transfer = transferRepository.save(transfer);

        recordAuditLog(actor, "CANCEL_BILLING_OWNERSHIP_TRANSFER", "BillingOwnershipTransfer",
                transfer.getId() != null ? transfer.getId().toString() : transferId.toString(), "Cancelled ownership transfer for company #" + companyId, "SUCCESS");

        return mapTransferToDto(transfer);

    }

    @Override
    @Transactional(readOnly = true)
    public List<OwnershipTransferResponseDto> getOwnershipTransfers(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return transferRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(this::mapTransferToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionEntity> getOrganizationSubscriptions(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return subscriptionRepository.findByCompanyId(companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceEntity> getOrganizationInvoices(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return invoiceRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountQuotaSummaryDto getOrganizationUsage(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return quotaEvaluationService.getAccountQuotaSummary(companyId, auth);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminOrganizationDirectoryItemDto> getSuperAdminOrganizationDirectory(String search, String status, Pageable pageable) {
        Page<Company> companies;
        if (search != null && !search.isBlank()) {
            companies = companyRepository.searchCompanies(search, status, null, null, null, pageable);
        } else {
            companies = companyRepository.findAll(pageable);
        }

        List<SuperAdminOrganizationDirectoryItemDto> items = new ArrayList<>();
        for (Company comp : companies.getContent()) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findByCompanyIdAndAccountType(comp.getId(), BillingAccountType.COMPANY);
            Long accId = accOpt.map(BillingAccountEntity::getId).orElse(null);
            String accNum = accOpt.map(BillingAccountEntity::getAccountNumber).orElse(null);
            String accStatus = accOpt.map(a -> a.getStatus().name()).orElse("UNMAPPED");

            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(comp.getId(), SubscriptionStatus.ACTIVE);
            String subStatus = subOpt.map(s -> s.getStatus().name()).orElse("NONE");
            String planName = subOpt.flatMap(s -> planRepository.findById(s.getPlanId())).map(SubscriptionPlanEntity::getName).orElse("None");

            long inconsistencies = 0L;
            if (accOpt.isEmpty()) {
                inconsistencies++;
            }
            if (subOpt.isPresent() && accOpt.isPresent() && !Objects.equals(subOpt.get().getBillingAccountId(), accOpt.get().getId())) {
                inconsistencies++;
            }

            items.add(SuperAdminOrganizationDirectoryItemDto.builder()
                    .companyId(comp.getId())
                    .companyName(comp.getName())
                    .domain(comp.getDomain())
                    .billingAccountId(accId)
                    .accountNumber(accNum)
                    .accountStatus(accStatus)
                    .subscriptionStatus(subStatus)
                    .planName(planName)
                    .membersCount(comp.getMembersCount())
                    .inconsistenciesCount(inconsistencies)
                    .createdAt(comp.getCreatedAt())
                    .build());
        }

        return new PageImpl<>(items, pageable, companies.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationBillingOverviewDto getSuperAdminOrganizationDetails(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new TenantAccessViolationException("Organization not found: " + companyId));

        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY);
        BillingAccountEntity account = accountOpt.orElse(null);

        Optional<OrganizationBillingProfileEntity> profileOpt = profileRepository.findByCompanyId(companyId);

        SubscriptionEntity activeSub = (account != null)
                ? subscriptionRepository.findActiveByBillingAccountId(account.getId()).orElse(null)
                : subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE).orElse(null);

        OrganizationBillingOverviewDto.SubscriptionSummaryDto subSummary = null;
        if (activeSub != null) {
            String planName = "Standard Enterprise";
            String planCode = "ENT-STD";
            BigDecimal price = activeSub.getCurrentPrice();
            String billingInterval = activeSub.getBillingInterval() != null ? activeSub.getBillingInterval().name() : "MONTHLY";

            if (activeSub.getPlanId() != null) {
                Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(activeSub.getPlanId());
                if (planOpt.isPresent()) {
                    planName = planOpt.get().getName();
                    planCode = planOpt.get().getCode();
                    if (price == null) {
                        price = planOpt.get().getPrice();
                    }
                }
            }

            subSummary = OrganizationBillingOverviewDto.SubscriptionSummaryDto.builder()
                    .subscriptionId(activeSub.getId())
                    .planId(activeSub.getPlanId())
                    .planName(planName)
                    .planCode(planCode)
                    .status(activeSub.getStatus() != null ? activeSub.getStatus().name() : "ACTIVE")
                    .currentPeriodStart(activeSub.getCurrentPeriodStart())
                    .currentPeriodEnd(activeSub.getCurrentPeriodEnd())
                    .autoRenew(activeSub.getAutoRenew())
                    .price(price)
                    .billingInterval(billingInterval)
                    .build();
        }

        List<BillingMemberDto> billingMembers = account != null ? billingAccountService.getBillingMembers(account.getId()) : Collections.emptyList();
        List<InvoiceEntity> invoices = invoiceRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        List<OrganizationBillingOverviewDto.InvoiceSummaryItemDto> invoiceSummaries = invoices.stream().limit(10).map(inv ->
                OrganizationBillingOverviewDto.InvoiceSummaryItemDto.builder()
                        .invoiceId(inv.getId())
                        .invoiceNumber(inv.getInvoiceNumber())
                        .totalAmount(inv.getTotalAmount())
                        .currency(inv.getCurrency() != null ? inv.getCurrency() : "INR")
                        .status(inv.getStatus() != null ? inv.getStatus().name() : "ISSUED")
                        .invoiceDate(inv.getCreatedAt())
                        .dueDate(inv.getDueDate())
                        .pdfUrl("/api/v1/billing/invoices/" + inv.getId() + "/download")
                        .build()
        ).toList();

        List<PaymentTransactionEntity> payments = paymentTransactionRepository.findByCustomerIdAndCustomerType(companyId, PlanAudience.COMPANY);
        payments.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        List<OrganizationBillingOverviewDto.PaymentSummaryItemDto> paymentSummaries = payments.stream().limit(10).map(pt ->
                OrganizationBillingOverviewDto.PaymentSummaryItemDto.builder()
                        .paymentId(pt.getId())
                        .transactionReference(pt.getTransactionNo())
                        .amount(pt.getAmount())
                        .currency(pt.getCurrency() != null ? pt.getCurrency() : "INR")
                        .status(pt.getStatus() != null ? pt.getStatus().name() : "SUCCEEDED")
                        .paymentMethod(pt.getProvider() != null ? pt.getProvider().name() : "RAZORPAY")
                        .transactionDate(pt.getCreatedAt())
                        .build()
        ).toList();

        List<String> actions = List.of(
                "CAN_VIEW_OVERVIEW", "CAN_UPDATE_PROFILE", "CAN_TRANSFER_OWNERSHIP",
                "CAN_MANAGE_SUBSCRIPTION", "CAN_VIEW_INVOICES", "SUPER_ADMIN_REMEDIATION"
        );

        return OrganizationBillingOverviewDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .billingAccountId(account != null ? account.getId() : null)
                .accountNumber(account != null ? account.getAccountNumber() : "UNMAPPED")
                .accountStatus(account != null ? account.getStatus().name() : "UNMAPPED")
                .currency(account != null ? account.getCurrency() : "INR")
                .callerRole("SUPER_ADMIN")
                .activeSubscription(subSummary)
                .billingProfile(profileOpt.map(this::mapProfileToDto).orElse(null))
                .billingMembers(billingMembers)
                .recentInvoices(invoiceSummaries)
                .recentPayments(paymentSummaries)
                .usageSummaries(Collections.emptyList())
                .availableActions(actions)
                .build();
    }

    @Override
    @Transactional
    public TenantDiagnosticsResultDto runOwnershipDiagnostics(Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        List<Company> allCompanies = companyRepository.findAll();
        List<TenantDiagnosticsLogEntity> newIssues = new ArrayList<>();

        for (Company comp : allCompanies) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findByCompanyIdAndAccountType(comp.getId(), BillingAccountType.COMPANY);

            // Check 1: Missing Billing Account
            if (accOpt.isEmpty()) {
                newIssues.add(TenantDiagnosticsLogEntity.builder()
                        .companyId(comp.getId())
                        .issueCategory(DiagnosticsIssueCategory.MISSING_BILLING_ACCOUNT)
                        .severity(DiagnosticsSeverity.CRITICAL)
                        .description("Organization #" + comp.getId() + " (" + comp.getName() + ") has no designated billing account.")
                        .remediationSuggestion("Execute billingAccountService.getOrCreateCompanyAccount(" + comp.getId() + ") to establish account relationship.")
                        .status("OPEN")
                        .build());
            } else {
                BillingAccountEntity acc = accOpt.get();

                // Check 2: Subscriptions with mismatched or unmapped billing accounts
                List<SubscriptionEntity> subs = subscriptionRepository.findByCompanyId(comp.getId());
                long activeCount = 0;
                for (SubscriptionEntity sub : subs) {
                    if (sub.getStatus() == SubscriptionStatus.ACTIVE) {
                        activeCount++;
                    }
                    if (sub.getBillingAccountId() == null || !Objects.equals(sub.getBillingAccountId(), acc.getId())) {
                        newIssues.add(TenantDiagnosticsLogEntity.builder()
                                .companyId(comp.getId())
                                .billingAccountId(acc.getId())
                                .issueCategory(DiagnosticsIssueCategory.UNMAPPED_SUBSCRIPTION)
                                .severity(DiagnosticsSeverity.CRITICAL)
                                .description("Subscription #" + sub.getId() + " belongs to company #" + comp.getId() + " but references inconsistent billingAccountId: " + sub.getBillingAccountId())
                                .remediationSuggestion("Update subscription #" + sub.getId() + " billingAccountId to " + acc.getId())
                                .status("OPEN")
                                .build());
                    }
                }

                // Check 3: Multiple active subscriptions
                if (activeCount > 1) {
                    newIssues.add(TenantDiagnosticsLogEntity.builder()
                            .companyId(comp.getId())
                            .billingAccountId(acc.getId())
                            .issueCategory(DiagnosticsIssueCategory.MULTIPLE_ACTIVE_SUBSCRIPTIONS)
                            .severity(DiagnosticsSeverity.WARNING)
                            .description("Organization #" + comp.getId() + " has " + activeCount + " active subscriptions simultaneously.")
                            .remediationSuggestion("Review subscription lifecycle and consolidate or cancel superseded plans.")
                            .status("OPEN")
                            .build());
                }

                // Check 4: Invoices with mismatched billing accounts
                List<InvoiceEntity> invoices = invoiceRepository.findByCompanyId(comp.getId());
                for (InvoiceEntity inv : invoices) {
                    if (inv.getBillingAccountId() == null || !Objects.equals(inv.getBillingAccountId(), acc.getId())) {
                        newIssues.add(TenantDiagnosticsLogEntity.builder()
                                .companyId(comp.getId())
                                .billingAccountId(acc.getId())
                                .issueCategory(DiagnosticsIssueCategory.ORPHANED_INVOICE)
                                .severity(DiagnosticsSeverity.WARNING)
                                .description("Invoice #" + inv.getId() + " (" + inv.getInvoiceNumber() + ") has inconsistent billing account reference.")
                                .remediationSuggestion("Update invoice #" + inv.getId() + " billingAccountId to " + acc.getId())
                                .status("OPEN")
                                .build());
                    }
                }
            }
        }

        if (!newIssues.isEmpty()) {
            diagnosticsLogRepository.saveAll(newIssues);
        }

        long openIssues = diagnosticsLogRepository.countByStatus("OPEN");
        long criticalCount = diagnosticsLogRepository.countBySeverityAndStatus(DiagnosticsSeverity.CRITICAL, "OPEN");
        long warningCount = diagnosticsLogRepository.countBySeverityAndStatus(DiagnosticsSeverity.WARNING, "OPEN");
        List<TenantDiagnosticsLogEntity> openList = diagnosticsLogRepository.findByStatusOrderByDetectedAtDesc("OPEN");

        recordAuditLog(actor, "RUN_TENANT_OWNERSHIP_DIAGNOSTICS", "SystemDiagnostics",
                "DIAG-" + System.currentTimeMillis(), "Ran tenant ownership diagnostics. Found " + openIssues + " open issues.", "SUCCESS");

        log.info("Ownership diagnostics completed by {}: {} open issues detected ({} critical)",
                actor.getEmail(), openIssues, criticalCount);

        return TenantDiagnosticsResultDto.builder()
                .totalIssuesFound(openIssues)
                .criticalCount(criticalCount)
                .warningCount(warningCount)
                .openIssuesCount(openIssues)
                .issues(openList)
                .build();
    }

    @Override
    @Transactional
    public TenantDiagnosticsLogEntity resolveDiagnosticIssue(Long issueId, ResolveDiagnosticIssueRequest request, Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        TenantDiagnosticsLogEntity logEntry = diagnosticsLogRepository.findById(issueId)
                .orElseThrow(() -> new IllegalArgumentException("Diagnostic issue not found: " + issueId));

        logEntry.setStatus("RESOLVED");
        logEntry.setResolvedAt(LocalDateTime.now());
        logEntry.setResolvedBy(actor.getEmail());
        if (request != null && request.getResolutionNotes() != null) {
            logEntry.setRemediationSuggestion(logEntry.getRemediationSuggestion() + " | Notes: " + request.getResolutionNotes());
        }

        logEntry = diagnosticsLogRepository.save(logEntry);

        recordAuditLog(actor, "RESOLVE_TENANT_DIAGNOSTIC_ISSUE", "TenantDiagnosticsLog",
                issueId.toString(), "Resolved diagnostic issue #" + issueId, "SUCCESS");

        return logEntry;
    }

    private OrganizationBillingProfileEntity createDefaultProfile(Company company, BillingAccountEntity account) {
        OrganizationBillingProfileEntity profile = OrganizationBillingProfileEntity.builder()
                .company(company)
                .billingAccount(account)
                .legalCompanyName(company.getLegalRegisteredName() != null ? company.getLegalRegisteredName() : company.getName())
                .taxId(company.getTaxIdEin())
                .taxIdType("GSTIN")
                .billingContactName(company.getContactPersonName() != null ? company.getContactPersonName() : "Billing Contact")
                .billingContactEmail(company.getContactEmail() != null ? company.getContactEmail() : (company.getEmail() != null ? company.getEmail() : "billing@" + company.getDomain()))
                .billingContactPhone(company.getContactPhone() != null ? company.getContactPhone() : company.getPhone())
                .billingAddressLine1(company.getAddress() != null ? company.getAddress() : "100 Corporate Parkway")
                .city(company.getCity() != null ? company.getCity() : "Bangalore")
                .stateOrProvince(company.getState() != null ? company.getState() : "Karnataka")
                .postalCode("560001")
                .countryCode(company.getCountry() != null ? company.getCountry() : "IN")
                .currency(account.getCurrency() != null ? account.getCurrency() : "INR")
                .status("ACTIVE")
                .build();

        return profileRepository.save(profile);
    }

    private String resolveCallerCompanyRole(User actor, Long companyId) {
        if (billingOwnershipGuard.isPlatformAdmin(actor)) {
            return actor.getRole().name();
        }
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .map(m -> m.getRole().name())
                .orElse("RECRUITER");
    }

    private OrganizationBillingProfileDto mapProfileToDto(OrganizationBillingProfileEntity p) {
        return OrganizationBillingProfileDto.builder()
                .id(p.getId())
                .companyId(p.getCompany() != null ? p.getCompany().getId() : null)
                .companyName(p.getCompany() != null ? p.getCompany().getName() : null)
                .billingAccountId(p.getBillingAccount() != null ? p.getBillingAccount().getId() : null)
                .accountNumber(p.getBillingAccount() != null ? p.getBillingAccount().getAccountNumber() : null)
                .legalCompanyName(p.getLegalCompanyName())
                .taxId(p.getTaxId())
                .taxIdType(p.getTaxIdType())
                .billingContactName(p.getBillingContactName())
                .billingContactEmail(p.getBillingContactEmail())
                .billingContactPhone(p.getBillingContactPhone())
                .billingAddressLine1(p.getBillingAddressLine1())
                .billingAddressLine2(p.getBillingAddressLine2())
                .city(p.getCity())
                .stateOrProvince(p.getStateOrProvince())
                .postalCode(p.getPostalCode())
                .countryCode(p.getCountryCode())
                .currency(p.getCurrency())
                .notes(p.getNotes())
                .status(p.getStatus())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private OwnershipTransferResponseDto mapTransferToDto(BillingOwnershipTransferEntity t) {
        return OwnershipTransferResponseDto.builder()
                .id(t.getId())
                .companyId(t.getCompany() != null ? t.getCompany().getId() : null)
                .billingAccountId(t.getBillingAccount() != null ? t.getBillingAccount().getId() : null)
                .transferToken(t.getTransferToken())
                .currentOwnerUserId(t.getCurrentOwnerUser() != null ? t.getCurrentOwnerUser().getId() : null)
                .currentOwnerEmail(t.getCurrentOwnerUser() != null ? t.getCurrentOwnerUser().getEmail() : null)
                .targetOwnerUserId(t.getTargetOwnerUser() != null ? t.getTargetOwnerUser().getId() : null)
                .targetOwnerEmail(t.getTargetOwnerEmail())
                .reason(t.getReason())
                .status(t.getStatus())
                .expiresAt(t.getExpiresAt())
                .completedAt(t.getCompletedAt())
                .createdAt(t.getCreatedAt())
                .build();
    }

    private void recordAuditLog(User actor, String action, String targetEntity, String targetId, String summary, String outcome) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorId(actor.getId())
                    .actorEmail(actor.getEmail())
                    .actorRole(actor.getRole() != null ? actor.getRole().name() : "USER")
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetId)
                    .safeSummary(summary)
                    .outcome(outcome)
                    .severity("INFO")
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to record billing audit log: {}", e.getMessage());
        }
    }
}
