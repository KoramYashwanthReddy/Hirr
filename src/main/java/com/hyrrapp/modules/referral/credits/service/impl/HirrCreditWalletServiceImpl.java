package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import com.hyrrapp.modules.referral.credits.model.CreditAccountOwnerRef;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditWalletServiceImpl implements HirrCreditWalletService {

    private static final Set<CompanyRole> PERMITTED_COMPANY_WALLET_READ_ROLES = EnumSet.of(
            CompanyRole.COMPANY_OWNER,
            CompanyRole.COMPANY_ADMIN,
            CompanyRole.RECRUITER,
            CompanyRole.HIRING_MANAGER
    );

    private static final Set<CompanyRole> PERMITTED_COMPANY_WALLET_PROVISION_ROLES = EnumSet.of(
            CompanyRole.COMPANY_OWNER,
            CompanyRole.COMPANY_ADMIN
    );

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final JobPostingRepository jobPostingRepository;

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto provisionWallet(
            ProvisionCreditWalletRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getAccountType() == null) {
            throw new ReferralDomainException("ERR_WALLET_REQUEST_REQUIRED", "Wallet provisioning request and accountType are required");
        }

        // Validate ownership rules before any DB operation
        CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.of(
                request.getAccountType(),
                request.getOwnerUserId(),
                request.getCompanyId(),
                request.getPlatformWalletCode()
        );

        WalletProvisioningSource source = request.getProvisioningSource() != null
                ? request.getProvisioningSource()
                : WalletProvisioningSource.ADMIN_PROVISIONING;

        return switch (ownerRef.getAccountType()) {
            case INDIVIDUAL_CREDIT_ACCOUNT -> provisionIndividualWalletInternal(
                    ownerRef.getOwnerUserId(),
                    source,
                    request.getWalletPurpose(),
                    request.getPolicyReference(),
                    authentication
            );
            case COMPANY_CREDIT_ACCOUNT -> {
                if (request.getOwnerUserId() != null) {
                    throw new ReferralDomainException(
                            "ERR_COMPANY_WALLET_USER_CONFLATION",
                            "Company credit wallet belongs to companyId and must not specify an individual ownerUserId"
                    );
                }
                yield provisionCompanyWalletInternal(
                        ownerRef.getCompanyId(),
                        source,
                        request.getWalletPurpose(),
                        request.getPolicyReference(),
                        authentication
                );
            }
            case PLATFORM_PROMOTIONAL_SOURCE -> provisionPlatformPromotionalWallet(
                    ownerRef.getPlatformWalletCode(),
                    request.getWalletPurpose(),
                    request.getReason(),
                    authentication
            );
        };
    }

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto provisionIndividualWallet(
            Long userId,
            WalletProvisioningSource source,
            Authentication authentication
    ) {
        return provisionIndividualWalletInternal(userId, source, "GENERAL_CREDITS", null, authentication);
    }

    private HirrCreditWalletSummaryDto provisionIndividualWalletInternal(
            Long userId,
            WalletProvisioningSource source,
            String walletPurpose,
            String policyReference,
            Authentication authentication
    ) {
        CreditAccountOwnerRef.forIndividual(userId);

        // If called via an authenticated API request, enforce self-service or platform admin access
        if (authentication != null) {
            verifyIndividualWalletAccess(userId, authentication);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ReferralNotFoundException("User not found for individual wallet provisioning: " + userId));

        if (!user.isActive() || user.isDeleted()) {
            throw new ReferralDomainException(
                    "ERR_INACTIVE_USER_WALLET_PROVISIONING",
                    "Cannot provision a Hirr Credits wallet for an inactive or deactivated user account: " + userId
            );
        }

        Optional<HirrCreditAccountPositionEntity> existing = accountPositionRepository
                .findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId);
        if (existing.isPresent()) {
            return toWalletSummaryDto(existing.get(), true);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String walletRef = "HCA-USR-" + userId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        HirrCreditAccountPositionEntity entity = buildNewZeroBalanceWallet(
                walletRef,
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT,
                userId,
                null,
                null,
                walletPurpose,
                source != null ? source : WalletProvisioningSource.ON_DEMAND,
                actorUserId != null ? actorUserId : userId,
                policyReference
        );

        try {
            HirrCreditAccountPositionEntity saved = accountPositionRepository.save(entity);
            recordAuditLog(
                    saved.getId(),
                    null,
                    actorUserId != null ? actorUserId : userId,
                    actorRole,
                    "INDIVIDUAL_WALLET_PROVISIONED",
                    null,
                    HirrCreditWalletStatus.ACTIVE.name(),
                    "Provisioned individual Hirr Credits wallet via " + saved.getProvisioningSource(),
                    saved.getAccountReference()
            );
            log.info("Provisioned individual Hirr Credits wallet ref={} for userId={}", saved.getAccountReference(), userId);
            return toWalletSummaryDto(saved, false);
        } catch (DataIntegrityViolationException ex) {
            log.info("Concurrent individual wallet creation detected for userId={}; returning existing wallet", userId);
            HirrCreditAccountPositionEntity concurrent = accountPositionRepository
                    .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId)
                    .orElseThrow(() -> ex);
            return toWalletSummaryDto(concurrent, true);
        }
    }

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto provisionCompanyWallet(
            Long companyId,
            WalletProvisioningSource source,
            Authentication authentication
    ) {
        return provisionCompanyWalletInternal(companyId, source, "GENERAL_CREDITS", null, authentication);
    }

    private HirrCreditWalletSummaryDto provisionCompanyWalletInternal(
            Long companyId,
            WalletProvisioningSource source,
            String walletPurpose,
            String policyReference,
            Authentication authentication
    ) {
        CreditAccountOwnerRef.forCompany(companyId);

        if (authentication != null) {
            verifyCompanyWalletProvisionAccess(companyId, authentication);
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ReferralNotFoundException("Company not found for wallet provisioning: " + companyId));

        if (Boolean.TRUE.equals(company.getDeleted()) || !"ACTIVE".equalsIgnoreCase(company.getStatus())) {
            throw new ReferralDomainException(
                    "ERR_INACTIVE_COMPANY_WALLET_PROVISIONING",
                    "Cannot provision a Hirr Credits wallet for an inactive, suspended, or deleted company: " + companyId
            );
        }

        // Section 7.2: Do not bypass company verification
        if (!"VERIFIED".equalsIgnoreCase(company.getVerification())) {
            throw new ReferralDomainException(
                    "ERR_COMPANY_NOT_VERIFIED",
                    "Company " + companyId + " must complete verification (status=VERIFIED) before a company Hirr Credits wallet can be provisioned"
            );
        }

        Optional<HirrCreditAccountPositionEntity> existing = accountPositionRepository
                .findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId);
        if (existing.isPresent()) {
            return toWalletSummaryDto(existing.get(), true);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String walletRef = "HCA-CMP-" + companyId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        HirrCreditAccountPositionEntity entity = buildNewZeroBalanceWallet(
                walletRef,
                HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT,
                null,
                companyId,
                null,
                walletPurpose,
                source != null ? source : WalletProvisioningSource.COMPANY_VERIFICATION,
                actorUserId,
                policyReference
        );

        try {
            HirrCreditAccountPositionEntity saved = accountPositionRepository.save(entity);
            recordAuditLog(
                    saved.getId(),
                    companyId,
                    actorUserId,
                    actorRole,
                    "COMPANY_WALLET_PROVISIONED",
                    null,
                    HirrCreditWalletStatus.ACTIVE.name(),
                    "Provisioned company Hirr Credits wallet for verified companyId=" + companyId,
                    saved.getAccountReference()
            );
            log.info("Provisioned company Hirr Credits wallet ref={} for companyId={}", saved.getAccountReference(), companyId);
            return toWalletSummaryDto(saved, false);
        } catch (DataIntegrityViolationException ex) {
            log.info("Concurrent company wallet creation detected for companyId={}; returning existing wallet", companyId);
            HirrCreditAccountPositionEntity concurrent = accountPositionRepository
                    .findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId)
                    .orElseThrow(() -> ex);
            return toWalletSummaryDto(concurrent, true);
        }
    }

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto provisionPlatformPromotionalWallet(
            String platformWalletCode,
            String walletPurpose,
            String reason,
            Authentication authentication
    ) {
        verifyPlatformAdminAccess(authentication, "Only SUPER_ADMIN or ADMIN may provision or access platform promotional wallets");

        CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.forPlatform(platformWalletCode);
        if (reason == null || reason.isBlank()) {
            throw new ReferralDomainException(
                    "ERR_PLATFORM_WALLET_REASON_REQUIRED",
                    "An auditable reason is required when provisioning a platform promotional wallet"
            );
        }

        String normalizedCode = ownerRef.getPlatformWalletCode();
        Optional<HirrCreditAccountPositionEntity> existing = accountPositionRepository
                .findWithLockByAccountTypeAndPlatformWalletCode(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE, normalizedCode);
        if (existing.isPresent()) {
            return toWalletSummaryDto(existing.get(), true);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String walletRef = "HCA-PLT-" + normalizedCode.replaceAll("[^A-Z0-9]", "") + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        HirrCreditAccountPositionEntity entity = buildNewZeroBalanceWallet(
                walletRef,
                HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE,
                null,
                null,
                normalizedCode,
                walletPurpose != null && !walletPurpose.isBlank() ? walletPurpose.trim() : "PLATFORM_PROMOTIONAL_POOL",
                WalletProvisioningSource.PLATFORM_BOOTSTRAP,
                actorUserId,
                null
        );
        entity.setStatusReason(reason.trim());

        try {
            HirrCreditAccountPositionEntity saved = accountPositionRepository.save(entity);
            recordAuditLog(
                    saved.getId(),
                    null,
                    actorUserId,
                    actorRole,
                    "PLATFORM_WALLET_PROVISIONED",
                    null,
                    HirrCreditWalletStatus.ACTIVE.name(),
                    reason.trim(),
                    saved.getAccountReference()
            );
            log.info("Provisioned platform promotional wallet ref={} code={}", saved.getAccountReference(), normalizedCode);
            return toWalletSummaryDto(saved, false);
        } catch (DataIntegrityViolationException ex) {
            HirrCreditAccountPositionEntity concurrent = accountPositionRepository
                    .findByAccountTypeAndPlatformWalletCode(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE, normalizedCode)
                    .orElseThrow(() -> ex);
            return toWalletSummaryDto(concurrent, true);
        }
    }

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto getMyIndividualWallet(Authentication authentication) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long authenticatedUserId = principal.getId();

        Optional<HirrCreditAccountPositionEntity> existing = accountPositionRepository
                .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, authenticatedUserId);
        if (existing.isPresent()) {
            return toWalletSummaryDto(existing.get(), false);
        }

        // Provision a zero-balance wallet on-demand for an active authenticated user
        return provisionIndividualWalletInternal(
                authenticatedUserId,
                WalletProvisioningSource.ON_DEMAND,
                "GENERAL_CREDITS",
                null,
                authentication
        );
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditWalletSummaryDto getIndividualWallet(Long userId, Authentication authentication) {
        CreditAccountOwnerRef.forIndividual(userId);
        verifyIndividualWalletAccess(userId, authentication);

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId)
                .orElseThrow(() -> new ReferralNotFoundException("Individual Hirr Credits wallet not found for userId: " + userId));

        return toWalletSummaryDto(wallet, false);
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditWalletSummaryDto getCompanyWallet(Long companyId, Authentication authentication) {
        CreditAccountOwnerRef.forCompany(companyId);
        verifyCompanyWalletReadAccess(companyId, authentication);

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId)
                .orElseThrow(() -> new ReferralNotFoundException("Company Hirr Credits wallet not found for companyId: " + companyId));

        return toWalletSummaryDto(wallet, false);
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditWalletSummaryDto getPlatformWallet(String platformWalletCode, Authentication authentication) {
        verifyPlatformAdminAccess(authentication, "Only SUPER_ADMIN or ADMIN may view platform promotional wallets");
        CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.forPlatform(platformWalletCode);

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findByAccountTypeAndPlatformWalletCode(
                        HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE,
                        ownerRef.getPlatformWalletCode()
                )
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Platform promotional wallet not found for code: " + ownerRef.getPlatformWalletCode()));

        return toWalletSummaryDto(wallet, false);
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditWalletSummaryDto getWalletByReference(String walletReference, Authentication authentication) {
        if (walletReference == null || walletReference.isBlank()) {
            throw new ReferralDomainException("ERR_WALLET_REFERENCE_REQUIRED", "Wallet reference is required");
        }
        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findByAccountReference(walletReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Hirr Credits wallet not found: " + walletReference));

        verifyWalletReadAccess(wallet, authentication);
        return toWalletSummaryDto(wallet, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HirrCreditWalletSummaryDto> listPlatformWallets(Authentication authentication) {
        verifyPlatformAdminAccess(authentication, "Only SUPER_ADMIN or ADMIN may list platform promotional wallets");
        return accountPositionRepository
                .findByAccountTypeOrderByCreatedAtDesc(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE)
                .stream()
                .map(w -> toWalletSummaryDto(w, false))
                .toList();
    }

    @Override
    @Transactional
    public HirrCreditWalletSummaryDto transitionWalletStatus(
            String walletReference,
            TransitionCreditWalletStatusRequest request,
            Authentication authentication
    ) {
        if (walletReference == null || walletReference.isBlank()) {
            throw new ReferralDomainException("ERR_WALLET_REFERENCE_REQUIRED", "Wallet reference is required");
        }
        if (request == null || request.getTargetStatus() == null) {
            throw new ReferralDomainException("ERR_TARGET_STATUS_REQUIRED", "Target wallet status is required");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new ReferralDomainException("ERR_STATUS_REASON_REQUIRED", "An auditable reason is required for wallet status transitions");
        }

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findWithLockByAccountReference(walletReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Hirr Credits wallet not found: " + walletReference));

        HirrCreditWalletStatus currentStatus = wallet.getWalletStatus() != null
                ? wallet.getWalletStatus()
                : HirrCreditWalletStatus.ACTIVE;
        HirrCreditWalletStatus targetStatus = request.getTargetStatus();

        // Authorization check for status transition
        verifyWalletStatusTransitionAuthorization(wallet, currentStatus, targetStatus, authentication);

        // Idempotent replay if already in target status
        if (currentStatus == targetStatus) {
            return toWalletSummaryDto(wallet, true);
        }

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new ReferralDomainException(
                    "ERR_INVALID_WALLET_STATUS_TRANSITION",
                    "Invalid wallet lifecycle state transition from " + currentStatus + " to " + targetStatus
                            + " for wallet " + wallet.getAccountReference()
            );
        }

        if (targetStatus == HirrCreditWalletStatus.ACTIVE && Boolean.TRUE.equals(wallet.getFrozenForFraud())) {
            throw new ReferralDomainException(
                    "ERR_WALLET_FROZEN_FOR_FRAUD",
                    "Cannot reactivate wallet " + wallet.getAccountReference() + " while fraud freeze is active"
            );
        }

        if (targetStatus == HirrCreditWalletStatus.CLOSED) {
            BigDecimal reserved = wallet.getReservedCredits() != null ? wallet.getReservedCredits() : BigDecimal.ZERO;
            if (reserved.compareTo(BigDecimal.ZERO) > 0) {
                throw new ReferralDomainException(
                        "ERR_WALLET_CLOSURE_ACTIVE_RESERVATIONS",
                        "Cannot close wallet " + wallet.getAccountReference()
                                + " while reservedCredits (" + reserved + ") > 0.00; settle or release active reservations first"
                );
            }
            wallet.setClosedAt(LocalDateTime.now());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        LocalDateTime now = LocalDateTime.now();

        wallet.setWalletStatus(targetStatus);
        wallet.setStatusReason(request.getReason().trim());
        wallet.setStatusChangedAt(now);
        wallet.setStatusChangedByUserId(actorUserId);

        HirrCreditAccountPositionEntity saved = accountPositionRepository.save(wallet);

        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                "WALLET_STATUS_TRANSITION",
                currentStatus.name(),
                targetStatus.name(),
                request.getReason().trim(),
                saved.getAccountReference()
        );

        log.info("Transitioned Hirr Credits wallet ref={} from {} to {} by userId={}",
                saved.getAccountReference(), currentStatus, targetStatus, actorUserId);

        return toWalletSummaryDto(saved, false);
    }

    @Override
    @Transactional
    public WalletBackfillResultDto backfillEligibleWallets(
            BackfillCreditWalletsRequest request,
            Authentication authentication
    ) {
        verifyPlatformAdminAccess(authentication, "Only SUPER_ADMIN or ADMIN may execute existing-account wallet backfill");

        BackfillCreditWalletsRequest effectiveReq = request != null ? request : new BackfillCreditWalletsRequest();
        int batchSize = (effectiveReq.getBatchSize() != null && effectiveReq.getBatchSize() >= 1 && effectiveReq.getBatchSize() <= 500)
                ? effectiveReq.getBatchSize()
                : 100;

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String backfillRef = "WBF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        int usersExamined = 0;
        int individualCreated = 0;
        int individualSkipped = 0;

        if (effectiveReq.isBackfillIndividualUsers()) {
            int pageNum = 0;
            Page<User> userPage;
            do {
                userPage = userRepository.findByActiveTrue(PageRequest.of(pageNum, batchSize));
                for (User user : userPage.getContent()) {
                    usersExamined++;
                    if (user.isDeleted() || !user.isActive()) {
                        individualSkipped++;
                        continue;
                    }
                    if (accountPositionRepository.existsByAccountTypeAndOwnerUserId(
                            HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, user.getId())) {
                        individualSkipped++;
                        continue;
                    }
                    String walletRef = "HCA-USR-" + user.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                    HirrCreditAccountPositionEntity created = buildNewZeroBalanceWallet(
                            walletRef,
                            HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT,
                            user.getId(),
                            null,
                            null,
                            "GENERAL_CREDITS",
                            WalletProvisioningSource.BACKFILL,
                            actorUserId,
                            null
                    );
                    accountPositionRepository.save(created);
                    individualCreated++;
                }
                pageNum++;
            } while (userPage != null && userPage.hasNext());
        }

        int companiesExamined = 0;
        int companyCreated = 0;
        int companySkipped = 0;

        if (effectiveReq.isBackfillVerifiedCompanies()) {
            List<Company> eligibleCompanies = companyRepository.findEligibleRecommendationCompanies();
            for (Company company : eligibleCompanies) {
                companiesExamined++;
                if (Boolean.TRUE.equals(company.getDeleted())
                        || !"ACTIVE".equalsIgnoreCase(company.getStatus())
                        || !"VERIFIED".equalsIgnoreCase(company.getVerification())) {
                    companySkipped++;
                    continue;
                }
                if (accountPositionRepository.existsByAccountTypeAndCompanyId(
                        HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, company.getId())) {
                    companySkipped++;
                    continue;
                }
                String walletRef = "HCA-CMP-" + company.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                HirrCreditAccountPositionEntity created = buildNewZeroBalanceWallet(
                        walletRef,
                        HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT,
                        null,
                        company.getId(),
                        null,
                        "GENERAL_CREDITS",
                        WalletProvisioningSource.BACKFILL,
                        actorUserId,
                        null
                );
                accountPositionRepository.save(created);
                companyCreated++;
            }
        }

        recordAuditLog(
                0L,
                null,
                actorUserId,
                actorRole,
                "WALLET_BACKFILL_COMPLETED",
                "INDIVIDUAL_CREATED=" + individualCreated,
                "COMPANY_CREATED=" + companyCreated,
                effectiveReq.getReason() != null ? effectiveReq.getReason() : "Controlled existing-account wallet backfill",
                backfillRef
        );

        return WalletBackfillResultDto.builder()
                .backfillReference(backfillRef)
                .usersExaminedCount(usersExamined)
                .individualWalletsCreatedCount(individualCreated)
                .individualWalletsSkippedCount(individualSkipped)
                .companiesExaminedCount(companiesExamined)
                .companyWalletsCreatedCount(companyCreated)
                .companyWalletsSkippedCount(companySkipped)
                .initiatedByUserId(actorUserId)
                .executedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditWalletSummaryDto validateWalletForCreditOperation(
            String walletReference,
            HirrCreditAccountType expectedAccountType,
            Long expectedOwnerUserId,
            Long expectedCompanyId,
            boolean writeOperation,
            Authentication authentication
    ) {
        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findByAccountReference(walletReference)
                .orElseThrow(() -> new ReferralNotFoundException("Hirr Credits wallet not found: " + walletReference));

        if (authentication != null) {
            verifyWalletReadAccess(wallet, authentication);
        }

        if (expectedAccountType != null && wallet.getAccountType() != expectedAccountType) {
            throw new ReferralDomainException(
                    "ERR_WALLET_ACCOUNT_TYPE_MISMATCH",
                    "Wallet " + walletReference + " has accountType " + wallet.getAccountType()
                            + ", which is non-interchangeable with required " + expectedAccountType
            );
        }

        if (expectedOwnerUserId != null && !expectedOwnerUserId.equals(wallet.getOwnerUserId())) {
            throw new ReferralAccessDeniedException("Wallet " + walletReference + " does not belong to userId " + expectedOwnerUserId);
        }

        if (expectedCompanyId != null && !expectedCompanyId.equals(wallet.getCompanyId())) {
            throw new ReferralAccessDeniedException("Wallet " + walletReference + " does not belong to companyId " + expectedCompanyId);
        }

        HirrCreditWalletStatus status = wallet.getWalletStatus() != null
                ? wallet.getWalletStatus()
                : HirrCreditWalletStatus.ACTIVE;

        if (writeOperation) {
            if (!status.canParticipateInCreditOperations()) {
                throw new ReferralDomainException(
                        "ERR_WALLET_NOT_ACTIVE",
                        "Wallet " + walletReference + " is in status " + status + " and cannot participate in credit issuance or redemption"
                );
            }
            if (Boolean.TRUE.equals(wallet.getFrozenForFraud())) {
                throw new ReferralDomainException(
                        "ERR_WALLET_FROZEN_FOR_FRAUD",
                        "Wallet " + walletReference + " is frozen for fraud review and cannot participate in credit operations"
                );
            }
        }

        return toWalletSummaryDto(wallet, false);
    }

    // =========================================================================
    // Helper & Security Verification Methods
    // =========================================================================

    private HirrCreditAccountPositionEntity buildNewZeroBalanceWallet(
            String walletRef,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            String platformWalletCode,
            String walletPurpose,
            WalletProvisioningSource provisioningSource,
            Long provisionedByUserId,
            String policyReference
    ) {
        return HirrCreditAccountPositionEntity.builder()
                .accountReference(walletRef)
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .platformWalletCode(platformWalletCode)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .walletPurpose(walletPurpose != null && !walletPurpose.isBlank() ? walletPurpose.trim() : "GENERAL_CREDITS")
                .provisioningSource(provisioningSource != null ? provisioningSource : WalletProvisioningSource.ON_DEMAND)
                .provisionedByUserId(provisionedByUserId)
                .policyReference(policyReference)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .availableCredits(BigDecimal.ZERO.setScale(2))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .recoveryRestrictionActive(false)
                .frozenForFraud(false)
                .allowNegativeBalance(false)
                .build();
    }

    private void verifyWalletReadAccess(HirrCreditAccountPositionEntity wallet, Authentication authentication) {
        switch (wallet.getAccountType()) {
            case INDIVIDUAL_CREDIT_ACCOUNT -> verifyIndividualWalletAccess(wallet.getOwnerUserId(), authentication);
            case COMPANY_CREDIT_ACCOUNT -> verifyCompanyWalletReadAccess(wallet.getCompanyId(), authentication);
            case PLATFORM_PROMOTIONAL_SOURCE -> verifyPlatformAdminAccess(
                    authentication,
                    "Platform promotional wallets are restricted to authorized platform administrators"
            );
        }
    }

    private void verifyIndividualWalletAccess(Long ownerUserId, Authentication authentication) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        if (ownerUserId == null || !ownerUserId.equals(principal.getId())) {
            throw new ReferralAccessDeniedException("Access denied: cannot access another individual user's Hirr Credits wallet");
        }
    }

    private void verifyCompanyWalletReadAccess(Long companyId, Authentication authentication) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ReferralNotFoundException("Company not found: " + companyId));
        if (Boolean.TRUE.equals(company.getDeleted())) {
            throw new ReferralAccessDeniedException("Company " + companyId + " is deactivated");
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new ReferralAccessDeniedException(
                        "Access denied: user does not belong to companyId " + companyId));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new ReferralAccessDeniedException(
                    "Access denied: company membership status is " + member.getStatus() + " for companyId " + companyId);
        }

        if (member.getRole() == null || !PERMITTED_COMPANY_WALLET_READ_ROLES.contains(member.getRole())) {
            throw new ReferralAccessDeniedException(
                    "Access denied: company role " + member.getRole() + " is not authorized to view company Hirr Credits wallet");
        }
    }

    private void verifyCompanyWalletProvisionAccess(Long companyId, Authentication authentication) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new ReferralAccessDeniedException(
                        "Access denied: user does not belong to companyId " + companyId));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE
                || member.getRole() == null
                || !PERMITTED_COMPANY_WALLET_PROVISION_ROLES.contains(member.getRole())) {
            throw new ReferralAccessDeniedException(
                    "Access denied: only active COMPANY_OWNER or COMPANY_ADMIN (or platform admin) may provision a company wallet");
        }
    }

    private void verifyWalletStatusTransitionAuthorization(
            HirrCreditAccountPositionEntity wallet,
            HirrCreditWalletStatus currentStatus,
            HirrCreditWalletStatus targetStatus,
            Authentication authentication
    ) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }

        // Allow an active COMPANY_OWNER of the owning company to suspend their own ACTIVE company wallet
        if (wallet.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                && currentStatus == HirrCreditWalletStatus.ACTIVE
                && targetStatus == HirrCreditWalletStatus.SUSPENDED) {
            CompanyMember member = companyMemberRepository
                    .findByCompanyIdAndUserId(wallet.getCompanyId(), principal.getId())
                    .orElseThrow(() -> new ReferralAccessDeniedException(
                            "Access denied: user does not belong to companyId " + wallet.getCompanyId()));
            if (member.getStatus() == CompanyMemberStatus.ACTIVE && member.getRole() == CompanyRole.COMPANY_OWNER) {
                return;
            }
        }

        throw new ReferralAccessDeniedException(
                "Access denied: wallet status transition from " + currentStatus + " to " + targetStatus
                        + " requires SUPER_ADMIN or ADMIN authority"
        );
    }

    private void verifyPlatformAdminAccess(Authentication authentication, String message) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.ADMIN) {
            throw new ReferralAccessDeniedException(message);
        }
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
    }

    private Long extractActorUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String extractActorRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal && principal.getRole() != null) {
            return principal.getRole().name();
        }
        return "SYSTEM";
    }

    private void recordAuditLog(
            Long entityId,
            Long companyId,
            Long actorUserId,
            String actorRole,
            String actionType,
            String previousState,
            String newState,
            String reason,
            String correlationReference
    ) {
        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType("HIRR_CREDIT_WALLET")
                .entityId(entityId != null ? entityId : 0L)
                .companyId(companyId)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .action(actionType)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .correlationId(correlationReference)
                .build();
        auditLogRepository.save(audit);
    }

    private HirrCreditWalletSummaryDto toWalletSummaryDto(
            HirrCreditAccountPositionEntity entity,
            boolean idempotentReplay
    ) {
        HirrCreditWalletStatus status = entity.getWalletStatus() != null
                ? entity.getWalletStatus()
                : HirrCreditWalletStatus.ACTIVE;
        boolean frozen = Boolean.TRUE.equals(entity.getFrozenForFraud());

        return HirrCreditWalletSummaryDto.builder()
                .walletId(entity.getId())
                .walletReference(entity.getAccountReference())
                .ownerType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .platformWalletCode(entity.getPlatformWalletCode())
                .walletStatus(status)
                .walletPurpose(entity.getWalletPurpose() != null ? entity.getWalletPurpose() : "GENERAL_CREDITS")
                .provisioningSource(entity.getProvisioningSource() != null ? entity.getProvisioningSource() : WalletProvisioningSource.ON_DEMAND)
                .provisionedByUserId(entity.getProvisionedByUserId())
                .policyReference(entity.getPolicyReference())
                .statusReason(entity.getStatusReason())
                .statusChangedAt(entity.getStatusChangedAt())
                .statusChangedByUserId(entity.getStatusChangedByUserId())
                .closedAt(entity.getClosedAt())
                .rewardUnitType(entity.getRewardUnitType() != null ? entity.getRewardUnitType() : RewardUnitType.HIRR_CREDITS)
                .availableCredits(entity.getAvailableCredits())
                .pendingCredits(entity.getPendingCredits())
                .reservedCredits(entity.getReservedCredits())
                .redeemedCredits(entity.getRedeemedCredits())
                .expiredCredits(entity.getExpiredCredits())
                .reversedCredits(entity.getReversedCredits())
                .unrecoveredRedeemedCredits(entity.getUnrecoveredRedeemedCredits())
                .recoveryRestrictionActive(Boolean.TRUE.equals(entity.getRecoveryRestrictionActive()))
                .frozenForFraud(frozen)
                .allowNegativeBalance(Boolean.TRUE.equals(entity.getAllowNegativeBalance()))
                .eligibleForCreditOperations(status.canParticipateInCreditOperations() && !frozen)
                .idempotentReplay(idempotentReplay)
                .lastTransactionReference(entity.getLastTransactionReference())
                .lastActivityAt(entity.getLastActivityAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    // =========================================================================
    // MODULE 76: CANDIDATE REWARD STATUSES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<CandidateCreditRewardDto> getMyCreditRewards(
            String statusFilter,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long userId = principal.getId();

        Pageable safePageable = pageable != null ? pageable : PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));

        List<ReferralCreditAwardRecordEntity> allUserAwards = creditAwardRepository
                .findByReferrerUserIdOrderByCreatedAtDesc(userId);

        List<ReferralCreditAwardRecordEntity> filtered = allUserAwards.stream()
                .filter(award -> matchesRewardStatusFilter(award, statusFilter))
                .toList();

        int start = (int) safePageable.getOffset();
        int end = Math.min((start + safePageable.getPageSize()), filtered.size());
        List<ReferralCreditAwardRecordEntity> pagedList = (start <= end && start < filtered.size())
                ? filtered.subList(start, end)
                : Collections.emptyList();

        List<CandidateCreditRewardDto> dtos = pagedList.stream()
                .map(this::toCandidateCreditRewardDto)
                .toList();

        return new PageImpl<>(dtos, safePageable, filtered.size());
    }

    private boolean matchesRewardStatusFilter(ReferralCreditAwardRecordEntity award, String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter)) {
            return true;
        }
        String filter = statusFilter.trim().toUpperCase();
        return switch (filter) {
            case "PENDING", "MATURING", "AWAITING_MATURATION" -> award.getLifecycleState() == CreditRewardLifecycleState.PENDING;
            case "AVAILABLE" -> award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE;
            case "EXPIRED" -> award.getLifecycleState() == CreditRewardLifecycleState.EXPIRED;
            case "REVERSED", "CANCELLED" -> award.getLifecycleState() == CreditRewardLifecycleState.REVERSED || award.getLifecycleState() == CreditRewardLifecycleState.CANCELLED;
            case "REVIEW", "UNDER_REVIEW" -> Boolean.TRUE.equals(award.getFraudInvestigationOpen()) || award.getLifecycleState() == CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW;
            default -> true;
        };
    }

    private CandidateCreditRewardDto toCandidateCreditRewardDto(ReferralCreditAwardRecordEntity award) {
        CreditRewardLifecycleState state = award.getLifecycleState();
        boolean underReview = Boolean.TRUE.equals(award.getFraudInvestigationOpen())
                || state == CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW;

        String displayStatusLabel;
        String statusExplanation;

        if (underReview) {
            displayStatusLabel = "Under Review";
            statusExplanation = "Reward qualification is undergoing routine verification before credits mature.";
        } else if (state == CreditRewardLifecycleState.PENDING) {
            displayStatusLabel = "Awaiting Maturation";
            String retentionDateStr = award.getRetentionEndsAt() != null
                    ? award.getRetentionEndsAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy"))
                    : "soon";
            statusExplanation = "Milestone verified. In " + (award.getRetentionDays() != null ? award.getRetentionDays() : 30)
                    + "-day retention period maturing on " + retentionDateStr + ".";
        } else if (state == CreditRewardLifecycleState.APPROVED || state == CreditRewardLifecycleState.ELIGIBLE) {
            displayStatusLabel = "Qualification Confirmed";
            statusExplanation = "Candidate milestone approved; award pending scheduled ledger posting.";
        } else if (state == CreditRewardLifecycleState.AVAILABLE) {
            displayStatusLabel = "Credits Available";
            String expiryStr = award.getExpirationAt() != null
                    ? " (valid until " + award.getExpirationAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) + ")"
                    : "";
            statusExplanation = "Credits are mature and active in your wallet for platform redemption" + expiryStr + ".";
        } else if (state == CreditRewardLifecycleState.RESERVED) {
            displayStatusLabel = "Credits Reserved";
            statusExplanation = "Credits are currently held for an in-progress platform redemption.";
        } else if (state == CreditRewardLifecycleState.REDEEMED) {
            displayStatusLabel = "Credits Redeemed";
            statusExplanation = "Credits have been fully utilized for platform benefits.";
        } else if (state == CreditRewardLifecycleState.REVERSED) {
            displayStatusLabel = "Reversed";
            statusExplanation = "Reward reversed due to milestone cancellation or qualification adjustment.";
        } else if (state == CreditRewardLifecycleState.CANCELLED) {
            displayStatusLabel = "Cancelled";
            statusExplanation = "Reward cancelled prior to maturation.";
        } else if (state == CreditRewardLifecycleState.EXPIRED) {
            displayStatusLabel = "Expired";
            statusExplanation = "Credits have expired after the configured validity window.";
        } else {
            displayStatusLabel = state != null ? state.name() : "Unknown";
            statusExplanation = "Referral reward status: " + displayStatusLabel;
        }

        String campaignName = "Referral Campaign";
        if (award.getCampaignId() != null) {
            try {
                campaignName = campaignRepository.findById(award.getCampaignId())
                        .map(ReferralCampaignEntity::getName)
                        .orElse("Campaign #" + award.getCampaignId());
            } catch (Exception ex) {
                log.debug("Unable to load campaign name for campaignId={}", award.getCampaignId());
            }
        }

        String companyName = "Partner Company";
        if (award.getCompanyId() != null) {
            try {
                companyName = companyRepository.findById(award.getCompanyId())
                        .map(Company::getName)
                        .orElse("Company #" + award.getCompanyId());
            } catch (Exception ex) {
                log.debug("Unable to load company name for companyId={}", award.getCompanyId());
            }
        }

        String jobTitle = "General Referral";
        if (award.getJobId() != null) {
            try {
                jobTitle = jobPostingRepository.findById(award.getJobId())
                        .map(JobPosting::getTitle)
                        .orElse("Position #" + award.getJobId());
            } catch (Exception ex) {
                log.debug("Unable to load job title for jobId={}", award.getJobId());
            }
        }

        String milestoneLabel = award.getQualifyingMilestone() != null ? switch (award.getQualifyingMilestone()) {
            case CANDIDATE_HIRED -> "Candidate Hired";
            case INTERVIEW_COMPLETED, FIRST_INTERVIEW_COMPLETED -> "Interview Completed";
            case INTERVIEW_SCHEDULED -> "Interview Scheduled";
            case RETENTION_PROBATION_COMPLETED -> "Retention Completed";
            default -> award.getQualifyingMilestone().name();
        } : "Referral Milestone";

        boolean availableForRedemption = state == CreditRewardLifecycleState.AVAILABLE
                && award.getAvailableCreditQuantity() != null
                && award.getAvailableCreditQuantity().compareTo(BigDecimal.ZERO) > 0;

        return CandidateCreditRewardDto.builder()
                .creditAwardReference(award.getCreditAwardReference())
                .referralSubmissionId(award.getReferralSubmissionId())
                .campaignId(award.getCampaignId())
                .campaignName(campaignName)
                .companyId(award.getCompanyId())
                .companyName(companyName)
                .jobId(award.getJobId())
                .jobTitle(jobTitle)
                .qualifyingMilestone(award.getQualifyingMilestone())
                .milestoneLabel(milestoneLabel)
                .creditQuantity(award.getCreditQuantity())
                .availableCreditQuantity(award.getAvailableCreditQuantity())
                .lifecycleState(state)
                .displayStatusLabel(displayStatusLabel)
                .statusExplanation(statusExplanation)
                .retentionDays(award.getRetentionDays())
                .retentionStartsAt(award.getRetentionStartsAt())
                .retentionEndsAt(award.getRetentionEndsAt())
                .maturedAt(award.getMaturedAt())
                .expirationAt(award.getExpirationAt())
                .createdAt(award.getCreatedAt())
                .availableForRedemption(availableForRedemption)
                .hasReferralProgress(award.getReferralSubmissionId() != null)
                .build();
    }
}

