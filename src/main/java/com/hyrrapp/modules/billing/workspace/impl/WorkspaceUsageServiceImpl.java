package com.hyrrapp.modules.billing.workspace.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.UsageRecordDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.workspace.WorkspaceUsageService;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service("workspaceUsageService")
@RequiredArgsConstructor
public class WorkspaceUsageServiceImpl implements WorkspaceUsageService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanySeatAllocationRepository seatAllocationRepository;
    private final UsageMeteringService usageMeteringService;
    private final EntitlementEvaluationService evaluationService;
    private final FeatureEntitlementMatrixService matrixService;

    // Per-scope concurrency barrier for thread-safe quota operations
    private final ConcurrentHashMap<String, Object> quotaLocks = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public WorkspaceUsageSummaryDto getWorkspaceUsageSummary(Long companyId, UserPrincipal principal) {
        User caller = resolveCaller(principal);

        if (companyId != null) {
            return getCompanyWorkspaceUsage(companyId, caller);
        } else {
            return getCandidateWorkspaceUsage(caller);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public WorkspaceFeatureQuotaDto getFeatureQuota(String featureCode, Long companyId, UserPrincipal principal) {
        User caller = resolveCaller(principal);
        WorkspaceUsageSummaryDto summary = getWorkspaceUsageSummary(companyId, principal);
        String code = featureCode != null ? featureCode.trim().toUpperCase() : "";

        return summary.getQuotas().stream()
                .filter(q -> q.getFeatureCode().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown or unsupported workspace feature: " + featureCode));
    }

    @Override
    @Transactional
    public ConsumeWorkspaceQuotaResponse consumeQuota(String featureCode, ConsumeWorkspaceQuotaRequest request, UserPrincipal principal) {
        User caller = resolveCaller(principal);
        String code = featureCode != null ? featureCode.trim().toUpperCase() : "";
        Long companyId = request.getCompanyId();
        long quantity = request.getQuantity() != null && request.getQuantity() > 0 ? request.getQuantity() : 1L;

        String lockKey = (companyId != null ? "COMPANY:" + companyId : "USER:" + caller.getId()) + ":" + code;
        Object lock = quotaLocks.computeIfAbsent(lockKey, k -> new Object());

        synchronized (lock) {
            // 1. Authoritative 4-tier check
            FeatureAccessEvaluationDto evaluation = matrixService.evaluateAccess(
                    caller, code, companyId, caller.getId(), null
            );

            if (!evaluation.isOverallAllowed()) {
                if (!evaluation.isRolePermissionGranted() || !evaluation.isResourceAuthorizationGranted()) {
                    throw new AccessDeniedException(evaluation.getDenialReason());
                }
                if (!evaluation.isSubscriptionEntitlementGranted()) {
                    throw new FeatureNotEntitledException(code, null, evaluation.getDenialReason());
                }
            }

            // 2. Resolve quota and current usage
            WorkspaceFeatureQuotaDto quota = getFeatureQuota(code, companyId, principal);

            if (!quota.isEntitled()) {
                throw new FeatureNotEntitledException(code, null,
                        "Feature '" + code + "' is not entitled under your current plan tier.");
            }

            if (!quota.isUnlimited()) {
                long currentUsed = quota.getUsed();
                long limit = quota.getLimit();
                if (currentUsed + quantity > limit) {
                    log.warn("Workspace quota exhausted for feature {}: used={}, requested={}, limit={}",
                            code, currentUsed, quantity, limit);
                    throw new UsageLimitExceededException(
                            code,
                            (int) currentUsed,
                            (int) limit,
                            "Usage limit exceeded for " + quota.getFeatureName() + ". You have reached " + currentUsed + "/" + limit + ". Upgrade your plan to increase limits."
                    );
                }
            }

            // 3. Resolve billing account & record authoritative consumption
            Long billingAccountId = null;
            if (companyId != null) {
                billingAccountId = billingAccountRepository
                        .findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                        .map(BillingAccountEntity::getId)
                        .orElse(null);
            } else {
                billingAccountId = billingAccountRepository
                        .findByUserIdAndAccountType(caller.getId(), BillingAccountType.INDIVIDUAL)
                        .map(BillingAccountEntity::getId)
                        .orElse(null);
            }

            String metricKey = mapFeatureToMetricKey(code);
            boolean isIdempotent = false;

            if (billingAccountId != null && metricKey != null) {
                try {
                    UsageRecordDto record = usageMeteringService.recordUsageAuthoritative(
                            billingAccountId,
                            companyId,
                            caller.getId(),
                            metricKey,
                            quantity,
                            "WORKSPACE_OPERATION",
                            request.getSourceEventId() != null ? request.getSourceEventId() : UUID.randomUUID().toString(),
                            request.getIdempotencyKey(),
                            request.getResourceId()
                    );
                } catch (Exception e) {
                    // Check if duplicate idempotency key
                    if (e.getMessage() != null && e.getMessage().toLowerCase().contains("idempotency")) {
                        log.info("Idempotent quota consumption detected for key: {}", request.getIdempotencyKey());
                        isIdempotent = true;
                    } else {
                        log.warn("Failed recording usage audit log, continuing: {}", e.getMessage());
                    }
                }
            }

            long newUsed = quota.getUsed() + (isIdempotent ? 0 : quantity);
            long remaining = quota.isUnlimited() ? -1L : Math.max(0, quota.getLimit() - newUsed);

            return ConsumeWorkspaceQuotaResponse.builder()
                    .featureCode(code)
                    .quantityConsumed(quantity)
                    .newTotalUsed(newUsed)
                    .remaining(remaining)
                    .unlimited(quota.isUnlimited())
                    .success(true)
                    .idempotent(isIdempotent)
                    .consumedAt(LocalDateTime.now())
                    .message("Successfully consumed " + quantity + " units of " + quota.getFeatureName())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceFeatureQuota(String featureCode, Long companyId, UserPrincipal principal, long requiredQuantity) {
        User caller = resolveCaller(principal);
        String code = featureCode != null ? featureCode.trim().toUpperCase() : "";

        // 4-tier evaluation
        FeatureAccessEvaluationDto evaluation = matrixService.evaluateAccess(
                caller, code, companyId, caller.getId(), null
        );

        if (!evaluation.isOverallAllowed()) {
            if (!evaluation.isRolePermissionGranted() || !evaluation.isResourceAuthorizationGranted()) {
                throw new AccessDeniedException(evaluation.getDenialReason());
            }
            if (!evaluation.isSubscriptionEntitlementGranted()) {
                throw new FeatureNotEntitledException(code, null, evaluation.getDenialReason());
            }
        }

        WorkspaceFeatureQuotaDto quota = getFeatureQuota(code, companyId, principal);
        if (!quota.isEntitled()) {
            throw new FeatureNotEntitledException(code, null,
                    "Feature '" + code + "' is not entitled under your current plan tier.");
        }

        if (!quota.isUnlimited()) {
            long currentUsed = quota.getUsed();
            long limit = quota.getLimit();
            if (currentUsed + requiredQuantity > limit) {
                throw new UsageLimitExceededException(
                        code,
                        (int) currentUsed,
                        (int) limit,
                        "Usage limit exceeded for " + quota.getFeatureName() + ". Current: " + currentUsed + ", Limit: " + limit
                );
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureAccessEvaluationDto evaluateWorkspaceFeature(String featureCode, Long companyId, UserPrincipal principal) {
        User caller = resolveCaller(principal);
        return matrixService.evaluateAccess(caller, featureCode, companyId, caller.getId(), null);
    }

    // =========================================================================
    // INTERNAL SCOPE BUILDERS
    // =========================================================================

    private WorkspaceUsageSummaryDto getCompanyWorkspaceUsage(Long companyId, User caller) {
        boolean isGlobalAdmin = caller.getRole() == Role.ADMIN || caller.getRole() == Role.SYSTEM_ADMIN || caller.getRole() == Role.SUPER_ADMIN;

        // Tenant Isolation Check
        if (!isGlobalAdmin) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, caller.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> new AccessDeniedException("Access denied: You do not have active membership in the target organization"));
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        // Resolve subscription and effective plan
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        String planCode = "FREE";
        String planName = "Company Free Plan";
        LocalDateTime renewalDate = null;
        SubscriptionStatus subStatus = SubscriptionStatus.ACTIVE;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            subStatus = sub.getStatus();
            renewalDate = sub.getRenewalDate();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planCode = planOpt.get().getCode() != null ? planOpt.get().getCode().toUpperCase() : "PRO";
                planName = planOpt.get().getName();
            }
        }

        boolean isEnterprise = planCode.contains("ENTERPRISE");
        boolean isPro = isEnterprise || planCode.contains("PRO") || planCode.contains("BUSINESS");

        List<WorkspaceFeatureQuotaDto> quotas = new ArrayList<>();

        // 1. JOB_POSTINGS (Active concurrent jobs) - Optimized database-level count with entity fallback
        long activeJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
        if (activeJobs == 0L) {
            List<JobPosting> jobs = jobPostingRepository.findByCompanyId(companyId);
            if (jobs != null && !jobs.isEmpty()) {
                activeJobs = jobs.stream()
                        .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()))
                        .count();
            }
        }
        long jobLimit = isEnterprise ? -1L : (isPro ? 50L : 5L);
        quotas.add(buildQuota(
                "JOB_POSTINGS",
                "Active Job Postings",
                "Concurrent published job listings on platform",
                EntitlementCategory.CORE_RECRUITMENT,
                PlanAudience.COMPANY,
                true,
                isEnterprise,
                jobLimit,
                activeJobs,
                "jobs",
                "CONCURRENT"
        ));

        // 2. RECRUITER_SEATS (Assigned seats) - Optimized database-level count with entity fallback
        long allocatedSeats = seatAllocationRepository.countByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED);
        if (allocatedSeats == 0L) {
            List<CompanySeatAllocationEntity> allocs = seatAllocationRepository.findByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED);
            if (allocs != null && !allocs.isEmpty()) {
                allocatedSeats = allocs.size();
            }
        }
        long seatLimit = isEnterprise ? -1L : (isPro ? 10L : 1L);
        quotas.add(buildQuota(
                "RECRUITER_SEATS",
                "Recruiter Team Seats",
                "Number of assigned recruiter & hiring team seats",
                EntitlementCategory.SEATS_COLLABORATION,
                PlanAudience.COMPANY,
                true,
                isEnterprise,
                seatLimit,
                allocatedSeats,
                "seats",
                "CONCURRENT"
        ));

        // 3. RESUME_EXPORTS (Monthly exports)
        long exportLimit = isEnterprise ? -1L : (isPro ? 50L : 2L);
        // Estimate or get from usage metering
        long usedExports = 0L;
        quotas.add(buildQuota(
                "RESUME_EXPORTS",
                "Monthly Candidate Resume Exports",
                "Candidate resume downloads and profile exports",
                EntitlementCategory.CANDIDATE_SOURCING,
                PlanAudience.COMPANY,
                true,
                isEnterprise,
                exportLimit,
                usedExports,
                "exports",
                "MONTHLY"
        ));

        // 4. CANDIDATE_SEARCH
        quotas.add(buildFeatureGate(
                "CANDIDATE_SEARCH",
                "Full Candidate Database Search",
                "Boolean search across talent pool",
                EntitlementCategory.CANDIDATE_SOURCING,
                PlanAudience.COMPANY,
                isPro,
                "queries"
        ));

        // 5. AI_MATCHING
        quotas.add(buildFeatureGate(
                "AI_MATCHING",
                "AI Candidate Match Scoring",
                "Automated candidate-job fit analysis",
                EntitlementCategory.AI_AUTOMATION,
                PlanAudience.COMPANY,
                isPro,
                "matches"
        ));

        // 6. BULK_MESSAGING
        quotas.add(buildFeatureGate(
                "BULK_MESSAGING",
                "Bulk Candidate Outreach",
                "Multi-candidate outreach messaging campaigns",
                EntitlementCategory.CANDIDATE_SOURCING,
                PlanAudience.COMPANY,
                isPro,
                "messages"
        ));

        // 7. CUSTOM_BRANDING
        quotas.add(buildFeatureGate(
                "CUSTOM_BRANDING",
                "Custom Employer Branding Portal",
                "White-labeled career portal and customized branding",
                EntitlementCategory.CORE_RECRUITMENT,
                PlanAudience.COMPANY,
                isPro,
                "portal"
        ));

        // 8. ATS_INTEGRATION
        quotas.add(buildFeatureGate(
                "ATS_INTEGRATION",
                "Bi-Directional ATS Synchronization",
                "Greenhouse, Lever, and Workday sync",
                EntitlementCategory.PLATFORM_INTEGRATION,
                PlanAudience.COMPANY,
                isEnterprise,
                "connectors"
        ));

        // 9. API_ACCESS
        quotas.add(buildFeatureGate(
                "API_ACCESS",
                "REST API & Webhooks Access",
                "Programmatic API integration keys and event webhooks",
                EntitlementCategory.PLATFORM_INTEGRATION,
                PlanAudience.COMPANY,
                isEnterprise,
                "requests"
        ));

        // 10. INTERVIEW_EVALUATION (Core duty - always unblocked)
        quotas.add(buildQuota(
                "INTERVIEW_EVALUATION",
                "Interview Scorecards & Feedback",
                "Candidate interview evaluation notes and scorecards",
                EntitlementCategory.CORE_RECRUITMENT,
                PlanAudience.COMPANY,
                true,
                true,
                -1L,
                0L,
                "scorecards",
                "UNLIMITED"
        ));

        return WorkspaceUsageSummaryDto.builder()
                .scopeType("COMPANY")
                .scopeId(companyId)
                .accountName(company.getName())
                .planCode(planCode)
                .planName(planName)
                .activeSubscription(subOpt.isPresent())
                .subscriptionStatus(subStatus.name())
                .renewalDate(renewalDate)
                .quotas(quotas)
                .upgradeUrl("/app/company-owner/upgrade/upgrade.html")
                .build();
    }

    private WorkspaceUsageSummaryDto getCandidateWorkspaceUsage(User caller) {
        // Resolve candidate personal subscription
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByUserIdAndStatus(caller.getId(), SubscriptionStatus.ACTIVE);
        String planCode = "FREE";
        String planName = "Candidate Free Plan";
        LocalDateTime renewalDate = null;
        SubscriptionStatus subStatus = SubscriptionStatus.ACTIVE;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            subStatus = sub.getStatus();
            renewalDate = sub.getRenewalDate();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planCode = planOpt.get().getCode() != null ? planOpt.get().getCode().toUpperCase() : "PRO";
                planName = planOpt.get().getName();
            }
        }

        boolean isPremium = planCode.contains("PREMIUM");
        boolean isPro = isPremium || planCode.contains("PRO");

        List<WorkspaceFeatureQuotaDto> quotas = new ArrayList<>();

        // 1. BASIC_APPLICATIONS (Core independent - unlimited)
        quotas.add(buildQuota(
                "BASIC_APPLICATIONS",
                "Standard Job Applications",
                "Submit standard job applications across public postings",
                EntitlementCategory.CORE_RECRUITMENT,
                PlanAudience.INDIVIDUAL_USER,
                true,
                true,
                -1L,
                0L,
                "applications",
                "UNLIMITED"
        ));

        // 2. PUBLIC_PROFILE (Core independent - unlimited)
        quotas.add(buildQuota(
                "PUBLIC_PROFILE",
                "Public Searchable Profile",
                "Discoverable profile representation in candidate pool",
                EntitlementCategory.CORE_RECRUITMENT,
                PlanAudience.INDIVIDUAL_USER,
                true,
                true,
                -1L,
                0L,
                "profile",
                "UNLIMITED"
        ));

        // 3. AI_RESUME_INSIGHTS (Pro/Premium)
        quotas.add(buildFeatureGate(
                "AI_RESUME_INSIGHTS",
                "AI Resume Keyword Insights & ATS Score",
                "Resume keyword relevance scoring and ATS optimization",
                EntitlementCategory.AI_AUTOMATION,
                PlanAudience.INDIVIDUAL_USER,
                isPro,
                "insights"
        ));

        // 4. CAREER_COACH (Premium only)
        quotas.add(buildFeatureGate(
                "CAREER_COACH",
                "Dedicated Career Coaching Consultation",
                "1-on-1 career strategy and interview prep guidance",
                EntitlementCategory.AI_AUTOMATION,
                PlanAudience.INDIVIDUAL_USER,
                isPremium,
                "consultations"
        ));

        // 5. RESUME_PARSING
        long parseLimit = isPro ? -1L : 1L;
        quotas.add(buildQuota(
                "RESUME_PARSING",
                "Automated Resume Parsing",
                "PDF parsing and automated profile pre-population",
                EntitlementCategory.AI_AUTOMATION,
                PlanAudience.INDIVIDUAL_USER,
                true,
                isPro,
                parseLimit,
                0L,
                "parses",
                "MONTHLY"
        ));

        return WorkspaceUsageSummaryDto.builder()
                .scopeType("PERSONAL")
                .scopeId(caller.getId())
                .accountName(caller.getName() != null ? caller.getName() : caller.getEmail())
                .planCode(planCode)
                .planName(planName)
                .activeSubscription(subOpt.isPresent())
                .subscriptionStatus(subStatus.name())
                .renewalDate(renewalDate)
                .quotas(quotas)
                .upgradeUrl("/app/user/upgrade/upgrade.html")
                .build();
    }

    private WorkspaceFeatureQuotaDto buildQuota(
            String code,
            String name,
            String description,
            EntitlementCategory category,
            PlanAudience audience,
            boolean entitled,
            boolean unlimited,
            Long limit,
            Long used,
            String unit,
            String period
    ) {
        Long remaining = unlimited ? -1L : Math.max(0, limit - used);
        String status = "NORMAL";
        if (!entitled) {
            status = "NOT_ENTITLED";
        } else if (!unlimited) {
            if (used >= limit) {
                status = "EXCEEDED";
            } else if (limit > 0 && ((double) used / limit) >= 0.8) {
                status = "NEAR_LIMIT";
            }
        }

        return WorkspaceFeatureQuotaDto.builder()
                .featureCode(code)
                .featureName(name)
                .description(description)
                .category(category)
                .audience(audience)
                .entitled(entitled)
                .unlimited(unlimited)
                .limit(limit)
                .used(used)
                .remaining(remaining)
                .measurementUnit(unit)
                .period(period)
                .status(status)
                .upgradeRequired(!entitled || "EXCEEDED".equals(status))
                .upgradeUrl(audience == PlanAudience.COMPANY ? "/app/company-owner/upgrade/upgrade.html" : "/app/user/upgrade/upgrade.html")
                .build();
    }

    private WorkspaceFeatureQuotaDto buildFeatureGate(
            String code,
            String name,
            String description,
            EntitlementCategory category,
            PlanAudience audience,
            boolean entitled,
            String unit
    ) {
        return buildQuota(
                code,
                name,
                description,
                category,
                audience,
                entitled,
                entitled,
                entitled ? -1L : 0L,
                0L,
                unit,
                "FEATURE_GATE"
        );
    }

    private String mapFeatureToMetricKey(String featureCode) {
        if (featureCode == null) return null;
        return switch (featureCode.toUpperCase()) {
            case "JOB_POSTINGS" -> "job_postings";
            case "RECRUITER_SEATS" -> "recruiter_seats";
            case "RESUME_EXPORTS" -> "resume_exports";
            case "CANDIDATE_SEARCH" -> "candidate_searches";
            case "AI_MATCHING", "AI_RESUME_INSIGHTS" -> "ai_requests";
            case "API_ACCESS" -> "api_requests";
            case "RESUME_PARSING" -> "resume_parses";
            default -> featureCode.toLowerCase();
        };
    }

    private User resolveCaller(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to access workspace usage and limits");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new UnauthorizedException("Authenticated caller not found"));
    }
}
