package com.hyrrapp.modules.billing.matrix;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative Canonical Feature Matrix Implementation.
 * Enforces the strict 4-tier authorization architecture:
 * 1. Identity Verification
 * 2. Role Permissions (RBAC)
 * 3. Resource Authorization (Tenant Isolation & Resource Ownership)
 * 4. Subscription Entitlements & Usage Quotas
 */
@Slf4j
@Service("featureEntitlementMatrixService")
@RequiredArgsConstructor
public class FeatureEntitlementMatrixServiceImpl implements FeatureEntitlementMatrixService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final EntitlementEvaluationService evaluationService;

    private static final Map<String, FeatureMatrixItemDto> CANONICAL_MATRIX = new ConcurrentHashMap<>();

    static {
        // =========================================================================
        // 1. CANDIDATE PERSONAL FEATURES (PlanAudience.INDIVIDUAL_USER)
        // =========================================================================
        register(FeatureMatrixItemDto.builder()
                .featureCode("BASIC_APPLICATIONS")
                .featureName("Basic Job Applications")
                .description("Submit standard job applications across public postings")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("JobApplicationController.applyToJob")
                .frontendEntryPoint("user/jobs/jobs.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PUBLIC_PROFILE")
                .featureName("Public Searchable Profile")
                .description("Discoverable profile representation visible in candidate pool")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("ProfileController.getPublicProfile")
                .frontendEntryPoint("user/view-profile/view-profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_ANALYTICS_BASIC")
                .featureName("Profile Health & Completeness Analytics")
                .description("Actionable section completion breakdown and improvement tips")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("ProfileAnalyticsController.getCandidateProfileHealth")
                .frontendEntryPoint("user/dashboard/dashboard.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_OPTIMIZATION_BASIC")
                .featureName("Basic Profile Optimization Tips")
                .description("Rule-based guidance on missing profile fields and formatting")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("ProfileController.getOptimizationRecommendations")
                .frontendEntryPoint("user/profile/profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("AI_RESUME_INSIGHTS")
                .featureName("AI Resume Keyword Insights & ATS Score")
                .description("LLM-powered resume analysis, keyword relevance scoring and ATS optimization")
                .category(EntitlementCategory.AI_AUTOMATION)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('AI_RESUME_INSIGHTS')")
                .frontendEntryPoint("user/upgrade/upgrade.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("UNLIMITED_RECRUITER_MESSAGING")
                .featureName("Direct Recruiter InMail Messaging")
                .description("Direct outreach messages to hiring recruiters without application lock")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("@RequireEntitlement('UNLIMITED_RECRUITER_MESSAGING')")
                .frontendEntryPoint("user/messages/messages.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_VIEW_INSIGHTS")
                .featureName("Who Viewed My Profile Analytics")
                .description("Detailed visitor viewer logs, hiring companies, and discovery query terms")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('PROFILE_VIEW_INSIGHTS')")
                .frontendEntryPoint("user/dashboard/dashboard.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("RESUME_PARSING")
                .featureName("Automated Resume NLP Parsing")
                .description("Automated PDF parsing and intelligent profile record pre-population")
                .category(EntitlementCategory.AI_AUTOMATION)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('RESUME_PARSING')")
                .frontendEntryPoint("user/profile/profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_ANALYTICS_ADVANCED")
                .featureName("Advanced Recruiter Interaction & Cohort Percentile Insights")
                .description("90-day recruiter search frequency, talent ranking percentiles, and market demand cohorts")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('PROFILE_ANALYTICS_ADVANCED')")
                .frontendEntryPoint("user/upgrade/upgrade.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_OPTIMIZATION_ADVANCED")
                .featureName("AI Section Rewriter & Competitive Benchmark")
                .description("Generative AI rewriting of headline, summary, and experience achievements against top candidates")
                .category(EntitlementCategory.AI_AUTOMATION)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('PROFILE_OPTIMIZATION_ADVANCED')")
                .frontendEntryPoint("user/profile/profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_INSIGHTS_EXTENDED")
                .featureName("Extended Recruiter Search Visibility & Keywords")
                .description("Exact keyword match distributions and company industry interest heatmaps")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('PROFILE_INSIGHTS_EXTENDED')")
                .frontendEntryPoint("user/upgrade/upgrade.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("CAREER_COACH")
                .featureName("Dedicated Career Coaching Consultation")
                .description("1-on-1 interview strategy and salary negotiation guidance with expert mentors")
                .category(EntitlementCategory.AI_AUTOMATION)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("@RequireEntitlement('CAREER_COACH')")
                .frontendEntryPoint("user/upgrade/upgrade.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("DIRECT_HIRING_MANAGER_INTRO")
                .featureName("Direct Hiring Manager Introductions")
                .description("Warm application routing directly into the hiring manager's review queue")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("@RequireEntitlement('DIRECT_HIRING_MANAGER_INTRO')")
                .frontendEntryPoint("user/jobs/jobs.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PRIORITY_APPLICATION")
                .featureName("Priority Applicant Placement")
                .description("Pinned highlight at top of recruiter candidate inbox for 14 days")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("@RequireEntitlement('PRIORITY_APPLICATION')")
                .frontendEntryPoint("user/jobs/jobs.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("FEATURED_PROFILE_BADGE")
                .featureName("Verified Premium Talent Badge")
                .description("Distinctive verified profile badge boosting discovery click-through rates")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("@RequireEntitlement('FEATURED_PROFILE_BADGE')")
                .frontendEntryPoint("user/view-profile/view-profile.html")
                .build());

        // =========================================================================
        // 2. COMPANY RECRUITMENT FEATURES (PlanAudience.COMPANY)
        // =========================================================================
        register(FeatureMatrixItemDto.builder()
                .featureCode("JOB_POSTINGS")
                .featureName("Active Job Postings")
                .description("Concurrent published job postings on platform job board")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .numericLimitFree(5L)
                .numericLimitPro(50L)
                .numericLimitEnterprise(-1L)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("JobPostingController.createJob")
                .frontendEntryPoint("recruiter/jobs/jobs.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("RECRUITER_SEATS")
                .featureName("Recruiter Team Member Seats")
                .description("Number of assigned recruiter & hiring team seat allocations")
                .category(EntitlementCategory.SEATS_COLLABORATION)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .numericLimitFree(1L)
                .numericLimitPro(10L)
                .numericLimitEnterprise(-1L)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("CompanySeatService.allocateSeat")
                .frontendEntryPoint("company-owner/seats/seats.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("RESUME_EXPORTS")
                .featureName("Monthly Resume Exports")
                .description("Monthly candidate profile PDF exports and download allowance")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .numericLimitFree(2L)
                .numericLimitPro(50L)
                .numericLimitEnterprise(-1L)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("RecruiterController.exportResume")
                .frontendEntryPoint("recruiter/candidate-profile/candidate-profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("CANDIDATE_SEARCH")
                .featureName("Full Candidate Database Search")
                .description("Unrestricted boolean search across active talent pool by skills and experience")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.HIRING_MANAGER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER, CompanyRole.HIRING_MANAGER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('CANDIDATE_SEARCH')")
                .frontendEntryPoint("recruiter/candidates/candidates.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("AI_MATCHING")
                .featureName("AI Candidate Match Scoring")
                .description("Semantic compatibility score matching candidate skills against requisition specs")
                .category(EntitlementCategory.AI_AUTOMATION)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.HIRING_MANAGER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER, CompanyRole.HIRING_MANAGER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('AI_MATCHING')")
                .frontendEntryPoint("recruiter/dashboard/dashboard.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("ADVANCED_ANALYTICS")
                .featureName("Recruitment Funnel & Conversion Analytics")
                .description("Hiring funnel velocity, stage conversion rates, and drop-off analysis")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('ADVANCED_ANALYTICS')")
                .frontendEntryPoint("recruiter/analytics/analytics.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("COMPANY_ANALYTICS_ADVANCED")
                .featureName("Organization-Wide Talent Pipeline Analytics")
                .description("Cross-department hiring analytics, recruiter productivity, and retention benchmarks")
                .category(EntitlementCategory.ANALYTICS_REPORTING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('COMPANY_ANALYTICS_ADVANCED')")
                .frontendEntryPoint("company-admin/analytics/analytics.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("RECRUITER_DISCOVERY_ADVANCED")
                .featureName("Predictive Talent Availability & Market Insights")
                .description("Salary benchmarking, market competition indices, and talent availability forecasting")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('RECRUITER_DISCOVERY_ADVANCED')")
                .frontendEntryPoint("recruiter/analytics/analytics.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("WORKSPACE_FEATURES_ADVANCED")
                .featureName("Collaborative Requisition Workflows")
                .description("Multi-stage candidate approval chains, custom requisition templates, and interview rounds")
                .category(EntitlementCategory.SEATS_COLLABORATION)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.HIRING_MANAGER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER, CompanyRole.HIRING_MANAGER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('WORKSPACE_FEATURES_ADVANCED')")
                .frontendEntryPoint("hiring-manager/candidates/candidates.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("BULK_MESSAGING")
                .featureName("Bulk Candidate Outreach")
                .description("Automated multi-candidate InMail campaigns with response tracking")
                .category(EntitlementCategory.CANDIDATE_SOURCING)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.RECRUITER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN, CompanyRole.RECRUITER))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('BULK_MESSAGING')")
                .frontendEntryPoint("recruiter/candidates/candidates.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("CUSTOM_BRANDING")
                .featureName("Custom Employer Branding Portal")
                .description("White-labeled career portal, branded applicant emails, and custom domain")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(false)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('CUSTOM_BRANDING')")
                .frontendEntryPoint("company-owner/branding/branding.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("ATS_INTEGRATION")
                .featureName("Bi-Directional ATS Synchronization")
                .description("Synchronize requisitions and candidates with Greenhouse, Lever, and Workday")
                .category(EntitlementCategory.PLATFORM_INTEGRATION)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('ATS_INTEGRATION')")
                .frontendEntryPoint("company-owner/integrations/integrations.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("API_ACCESS")
                .featureName("REST API & Webhooks Access")
                .description("Direct programmatic API access keys and webhook subscriptions")
                .category(EntitlementCategory.PLATFORM_INTEGRATION)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('API_ACCESS')")
                .frontendEntryPoint("company-owner/api/api.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("DEDICATED_SUPPORT")
                .featureName("Dedicated Account Manager & 1-Hour SLA")
                .description("Designated customer success representative and 24/7 priority response SLA")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.COMPANY_OWNER, Role.COMPANY_ADMIN, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN))
                .freeIncluded(false)
                .proIncluded(false)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(false)
                .resourceRequirement("ACTIVE_COMPANY_MEMBER")
                .backendEnforcementPoint("@RequireEntitlement('DEDICATED_SUPPORT')")
                .frontendEntryPoint("company-owner/support/support.html")
                .build());

        // =========================================================================
        // 3. CORE OPERATIONAL DUTIES (INDEPENDENT OF PAID PLANS)
        // =========================================================================
        register(FeatureMatrixItemDto.builder()
                .featureCode("INTERVIEW_EVALUATION")
                .featureName("Interview Scorecards & Feedback Submission")
                .description("Submit candidate interview scores, notes, and recommendation flags")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.COMPANY)
                .allowedRoles(Set.of(Role.INTERVIEWER, Role.HIRING_MANAGER, Role.RECRUITER, Role.COMPANY_ADMIN, Role.COMPANY_OWNER, Role.ADMIN, Role.SUPER_ADMIN))
                .allowedCompanyRoles(Set.of(CompanyRole.INTERVIEWER, CompanyRole.HIRING_MANAGER, CompanyRole.RECRUITER, CompanyRole.COMPANY_ADMIN, CompanyRole.COMPANY_OWNER))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("ASSIGNED_INTERVIEW")
                .backendEnforcementPoint("InterviewController.submitEvaluation")
                .frontendEntryPoint("interviewer/feedback/feedback.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PROFILE_MANAGEMENT")
                .featureName("Profile Creation & Editing")
                .description("Maintain own personal candidate profile, skills, education, and career experience")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.USER, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("OWN_PROFILE")
                .backendEnforcementPoint("ProfileController.updateProfile")
                .frontendEntryPoint("user/profile/profile.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("CONTENT_MODERATION")
                .featureName("Content & Safety Moderation")
                .description("Review flagged profiles, offensive job listings, and policy violation reports")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.MODERATOR, Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("ModerationController.reviewReport")
                .frontendEntryPoint("admin/moderation/moderation.html")
                .build());

        register(FeatureMatrixItemDto.builder()
                .featureCode("PLATFORM_GOVERNANCE")
                .featureName("System Administration & Governance")
                .description("Platform configuration, user account state management, and audit log inspection")
                .category(EntitlementCategory.CORE_RECRUITMENT)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .allowedRoles(Set.of(Role.ADMIN, Role.SUPER_ADMIN))
                .freeIncluded(true)
                .proIncluded(true)
                .premiumOrEnterpriseIncluded(true)
                .coreIndependent(true)
                .resourceRequirement("NONE")
                .backendEnforcementPoint("SuperAdminController.*")
                .frontendEntryPoint("superadmin/dashboard/index.html")
                .build());
    }

    private static void register(FeatureMatrixItemDto item) {
        CANONICAL_MATRIX.put(item.getFeatureCode(), item);
    }

    @Override
    public List<FeatureMatrixItemDto> getAllMatrixEntries() {
        return new ArrayList<>(CANONICAL_MATRIX.values());
    }

    @Override
    public Optional<FeatureMatrixItemDto> getMatrixEntry(String featureCode) {
        if (featureCode == null) return Optional.empty();
        return Optional.ofNullable(CANONICAL_MATRIX.get(featureCode.trim().toUpperCase()));
    }

    @Override
    public List<FeatureMatrixItemDto> getEntriesByAudience(PlanAudience audience) {
        if (audience == null) return getAllMatrixEntries();
        return CANONICAL_MATRIX.values().stream()
                .filter(item -> item.getAudience() == audience)
                .toList();
    }

    @Override
    public List<FeatureMatrixItemDto> getEntriesForRoleAndTier(Role role, CompanyRole companyRole, String planCode) {
        String cleanPlan = planCode != null ? planCode.toLowerCase() : "free";
        boolean isEnterprise = cleanPlan.contains("enterprise");
        boolean isPro = cleanPlan.contains("pro") || cleanPlan.contains("business") || cleanPlan.contains("premium");

        return CANONICAL_MATRIX.values().stream()
                .filter(item -> {
                    // Role check
                    boolean roleMatch = (role != null && item.getAllowedRoles() != null && item.getAllowedRoles().contains(role));
                    boolean companyRoleMatch = (companyRole != null && item.getAllowedCompanyRoles() != null && item.getAllowedCompanyRoles().contains(companyRole));
                    if (!roleMatch && !companyRoleMatch) return false;

                    // Tier check
                    if (item.isCoreIndependent()) return true;
                    if (isEnterprise) return item.isPremiumOrEnterpriseIncluded();
                    if (isPro) return item.isProIncluded() || item.isPremiumOrEnterpriseIncluded();
                    return item.isFreeIncluded();
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureAccessEvaluationDto evaluateAccess(
            User caller,
            String featureCode,
            Long companyId,
            Long resourceOwnerId,
            Long currentUsage
    ) {
        String code = featureCode != null ? featureCode.trim().toUpperCase() : "";
        FeatureMatrixItemDto spec = CANONICAL_MATRIX.get(code);

        FeatureAccessEvaluationDto.FeatureAccessEvaluationDtoBuilder builder = FeatureAccessEvaluationDto.builder()
                .featureCode(code)
                .userId(caller != null ? caller.getId() : null)
                .identity(caller != null ? caller.getEmail() : null)
                .globalRole(caller != null ? caller.getRole() : null)
                .companyId(companyId);

        // =========================================================================
        // TIER 1: IDENTITY AUTHENTICATION & STATUS
        // =========================================================================
        if (caller == null) {
            return builder
                    .identityAuthenticated(false)
                    .identityEnabled(false)
                    .overallAllowed(false)
                    .denialReason("Authentication is required to access feature: " + code)
                    .errorCode("UNAUTHORIZED")
                    .build();
        }
        builder.identityAuthenticated(true);

        if (!caller.isEnabled()) {
            return builder
                    .identityEnabled(false)
                    .overallAllowed(false)
                    .denialReason("Caller user account is inactive or disabled")
                    .errorCode("ACCOUNT_DISABLED")
                    .build();
        }
        builder.identityEnabled(true);

        // Unknown feature definition guard
        if (spec == null) {
            return builder
                    .overallAllowed(false)
                    .denialReason("Unknown or unsupported feature identifier: " + code)
                    .errorCode("FEATURE_NOT_FOUND")
                    .build();
        }

        // Platform administrators have independent global oversight
        boolean isPlatformAdmin = caller.getRole() == Role.ADMIN || caller.getRole() == Role.SUPER_ADMIN;
        if (isPlatformAdmin) {
            return builder
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .usageLimitCompliant(true)
                    .overallAllowed(true)
                    .build();
        }

        // =========================================================================
        // TIER 2: ROLE PERMISSION (RBAC)
        // =========================================================================
        CompanyMember activeMembership = null;
        if (companyId != null) {
            activeMembership = companyMemberRepository.findByCompanyIdAndUserId(companyId, caller.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElse(null);
            if (activeMembership != null) {
                builder.companyRole(activeMembership.getRole());
            }
        }

        boolean rolePermitted = false;
        // Check global role
        if (spec.getAllowedRoles() != null && spec.getAllowedRoles().contains(caller.getRole())) {
            rolePermitted = true;
        }
        // Check company-scoped role
        if (!rolePermitted && activeMembership != null && spec.getAllowedCompanyRoles() != null) {
            if (spec.getAllowedCompanyRoles().contains(activeMembership.getRole())) {
                rolePermitted = true;
            }
        }

        if (!rolePermitted) {
            log.warn("RBAC violation: User {} (Role: {}, CompanyRole: {}) is not authorized for feature {}",
                    caller.getId(), caller.getRole(), activeMembership != null ? activeMembership.getRole() : "NONE", code);
            return builder
                    .rolePermissionGranted(false)
                    .overallAllowed(false)
                    .denialReason("Insufficient role permissions to access feature '" + code + "'")
                    .errorCode("ACCESS_DENIED")
                    .build();
        }
        builder.rolePermissionGranted(true);

        // =========================================================================
        // TIER 3: RESOURCE AUTHORIZATION (Tenant Isolation & Resource Ownership)
        // =========================================================================
        // A. Company Tenant Isolation
        if (spec.getAudience() == PlanAudience.COMPANY) {
            if (companyId == null) {
                return builder
                        .resourceAuthorizationGranted(false)
                        .overallAllowed(false)
                        .denialReason("A valid company context is required for company feature: " + code)
                        .errorCode("ACCESS_DENIED")
                        .build();
            }
            if (activeMembership == null) {
                log.warn("Tenant isolation check failed: User {} is not an active member of company {}", caller.getId(), companyId);
                return builder
                        .resourceAuthorizationGranted(false)
                        .overallAllowed(false)
                        .denialReason("Access denied: You do not have active membership in the target organization")
                        .errorCode("ACCESS_DENIED")
                        .build();
            }
        }

        // B. Personal Resource Ownership Check
        if ("OWN_PROFILE".equals(spec.getResourceRequirement()) && resourceOwnerId != null) {
            if (!caller.getId().equals(resourceOwnerId)) {
                log.warn("Resource ownership violation: User {} attempted to access/modify profile of user {}",
                        caller.getId(), resourceOwnerId);
                return builder
                        .resourceAuthorizationGranted(false)
                        .overallAllowed(false)
                        .denialReason("Access denied: Personal resource ownership verification failed")
                        .errorCode("ACCESS_DENIED")
                        .build();
            }
        }
        builder.resourceAuthorizationGranted(true);

        // =========================================================================
        // TIER 4: SUBSCRIPTION ENTITLEMENTS & USAGE QUOTAS
        // =========================================================================
        // Core features independent of paid subscriptions (profile editing, basic health, interview submission)
        if (spec.isCoreIndependent()) {
            return builder
                    .subscriptionEntitlementGranted(true)
                    .usageLimitCompliant(true)
                    .overallAllowed(true)
                    .build();
        }

        // Resolve target billing account
        Long billingAccountId = null;
        if (spec.getAudience() == PlanAudience.COMPANY) {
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

        // Verify capability via evaluation service
        boolean entitled = false;
        if (billingAccountId != null) {
            entitled = evaluationService.hasCapability(billingAccountId, code);
        } else {
            // Free fallback check
            entitled = spec.isFreeIncluded();
        }

        if (!entitled) {
            log.info("Subscription entitlement denied: User {} lacks entitlement for feature {} (Account: {})",
                    caller.getId(), code, billingAccountId);
            return builder
                    .subscriptionEntitlementGranted(false)
                    .overallAllowed(false)
                    .denialReason("Access denied: Feature '" + code + "' requires a Pro or Premium subscription. Upgrade your plan to unlock.")
                    .errorCode("SUBSCRIPTION_ENTITLEMENT_REQUIRED")
                    .upgradeUrl("/app/user/upgrade/upgrade.html")
                    .build();
        }
        builder.subscriptionEntitlementGranted(true);

        // Enforce numeric usage limits if supplied
        if (currentUsage != null && billingAccountId != null) {
            long limit = evaluationService.getNumericLimit(billingAccountId, code);
            if (limit != -1L && currentUsage >= limit) {
                log.warn("Usage limit exceeded for account {} on feature {}: current={}, limit={}",
                        billingAccountId, code, currentUsage, limit);
                return builder
                        .usageLimitCompliant(false)
                        .overallAllowed(false)
                        .denialReason("Usage limit exceeded: current " + currentUsage + " has reached or exceeded configured quota " + limit)
                        .errorCode("USAGE_LIMIT_EXCEEDED")
                        .upgradeUrl("/app/user/upgrade/upgrade.html")
                        .build();
            }
        }
        builder.usageLimitCompliant(true);

        return builder
                .overallAllowed(true)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureAccessEvaluationDto evaluateAccessForCurrentPrincipal(
            String featureCode,
            Long companyId,
            Long resourceOwnerId,
            Long currentUsage
    ) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            return evaluateAccess(null, featureCode, companyId, resourceOwnerId, currentUsage);
        }

        User caller = userRepository.findByEmail(auth.getName().trim().toLowerCase()).orElse(null);
        return evaluateAccess(caller, featureCode, companyId, resourceOwnerId, currentUsage);
    }
}
