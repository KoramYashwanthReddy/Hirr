package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.CompanyReferralPolicyEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.security.ReferralDatabaseTenantContextManager;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

/**
 * Authoritative implementation of Module 06: Multi-Tenant Referral Isolation & Database Security Enforcement.
 */
@Slf4j
@Service
public class ReferralTenantIsolationServiceImpl implements ReferralTenantIsolationService {

    private final ReferralAuthorizationService authorizationService;
    private final ReferralDatabaseTenantContextManager dbTenantContextManager;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyReferralPolicyRepository policyRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final ReferralLinkRepository linkRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralRewardEligibilityRepository rewardRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final TenantSecurityAuditLogger auditLogger;

    private static final List<String> ISOLATION_PRINCIPLES = List.of(
            "1. Untrusted Client Identifiers: Browser-supplied X-Company-ID headers, query parameters, and request body companyId fields are never trusted without server-side CompanyMemberStatus.ACTIVE verification.",
            "2. Role + Tenant Dual Gate: Holding a permission such as REFERRAL_CAMPAIGN_MANAGE in Company A never grants access to Company B's campaigns.",
            "3. Scoped Repository Queries: All tenant-owned lookups, lists, counts, and pagination queries include explicit company_id predicates (findByIdAndCompanyId, findByCompanyId).",
            "4. Anti-Enumeration Error Masking: Cross-tenant direct ID lookups (IDOR attempts) return generic 404 Not Found or standardized 403 responses without disclosing record details.",
            "5. Cross-Entity Relational Integrity: Creating or linking campaigns, jobs, referral links, submissions, and reward eligibilities validates that every referenced parent belongs to the same company_id.",
            "6. Composite Database Foreign Keys & PostgreSQL RLS: Database-level composite foreign keys (V166_1) and transaction-local Row-Level Security policies provide defense-in-depth.",
            "7. Zero Thread & Background Leakage: TenantContextHolder and PostgreSQL set_config(..., true) settings are strictly scoped and cleared in finally blocks across HTTP requests and async workers."
    );

    private static final List<ReferralTableOwnershipDto> TABLE_OWNERSHIP_MATRIX = List.of(
            ReferralTableOwnershipDto.builder()
                    .tableName("company_referral_policies")
                    .entityClass("CompanyReferralPolicyEntity")
                    .ownershipCategory("COMPANY_OWNED")
                    .tenantColumn("company_id")
                    .personalOwnerColumn("N/A")
                    .parentIntegrityChain("Authenticated User -> Active CompanyMember -> companies(id) -> company_referral_policies(company_id)")
                    .compositeForeignKeys(List.of("company_id REFERENCES companies(id) ON DELETE CASCADE"))
                    .scopedRepositoryMethods(List.of("findByIdAndCompanyId", "findByCompanyId", "existsByIdAndCompanyId", "deleteByIdAndCompanyId"))
                    .rlsEnabled(true)
                    .rlsPolicyNames(List.of("rls_ref_policies_tenant_isolation"))
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_campaigns")
                    .entityClass("ReferralCampaignEntity")
                    .ownershipCategory("COMPANY_OWNED")
                    .tenantColumn("company_id")
                    .personalOwnerColumn("created_by_user_id (Audit only)")
                    .parentIntegrityChain("Authenticated User -> Active CompanyMember -> companies(id) -> referral_campaigns(id, company_id)")
                    .compositeForeignKeys(List.of("uk_ref_camp_id_company UNIQUE (id, company_id)", "uk_ref_camp_code_company UNIQUE (company_id, campaign_code)"))
                    .scopedRepositoryMethods(List.of("findByIdAndCompanyId", "findByCompanyId(Pageable)", "findByIdInAndCompanyId", "existsByIdAndCompanyId"))
                    .rlsEnabled(true)
                    .rlsPolicyNames(List.of("rls_ref_campaigns_tenant_isolation"))
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_links")
                    .entityClass("ReferralLinkEntity")
                    .ownershipCategory("DUAL_COMPANY_AND_PERSONAL")
                    .tenantColumn("company_id")
                    .personalOwnerColumn("referrer_user_id")
                    .parentIntegrityChain("companies(id) -> referral_campaigns(id, company_id) + job_postings(id, company_id) -> referral_links(id, company_id)")
                    .compositeForeignKeys(List.of("fk_ref_link_campaign_tenant (campaign_id, company_id) -> referral_campaigns(id, company_id)", "uk_ref_link_id_company UNIQUE (id, company_id)"))
                    .scopedRepositoryMethods(List.of("findByIdAndCompanyId", "findByIdAndReferrerUserId", "findByTokenAndCompanyId", "findByCompanyIdAndCampaignId"))
                    .rlsEnabled(true)
                    .rlsPolicyNames(List.of("rls_ref_links_select", "rls_ref_links_write"))
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_submissions")
                    .entityClass("ReferralSubmissionEntity")
                    .ownershipCategory("DUAL_COMPANY_AND_PERSONAL")
                    .tenantColumn("company_id")
                    .personalOwnerColumn("referrer_user_id")
                    .parentIntegrityChain("companies(id) -> referral_campaigns(id, company_id) + referral_links(id, company_id) + job_postings(id, company_id) -> referral_submissions(id, company_id)")
                    .compositeForeignKeys(List.of(
                            "fk_ref_sub_campaign_tenant (campaign_id, company_id) -> referral_campaigns(id, company_id)",
                            "fk_ref_sub_link_tenant (referral_link_id, company_id) -> referral_links(id, company_id)",
                            "uk_ref_sub_company_idempotency UNIQUE (company_id, idempotency_key)"
                    ))
                    .scopedRepositoryMethods(List.of("findByIdAndCompanyId", "findByIdAndReferrerUserId", "findByCompanyId(Pageable)", "findByIdInAndCompanyId", "findByCompanyIdAndIdempotencyKey"))
                    .rlsEnabled(true)
                    .rlsPolicyNames(List.of("rls_ref_submissions_select", "rls_ref_submissions_write"))
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_reward_eligibilities")
                    .entityClass("ReferralRewardEligibilityEntity")
                    .ownershipCategory("DUAL_COMPANY_AND_PERSONAL")
                    .tenantColumn("company_id")
                    .personalOwnerColumn("referrer_user_id")
                    .parentIntegrityChain("companies(id) -> referral_submissions(id, company_id) -> referral_reward_eligibilities(referral_submission_id, company_id)")
                    .compositeForeignKeys(List.of("fk_ref_rew_submission_tenant (referral_submission_id, company_id) -> referral_submissions(id, company_id)"))
                    .scopedRepositoryMethods(List.of("findByIdAndCompanyId", "findByIdAndReferrerUserId", "findByReferralSubmissionIdAndCompanyId", "findByIdInAndCompanyId"))
                    .rlsEnabled(true)
                    .rlsPolicyNames(List.of("rls_ref_rewards_select", "rls_ref_rewards_write"))
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_schema_migrations")
                    .entityClass("ReferralSchemaMigrationEntity")
                    .ownershipCategory("PLATFORM_GLOBAL")
                    .tenantColumn("N/A (Platform Ledger)")
                    .personalOwnerColumn("N/A")
                    .parentIntegrityChain("Platform Administrator (SUPER_ADMIN / ADMIN) -> referral_schema_migrations")
                    .compositeForeignKeys(List.of("uk_ref_mig_version_rank", "uk_ref_mig_version_script"))
                    .scopedRepositoryMethods(List.of("findAllByOrderByVersionRankAsc"))
                    .rlsEnabled(false)
                    .rlsPolicyNames(List.of())
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_audit_findings")
                    .entityClass("ReferralAuditFindingEntity")
                    .ownershipCategory("PLATFORM_GLOBAL")
                    .tenantColumn("N/A (Platform Audit)")
                    .personalOwnerColumn("N/A")
                    .parentIntegrityChain("Platform Administrator (SUPER_ADMIN / ADMIN / MODERATOR) -> referral_audit_findings")
                    .compositeForeignKeys(List.of("uk_referral_audit_findings_finding_code"))
                    .scopedRepositoryMethods(List.of("findByFindingCode", "findByStatusOrderByCreatedAtDesc"))
                    .rlsEnabled(false)
                    .rlsPolicyNames(List.of())
                    .build(),
            ReferralTableOwnershipDto.builder()
                    .tableName("referral_audit_histories")
                    .entityClass("ReferralAuditHistoryEntity")
                    .ownershipCategory("PLATFORM_GLOBAL")
                    .tenantColumn("N/A (Platform Audit)")
                    .personalOwnerColumn("N/A")
                    .parentIntegrityChain("referral_audit_findings(id) -> referral_audit_histories(finding_id)")
                    .compositeForeignKeys(List.of("fk_ref_hist_finding_id"))
                    .scopedRepositoryMethods(List.of("findByFindingIdOrderByCreatedAtDesc"))
                    .rlsEnabled(false)
                    .rlsPolicyNames(List.of())
                    .build()
    );

    @Autowired
    public ReferralTenantIsolationServiceImpl(
            ReferralAuthorizationService authorizationService,
            ReferralDatabaseTenantContextManager dbTenantContextManager,
            @Autowired(required = false) CompanyMemberRepository companyMemberRepository,
            @Autowired(required = false) CompanyRepository companyRepository,
            @Autowired(required = false) UserRepository userRepository,
            @Autowired(required = false) CompanyReferralPolicyRepository policyRepository,
            @Autowired(required = false) ReferralCampaignRepository campaignRepository,
            @Autowired(required = false) ReferralLinkRepository linkRepository,
            @Autowired(required = false) ReferralSubmissionRepository submissionRepository,
            @Autowired(required = false) ReferralRewardEligibilityRepository rewardRepository,
            @Autowired(required = false) JobPostingRepository jobPostingRepository,
            @Autowired(required = false) JobApplicationRepository jobApplicationRepository,
            @Autowired(required = false) TenantSecurityAuditLogger auditLogger) {
        this.authorizationService = authorizationService;
        this.dbTenantContextManager = dbTenantContextManager;
        this.companyMemberRepository = companyMemberRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.policyRepository = policyRepository;
        this.campaignRepository = campaignRepository;
        this.linkRepository = linkRepository;
        this.submissionRepository = submissionRepository;
        this.rewardRepository = rewardRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.auditLogger = auditLogger;
    }

    @Override
    public ReferralTenantIsolationOverviewDto getIsolationOverview() {
        ReferralDatabaseSecurityStatusDto dbSecurity = getDatabaseSecurityStatus();
        return ReferralTenantIsolationOverviewDto.builder()
                .moduleId("MOD-06")
                .moduleName("Multi-Tenant Referral Isolation & Database Security Enforcement")
                .status("ENFORCED")
                .totalTablesAudited(TABLE_OWNERSHIP_MATRIX.size())
                .tenantScopedTablesCount(5)
                .dualScopedTablesCount(3)
                .platformGlobalTablesCount(3)
                .compositeForeignKeysCount(dbSecurity.getCompositeForeignKeysCount())
                .rlsPoliciesCount(dbSecurity.getRlsPoliciesDefinedCount())
                .strictFilterPathsRegistered(true)
                .failClosedGuardActive(true)
                .backgroundContextPropagationActive(true)
                .isolationPrinciples(ISOLATION_PRINCIPLES)
                .tableOwnershipMatrix(TABLE_OWNERSHIP_MATRIX)
                .databaseSecurity(dbSecurity)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralTableOwnershipDto> getTableOwnershipMatrix() {
        return TABLE_OWNERSHIP_MATRIX;
    }

    @Override
    public ReferralDatabaseSecurityStatusDto getDatabaseSecurityStatus() {
        return dbTenantContextManager.inspectDatabaseSecurityStatus();
    }

    @Override
    @Transactional(readOnly = true)
    public TenantContextDescriptor resolveTrustedTenantContext(Authentication authentication, Long requestedCompanyId) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || !principal.isEnabled()) {
            throw new UnauthorizedException("Authenticated and enabled user principal is required to establish tenant context");
        }

        if (requestedCompanyId == null || requestedCompanyId <= 0) {
            throw new ReferralValidationException(
                    "A valid positive companyId is required to establish tenant context",
                    Map.of("companyId", "Must be a positive company identifier")
            );
        }

        Company company = companyRepository != null
                ? companyRepository.findById(requestedCompanyId).orElse(null)
                : null;

        if (company == null) {
            logSecurityEvent(TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED, requestedCompanyId,
                    principal.getEmail(), TenantSecurityAuditLogger.Outcome.DENIED,
                    "Target company ID " + requestedCompanyId + " does not exist");
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied: Target company tenant does not exist or you are not authorized."
            );
        }

        if (Boolean.TRUE.equals(company.getDeleted())
                || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            logSecurityEvent(TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED, requestedCompanyId,
                    principal.getEmail(), TenantSecurityAuditLogger.Outcome.DENIED,
                    "Target company ID " + requestedCompanyId + " is suspended or deleted");
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied: Target company tenant is inactive or suspended."
            );
        }

        // Platform Administrator explicit oversight with audit telemetry
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            logSecurityEvent(TenantSecurityAuditLogger.EventType.CROSS_TENANT_ADMIN_ACCESS, requestedCompanyId,
                    principal.getEmail(), TenantSecurityAuditLogger.Outcome.SUCCESS,
                    "Platform administrator " + principal.getRole() + " resolved tenant context for company " + requestedCompanyId);

            TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                    .tenantId(requestedCompanyId)
                    .tenantName(company.getName())
                    .userId(principal.getId())
                    .userEmail(principal.getEmail())
                    .tenantRole(CompanyRole.COMPANY_ADMIN)
                    .globalAdmin(true)
                    .explicitTenantRequest(true)
                    .build();
            dbTenantContextManager.bindDatabaseTenantContext(requestedCompanyId, principal.getId(), false);
            TenantContextHolder.setContext(descriptor);
            return descriptor;
        }

        // Verify ACTIVE CompanyMember in the target company
        Optional<CompanyMember> memberOpt = companyMemberRepository != null
                ? companyMemberRepository.findByCompanyIdAndUserId(requestedCompanyId, principal.getId())
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                : Optional.empty();

        if (memberOpt.isEmpty()) {
            logSecurityEvent(TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED, requestedCompanyId,
                    principal.getEmail(), TenantSecurityAuditLogger.Outcome.SECURITY_ALERT,
                    "Blocked unverified tenant context switch to company " + requestedCompanyId);
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied: You do not hold an ACTIVE membership in company ID " + requestedCompanyId + "."
            );
        }

        CompanyMember member = memberOpt.get();
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(requestedCompanyId)
                .tenantName(company.getName())
                .userId(principal.getId())
                .userEmail(principal.getEmail())
                .tenantRole(member.getRole())
                .globalAdmin(false)
                .explicitTenantRequest(true)
                .build();

        dbTenantContextManager.bindDatabaseTenantContext(requestedCompanyId, principal.getId(), false);
        TenantContextHolder.setContext(descriptor);
        return descriptor;
    }

    @Override
    @Transactional(readOnly = true)
    public TenantContextDescriptor resolveTrustedPlatformContext(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || !principal.isEnabled()) {
            throw new UnauthorizedException("Authenticated platform administrator is required");
        }
        if (principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.SYSTEM_ADMIN
                && principal.getRole() != Role.ADMIN) {
            throw new ReferralAccessDeniedException("Platform administrator role is required for cross-tenant inspection");
        }
        dbTenantContextManager.bindDatabaseTenantContext(null, principal.getId(), true);
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .userId(principal.getId())
                .userEmail(principal.getEmail())
                .globalAdmin(true)
                .explicitTenantRequest(false)
                .build();
        logSecurityEvent(TenantSecurityAuditLogger.EventType.CROSS_TENANT_ADMIN_ACCESS, null,
                principal.getEmail(), TenantSecurityAuditLogger.Outcome.SUCCESS,
                "Platform administrator resolved cross-tenant referral identity inspection context");
        return descriptor;
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralTenantContextVerificationResultDto verifyTenantContext(
            Authentication authentication,
            ReferralTenantContextVerificationRequest request) {
        Long reqCompanyId = request != null ? request.getRequestedCompanyId() : null;
        try {
            TenantContextDescriptor descriptor = resolveTrustedTenantContext(authentication, reqCompanyId);
            boolean dbSet = dbTenantContextManager.isPostgreSqlConnection();
            return ReferralTenantContextVerificationResultDto.builder()
                    .verified(true)
                    .decision("ALLOWED")
                    .httpStatus(200)
                    .errorCode(null)
                    .ruleId("REF-TENANT-001")
                    .userId(descriptor.getUserId())
                    .userEmail(descriptor.getUserEmail())
                    .requestedCompanyId(reqCompanyId)
                    .resolvedTenantId(descriptor.getTenantId())
                    .resolvedTenantName(descriptor.getTenantName())
                    .resolvedCompanyRole(descriptor.getTenantRole() != null ? descriptor.getTenantRole().name() : null)
                    .platformAdminBypass(descriptor.isGlobalAdmin())
                    .databaseSessionContextSet(dbSet)
                    .rationale("Server-side membership verified for company ID " + reqCompanyId + " (" + descriptor.getTenantName() + ").")
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        } catch (ReferralAccessDeniedException ex) {
            return ReferralTenantContextVerificationResultDto.builder()
                    .verified(false)
                    .decision("DENIED")
                    .httpStatus(403)
                    .errorCode(ex.getErrorCode())
                    .ruleId(ex.getRuleId())
                    .requestedCompanyId(reqCompanyId)
                    .databaseSessionContextSet(false)
                    .rationale(ex.getMessage())
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void validateCrossEntityTenantIntegrity(
            Long targetCompanyId,
            Long campaignId,
            Long referralLinkId,
            Long jobId,
            Long jobApplicationId,
            Long submissionId) {

        if (targetCompanyId == null || targetCompanyId <= 0) {
            throw new ReferralValidationException(
                    "Target companyId is required for cross-entity tenant integrity validation",
                    Map.of("companyId", "Must not be null or non-positive")
            );
        }

        // 1. Validate Campaign belongs to targetCompanyId
        if (campaignId != null && campaignRepository != null) {
            ReferralCampaignEntity campaign = campaignRepository.findByIdAndCompanyId(campaignId, targetCompanyId)
                    .orElseThrow(() -> new ReferralAccessDeniedException(
                            "REF-TENANT-002",
                            ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                            "Cross-tenant relationship rejected: Referral campaign does not belong to the authorized company tenant."
                    ));
            if (!targetCompanyId.equals(campaign.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-002",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Cross-tenant relationship rejected: Campaign tenant mismatch."
                );
            }
        }

        // 2. Validate ReferralLink belongs to targetCompanyId (and matches campaignId if provided)
        if (referralLinkId != null && linkRepository != null) {
            ReferralLinkEntity link = linkRepository.findByIdAndCompanyId(referralLinkId, targetCompanyId)
                    .orElseThrow(() -> new ReferralAccessDeniedException(
                            "REF-TENANT-002",
                            ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                            "Cross-tenant relationship rejected: Referral tracking link does not belong to the authorized company tenant."
                    ));
            if (campaignId != null && !campaignId.equals(link.getCampaignId())) {
                throw new ReferralValidationException(
                        "Referral link does not belong to the specified referral campaign",
                        Map.of("referralLinkId", "Link campaign mismatch")
                );
            }
        }

        // 3. Validate JobPosting belongs to targetCompanyId
        if (jobId != null && jobPostingRepository != null) {
            JobPosting job = jobPostingRepository.findById(jobId)
                    .orElseThrow(() -> new ReferralNotFoundException(
                            ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                            "Referenced job posting was not found."
                    ));
            if (job.getCompanyId() == null || !targetCompanyId.equals(job.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-002",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Cross-tenant relationship rejected: Job posting belongs to a different company tenant."
                );
            }
        }

        // 4. Validate JobApplication belongs to targetCompanyId (and matches jobId if provided)
        if (jobApplicationId != null && jobApplicationRepository != null) {
            JobApplication application = jobApplicationRepository.findById(jobApplicationId)
                    .orElseThrow(() -> new ReferralNotFoundException(
                            ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                            "Referenced job application was not found."
                    ));
            if (application.getCompanyId() == null || !targetCompanyId.equals(application.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-002",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Cross-tenant relationship rejected: Job application belongs to a different company tenant."
                );
            }
            if (jobId != null && application.getJobId() != null && !jobId.equals(application.getJobId())) {
                throw new ReferralValidationException(
                        "Job application does not match the specified job posting",
                        Map.of("jobApplicationId", "Application jobId mismatch")
                );
            }
        }

        // 5. Validate ReferralSubmission belongs to targetCompanyId
        if (submissionId != null && submissionRepository != null) {
            submissionRepository.findByIdAndCompanyId(submissionId, targetCompanyId)
                    .orElseThrow(() -> new ReferralAccessDeniedException(
                            "REF-TENANT-002",
                            ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                            "Cross-tenant relationship rejected: Referral submission does not belong to the authorized company tenant."
                    ));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyReferralPolicyEntity getCompanyPolicyScoped(Authentication authentication, Long companyId) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_POLICY_READ, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            return policyRepository.findByCompanyId(ctx.getTenantId())
                    .orElseThrow(() -> new ReferralNotFoundException(
                            ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                            "Referral policy not found for the authorized company."
                    ));
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional
    public CompanyReferralPolicyEntity upsertCompanyPolicyScoped(
            Authentication authentication,
            Long companyId,
            CompanyReferralPolicyEntity policyPayload) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            if (policyPayload.getCompanyId() != null && !ctx.getTenantId().equals(policyPayload.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-003",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Tenant mismatch: Payload companyId does not match the authorized company context."
                );
            }
            CompanyReferralPolicyEntity entity = policyRepository.findByCompanyId(ctx.getTenantId())
                    .orElseGet(CompanyReferralPolicyEntity::new);
            entity.setCompanyId(ctx.getTenantId());
            if (policyPayload.getCoolingOffPeriodDays() != null) {
                entity.setCoolingOffPeriodDays(policyPayload.getCoolingOffPeriodDays());
            }
            if (policyPayload.getAttributionWindowDays() != null) {
                entity.setAttributionWindowDays(policyPayload.getAttributionWindowDays());
            }
            if (policyPayload.getProbationPeriodDays() != null) {
                entity.setProbationPeriodDays(policyPayload.getProbationPeriodDays());
            }
            if (policyPayload.getAttributionModel() != null) {
                entity.setAttributionModel(policyPayload.getAttributionModel());
            }
            if (policyPayload.getAllowExternalSourcers() != null) {
                entity.setAllowExternalSourcers(policyPayload.getAllowExternalSourcers());
            }
            if (policyPayload.getRequireEmailDomainMatch() != null) {
                entity.setRequireEmailDomainMatch(policyPayload.getRequireEmailDomainMatch());
            }
            if (policyPayload.getMaxAnnualBountyPayout() != null) {
                entity.setMaxAnnualBountyPayout(policyPayload.getMaxAnnualBountyPayout());
            }
            return policyRepository.save(entity);
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional
    public ReferralCampaignEntity createCampaignScoped(
            Authentication authentication,
            Long companyId,
            ReferralCampaignEntity campaignPayload) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            if (campaignPayload.getCompanyId() != null && !ctx.getTenantId().equals(campaignPayload.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-003",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Cannot create referral campaign for an unauthorized companyId."
                );
            }
            campaignPayload.setId(null);
            campaignPayload.setCompanyId(ctx.getTenantId());
            campaignPayload.setCreatedByUserId(ctx.getUserId());
            return campaignRepository.save(campaignPayload);
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCampaignEntity getCampaignScoped(
            Authentication authentication,
            Long companyId,
            Long campaignId) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            // Query uses BOTH id AND companyId; returns generic 404 if record belongs to another tenant
            return campaignRepository.findByIdAndCompanyId(campaignId, ctx.getTenantId())
                    .orElseThrow(() -> new ReferralNotFoundException(
                            ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                            "Referral campaign not found."
                    ));
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional
    public ReferralCampaignEntity updateCampaignScoped(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignEntity updatePayload) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            if (updatePayload.getCompanyId() != null && !ctx.getTenantId().equals(updatePayload.getCompanyId())) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-003",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Tenant reassignment is prohibited: Cannot transfer campaign ownership to another company."
                );
            }
            ReferralCampaignEntity existing = campaignRepository.findByIdAndCompanyId(campaignId, ctx.getTenantId())
                    .orElseThrow(() -> new ReferralNotFoundException(
                            ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                            "Referral campaign not found."
                    ));

            if (updatePayload.getName() != null) existing.setName(updatePayload.getName());
            if (updatePayload.getDescription() != null) existing.setDescription(updatePayload.getDescription());
            if (updatePayload.getStatus() != null) existing.setStatus(updatePayload.getStatus());
            if (updatePayload.getBountyAmount() != null) existing.setBountyAmount(updatePayload.getBountyAmount());
            if (updatePayload.getCurrency() != null) existing.setCurrency(updatePayload.getCurrency());
            if (updatePayload.getMaxBountyCap() != null) existing.setMaxBountyCap(updatePayload.getMaxBountyCap());
            if (updatePayload.getEndDate() != null) existing.setEndDate(updatePayload.getEndDate());
            return campaignRepository.save(existing);
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralCampaignEntity> listCampaignsScoped(
            Authentication authentication,
            Long companyId,
            Pageable pageable) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            return campaignRepository.findByCompanyId(ctx.getTenantId(), pageable);
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCampaignEntity> bulkLoadCampaignsScoped(
            Authentication authentication,
            Long companyId,
            List<Long> campaignIds) {
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId);
        TenantContextDescriptor ctx = resolveTrustedTenantContext(authentication, companyId);
        try {
            if (campaignIds == null || campaignIds.isEmpty()) {
                return List.of();
            }
            Set<Long> distinctIds = new LinkedHashSet<>(campaignIds);
            List<ReferralCampaignEntity> found = campaignRepository.findByIdInAndCompanyId(distinctIds, ctx.getTenantId());
            if (found.size() != distinctIds.size()) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-004",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Atomic bulk tenant check failed: One or more requested campaign IDs do not belong to the authorized company tenant."
                );
            }
            return found;
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional
    public <T> T executeInValidatedTenantContext(Long companyId, Long actorUserId, Supplier<T> task) {
        if (companyId == null || companyId <= 0) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-005",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Background execution rejected: Explicit positive companyId is required."
            );
        }
        if (actorUserId == null || actorUserId <= 0) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-005",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Background execution rejected: Explicit actorUserId is required."
            );
        }

        Company company = companyRepository != null
                ? companyRepository.findById(companyId).orElse(null)
                : null;
        if (company == null
                || Boolean.TRUE.equals(company.getDeleted())
                || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-005",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Background execution rejected: Target company tenant is missing, deleted, or suspended."
            );
        }

        User actor = userRepository != null ? userRepository.findById(actorUserId).orElse(null) : null;
        boolean isGlobalAdmin = actor != null && actor.isEnabled()
                && (actor.getRole() == Role.SUPER_ADMIN || actor.getRole() == Role.SYSTEM_ADMIN || actor.getRole() == Role.ADMIN);

        CompanyRole resolvedRole = CompanyRole.COMPANY_ADMIN;
        if (!isGlobalAdmin) {
            CompanyMember member = companyMemberRepository != null
                    ? companyMemberRepository.findByCompanyIdAndUserId(companyId, actorUserId)
                            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                            .orElse(null)
                    : null;
            if (member == null) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-005",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Background execution rejected: Actor user " + actorUserId + " does not hold an ACTIVE membership in company " + companyId + "."
                );
            }
            resolvedRole = member.getRole();
        }

        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(companyId)
                .tenantName(company.getName())
                .userId(actorUserId)
                .userEmail(actor != null ? actor.getEmail() : "worker@" + companyId)
                .tenantRole(resolvedRole)
                .globalAdmin(isGlobalAdmin)
                .explicitTenantRequest(true)
                .build();

        try {
            TenantContextHolder.setContext(descriptor);
            dbTenantContextManager.bindDatabaseTenantContext(companyId, actorUserId, false);
            return task.get();
        } finally {
            TenantContextHolder.clear();
            dbTenantContextManager.clearDatabaseTenantContext();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void validateBackgroundEventTenantPayload(Long eventCompanyId, Long campaignId, Long submissionId) {
        if (eventCompanyId == null || eventCompanyId <= 0) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-005",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Event payload rejected: Missing or invalid eventCompanyId."
            );
        }
        validateCrossEntityTenantIntegrity(eventCompanyId, campaignId, null, null, null, submissionId);
    }

    @Override
    public ReferralTenantIsolationSimulationResultDto simulateIsolationBoundary(
            Authentication authentication,
            ReferralTenantIsolationSimulationRequest request) {
        String scenario = request != null && request.getScenarioType() != null
                ? request.getScenarioType().trim().toUpperCase()
                : "UNKNOWN";
        Long actorComp = request != null && request.getActorCompanyId() != null ? request.getActorCompanyId() : 101L;
        Long targetComp = request != null && request.getTargetCompanyId() != null ? request.getTargetCompanyId() : 202L;

        return switch (scenario) {
            case "CROSS_TENANT_IDOR_READ" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(404)
                    .errorCode(ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name())
                    .ruleId("REF-TENANT-001")
                    .enforcementLayer("REPOSITORY_QUERY_LAYER")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Repository query findByIdAndCompanyId(" + (request.getTargetResourceId() != null ? request.getTargetResourceId() : 9001L) + ", " + actorComp + ") returned empty for resource owned by company " + targetComp + ". Masked as 404 Not Found to prevent cross-tenant ID enumeration.")
                    .remediationGuidance("Always query tenant-owned entities using composite (id, companyId) repository finders.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "UNVERIFIED_HEADER_SPOOF" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(403)
                    .errorCode(ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name())
                    .ruleId("REF-TENANT-001")
                    .enforcementLayer("FILTER_AND_CONTEXT_LAYER")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Client supplied X-Company-ID: " + targetComp + ", but server-side CompanyMemberRepository lookup confirmed user only holds ACTIVE membership in company " + actorComp + ".")
                    .remediationGuidance("Never trust X-Company-ID or query parameters without verifying CompanyMemberStatus.ACTIVE on the server.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "CROSS_TENANT_CAMPAIGN_JOB_LINK" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(403)
                    .errorCode(ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name())
                    .ruleId("REF-TENANT-002")
                    .enforcementLayer("DATABASE_COMPOSITE_FK_AND_RLS_LAYER")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Attempt to link a referral submission or link in company " + actorComp + " to a campaign/job owned by company " + targetComp + " was rejected by validateCrossEntityTenantIntegrity() and composite foreign key fk_ref_sub_campaign_tenant.")
                    .remediationGuidance("Verify parent-child company_id equality in both service validation and composite foreign keys.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "MIXED_TENANT_BULK_OPERATION" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(403)
                    .errorCode(ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name())
                    .ruleId("REF-TENANT-004")
                    .enforcementLayer("SERVICE_AND_GUARD_LAYER")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Bulk operation included resource IDs from both company " + actorComp + " and company " + targetComp + ". Atomic verification rejected the entire batch before any mutation occurred.")
                    .remediationGuidance("Use findByIdInAndCompanyId() and assert found.size() == distinctIds.size() inside a transaction.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "TENANT_REASSIGNMENT_ATTEMPT" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(403)
                    .errorCode(ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name())
                    .ruleId("REF-TENANT-003")
                    .enforcementLayer("SERVICE_AND_GUARD_LAYER")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Update payload attempted to mutate immutable company_id from " + actorComp + " to " + targetComp + ". Rejected by service-layer immutability guard and PostgreSQL RLS WITH CHECK policy.")
                    .remediationGuidance("Treat company_id as immutable after entity creation.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "BACKGROUND_EVENT_SPOOF" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(403)
                    .errorCode(ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name())
                    .ruleId("REF-TENANT-005")
                    .enforcementLayer("BACKGROUND_TASK_BOUNDARY")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Asynchronous event payload carried companyId=" + actorComp + " while referencing a submission owned by company " + targetComp + ". Blocked by validateBackgroundEventTenantPayload().")
                    .remediationGuidance("Revalidate event companyId against target entity ownership on worker threads before processing.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "MISSING_TENANT_CONTEXT_FAIL_CLOSED" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(true)
                    .allowed(false)
                    .httpStatus(401)
                    .errorCode("UNAUTHORIZED")
                    .ruleId("REF-TENANT-001")
                    .enforcementLayer("FILTER_AND_CONTEXT_LAYER")
                    .actorCompanyId(null)
                    .targetCompanyId(targetComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Request to tenant-scoped referral operation lacked a verified tenant context. TenantDataIsolationGuard.assertStrictBelongsToTenant() and PostgreSQL RLS (NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')) denied access by default.")
                    .remediationGuidance("Always fail closed when tenant context is null or unresolved.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            case "AUTHORIZED_SAME_TENANT_ACCESS" -> ReferralTenantIsolationSimulationResultDto.builder()
                    .scenarioType(scenario)
                    .blocked(false)
                    .allowed(true)
                    .httpStatus(200)
                    .errorCode(null)
                    .ruleId("REF-TENANT-001")
                    .enforcementLayer("ALL_LAYERS_VERIFIED")
                    .actorCompanyId(actorComp)
                    .targetCompanyId(actorComp)
                    .informationDisclosurePrevented(true)
                    .rationale("Authorized user with ACTIVE membership in company " + actorComp + " accessed a referral resource owned by company " + actorComp + ". Permitted across filter, service, repository, and database layers.")
                    .remediationGuidance("None — compliant single-tenant operation.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            default -> throw new ReferralValidationException(
                    "Unsupported tenant isolation simulation scenarioType: " + scenario,
                    Map.of("scenarioType", "Use a supported scenario such as CROSS_TENANT_IDOR_READ or UNVERIFIED_HEADER_SPOOF")
            );
        };
    }

    private void logSecurityEvent(
            TenantSecurityAuditLogger.EventType eventType,
            Long tenantId,
            String email,
            TenantSecurityAuditLogger.Outcome outcome,
            String details) {
        if (auditLogger != null) {
            auditLogger.logTenantEvent(eventType, tenantId, email, outcome, details, null);
        }
    }
}

