package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.ReferralBusinessRuleDto;
import com.hyrrapp.modules.referral.dto.ReferralDomainConceptDto;
import com.hyrrapp.modules.referral.dto.ReferralPolicyBoundaryDto;
import com.hyrrapp.modules.referral.model.ReferralRuleCategory;
import com.hyrrapp.modules.referral.model.RuleEnforcementLayer;
import com.hyrrapp.modules.referral.model.RuleStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Authoritative in-memory / architectural catalogue of all 24 referral business rules,
 * 8 core domain concepts, and policy boundaries for HirrApp Module 02.
 */
@Component
public class ReferralDomainRulesCatalogue {

    public List<ReferralDomainConceptDto> getDomainConcepts() {
        List<ReferralDomainConceptDto> concepts = new ArrayList<>();

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-01")
                .name("Corporate Referral Program & Bounty Campaign")
                .description("Incentive campaigns authored by employers, scoping eligible jobs, total reward budget, participant eligibility, and expiry dates.")
                .ownership("Employer Tenant (Company / CompanyMember)")
                .keyInvariants(List.of("Strict company_id partitioning", "Campaign active date boundaries", "Bounty cap limits"))
                .referencedEntities(List.of("Company", "Job", "JobRequisition"))
                .responsibleModule("Module 03 (Campaign Model) & Module 10 (Campaign Lifecycle)")
                .deferredScope("Detailed multi-tier campaign budget scheduling deferred to Module 10")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-02")
                .name("Referral Participation & Attribution")
                .description("Represents a specific sharing or recommendation event binding a verified referrer to a prospective candidate opportunity.")
                .ownership("Referrer (HirrApp User)")
                .keyInvariants(List.of("Referrer must be active User", "Cryptographic token binding (HMAC-SHA256)", "First-touch attribution priority"))
                .referencedEntities(List.of("User", "ReferralToken", "ReferralAttribution"))
                .responsibleModule("Module 05 (Tokens) & Module 16 (Attribution Persistence)")
                .deferredScope("Token generation and persistent attribution ledger deferred to Modules 05 and 16")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-03")
                .name("Candidate & Application Reference")
                .description("References existing or newly applying candidate records without duplicating PII, resumes, or auth credentials into referral tables.")
                .ownership("Candidate (User / CandidateProfile / JobApplication)")
                .keyInvariants(List.of("Immutable reference IDs", "No redundant PII copies", "Application status synchronization"))
                .referencedEntities(List.of("User", "UserProfile", "JobApplication"))
                .responsibleModule("Module 09 (Forms) & Module 10 (Candidate Ingestion)")
                .deferredScope("Automatic candidate ingestion and dynamic forms deferred to Modules 09-10")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-04")
                .name("Referral Eligibility vs. Reward Eligibility Separation")
                .description("Fundamental architectural separation: Referral Eligibility governs pipeline entry, while Reward Eligibility governs bounty vesting and release.")
                .ownership("Referral Domain Rules Engine")
                .keyInvariants(List.of("Referral entry != Reward payable", "Anti-self-referral check", "Retention probation milestone check"))
                .referencedEntities(List.of("ReferralEligibilityStatus", "RewardEligibilityStatus"))
                .responsibleModule("Module 02 (Rules Definition) & Module 39 (Reward Policies)")
                .deferredScope("Automated multi-tier reward calculation policies deferred to Module 39")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-05")
                .name("Referral Lifecycle & State Transitions")
                .description("High-level domain states (SUBMITTED, UNDER_REVIEW, ACCEPTED, DISQUALIFIED, EXPIRED, ARCHIVED) defining entity lifecycle boundaries.")
                .ownership("Referral Lifecycle Manager")
                .keyInvariants(List.of("No direct transition to SETTLED without milestones", "Disqualification finality", "Historic state auditability"))
                .referencedEntities(List.of("ReferralStatus", "ApplicationStatus"))
                .responsibleModule("Module 02 (Domain States) & Module 31 (State Machine)")
                .deferredScope("Complete event-driven state machine and transitions deferred to Module 31")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-06")
                .name("Company Configuration vs. Platform Governance")
                .description("Clear boundary separating company-configurable parameters (e.g. bounty amount per job) from immutable platform-wide security policies.")
                .ownership("Platform SuperAdmin / Tenant Admin")
                .keyInvariants(List.of("Platform security rules cannot be overridden", "Tenant scope cannot exceed subscription quotas"))
                .referencedEntities(List.of("CompanyMember", "PlanEntitlement"))
                .responsibleModule("Module 02 (Policy Definition) & Module 04 (Entitlements)")
                .deferredScope("Subscription entitlement enforcement engine deferred to Module 04")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-07")
                .name("Reward & Financial Settlement Decoupling")
                .description("Strict architectural isolation ensuring referral domain objects never directly modify bank balances, escrow ledgers, or wallets.")
                .ownership("Financial Ledger Subsystem")
                .keyInvariants(List.of("Domain entities hold no ledger mutation authority", "Escrow reservation required before offer release", "Double-entry accounting invariant"))
                .referencedEntities(List.of("BillingAccount", "TransactionRecord", "EscrowLedger"))
                .responsibleModule("Module 46 (Financial Ledger) & Module 50 (Escrow Allocation)")
                .deferredScope("All escrow debits, ledger credits, and bank disbursements deferred to Modules 46-67")
                .build());

        concepts.add(ReferralDomainConceptDto.builder()
                .conceptId("CONCEPT-08")
                .name("Administrative Governance & Tamper-Evident Audit")
                .description("Comprehensive audit recording of all rule validations, manual dispute arbitrations, policy changes, and anti-fraud interventions.")
                .ownership("HirrApp Platform Governance")
                .keyInvariants(List.of("Immutable history logs", "Actor attribution on all changes", "Role-based administrative gating"))
                .referencedEntities(List.of("AuditLog", "ReferralAuditHistoryEntity"))
                .responsibleModule("Module 01 (Audit Foundation) & Module 73 (SuperAdmin Command Center)")
                .deferredScope("Full executive dispute command center deferred to Module 73")
                .build());

        return concepts;
    }

    public List<ReferralBusinessRuleDto> getBusinessRules() {
        List<ReferralBusinessRuleDto> rules = new ArrayList<>();

        // Category 1: Identity & Ownership
        addRule(rules, "REF-DOM-001", "Referrer Active User Invariant", ReferralRuleCategory.IDENTITY_AND_OWNERSHIP,
                "A referral must reference an existing, active HirrApp User as the referrer.",
                "Ensures legal and operational accountability for attribution and subsequent communications.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Referrer must be registered and non-suspended",
                "ERR_REFERRER_NOT_FOUND", "Module 02", List.of("IAM", "User"),
                "ReferralDomainValidationServiceTest#shouldValidateActiveReferrer", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-002", "Strict Company Tenant Context", ReferralRuleCategory.IDENTITY_AND_OWNERSHIP,
                "Referral campaigns, links, and bounty budgets must match the active company tenant context.",
                "Guarantees multi-tenant isolation and prevents cross-tenant data leaks.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Requests with mismatched company_id are rejected",
                "ERR_TENANT_MISMATCH", "Module 02", List.of("CompanyService", "SecurityContext"),
                "ReferralDomainValidationServiceTest#shouldRejectMismatchedTenantContext", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-003", "Non-Privileged Referral Knowledge", ReferralRuleCategory.IDENTITY_AND_OWNERSHIP,
                "Knowing a referral identifier or token grants no management or review privileges over the referral record.",
                "Prevents insecure direct object reference (IDOR) attacks.",
                RuleEnforcementLayer.GATEWAY_SECURITY, "Authorization is verified via active session role rather than ID knowledge",
                "ERR_UNAUTHORIZED_ACCESS", "Module 02", List.of("SpringSecurity", "RBAC"),
                "ReferralDomainControllerTest#shouldEnforceRoleBasedAccess", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-004", "Candidate Entity Reference Integrity", ReferralRuleCategory.IDENTITY_AND_OWNERSHIP,
                "A referred candidate must reference an existing User or a valid external applicant email without duplicating PII.",
                "Maintains normalized single-truth candidate profile records.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Candidate reference must resolve to a valid applicant identity",
                "ERR_INVALID_CANDIDATE_REF", "Module 02", List.of("UserProfile"),
                "ReferralDomainValidationServiceTest#shouldValidateCandidateReference", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-005", "Multi-Tenant Campaign Scoping", ReferralRuleCategory.IDENTITY_AND_OWNERSHIP,
                "Referral campaigns are isolated to the owning employer tenant and cannot cross corporate boundaries.",
                "Prevents competitors from inspecting or co-opting private company referral programs.",
                RuleEnforcementLayer.DATABASE_CONSTRAINT, "Foreign key company_id is mandatory and non-nullable",
                "ERR_CROSS_TENANT_CAMPAIGN", "Module 03", List.of("V165_1_Migration"),
                "Planned for Module 03 Schema Verification", RuleStatus.PLANNED_FUTURE_MODULE);

        // Category 2: Referral Eligibility
        addRule(rules, "REF-DOM-010", "Candidate Anti-Self-Referral Invariant", ReferralRuleCategory.REFERRAL_ELIGIBILITY,
                "A referrer cannot refer themselves for any job position or bounty opportunity.",
                "Prevents self-referral abuse and artificial candidate bounty generation.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Referrer user ID must not match candidate user ID, email, or phone",
                "ERR_SELF_REFERRAL_DISALLOWED", "Module 02", List.of("IAM"),
                "ReferralDomainValidationServiceTest#shouldRejectSelfReferral", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-011", "Job Requisition Active Status", ReferralRuleCategory.REFERRAL_ELIGIBILITY,
                "Referrals are accepted only for published and actively recruiting job requisitions.",
                "Ensures candidates are not funneled into archived, draft, or closed positions.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Job status must equal ACTIVE",
                "ERR_JOB_NOT_ACCEPTING_REFERRALS", "Module 02", List.of("JobManagementService"),
                "ReferralDomainValidationServiceTest#shouldRejectClosedJobReferral", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-012", "Campaign Active Schedule Window", ReferralRuleCategory.REFERRAL_ELIGIBILITY,
                "The parent referral campaign must be in ACTIVE status and within its configured start and end date window.",
                "Prevents attribution against terminated or unlaunched recruitment campaigns.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Current timestamp must fall within campaign active window",
                "ERR_CAMPAIGN_INACTIVE_OR_EXPIRED", "Module 02", List.of("CampaignService"),
                "ReferralDomainValidationServiceTest#shouldRejectExpiredCampaignReferral", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-013", "Eligibility and Reward Decoupling", ReferralRuleCategory.REFERRAL_ELIGIBILITY,
                "Referral pipeline admission eligibility is distinct from reward eligibility; pipeline acceptance never implies reward payable.",
                "Prevents premature financial liabilities from being assumed before employment milestones are met.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "ReferralEligibility != RewardEligibility",
                "RULE_ELIGIBILITY_REWARD_SEPARATION", "Module 02", List.of("DomainModels"),
                "ReferralDomainValidationServiceTest#shouldEnforceEligibilityDecoupling", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-014", "Referrer Standing & Suspension Check", ReferralRuleCategory.REFERRAL_ELIGIBILITY,
                "Referrers under fraud investigation, account suspension, or quota ban cannot initiate new referrals.",
                "Protects companies from bad-actor sourcers and programmatic abuse.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Referrer status must be in good standing",
                "ERR_REFERRER_SUSPENDED", "Module 02", List.of("SecurityAudit"),
                "ReferralDomainValidationServiceTest#shouldVerifyReferrerStanding", RuleStatus.ACTIVE_ENFORCED);

        // Category 3: Duplicate & Conflict Handling
        addRule(rules, "REF-DOM-020", "Existing Active Candidate Collision", ReferralRuleCategory.DUPLICATE_AND_CONFLICT,
                "If a candidate has applied directly within the cooling-off window (e.g. 90 days), subsequent referral attribution is rejected.",
                "Prevents referrers from claiming unearned bounties on candidates already in the pipeline.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Existing active application within cooling-off period blocks new referral",
                "ERR_EXISTING_ACTIVE_CANDIDATE", "Module 02", List.of("JobApplicationService"),
                "ReferralDomainValidationServiceTest#shouldDetectExistingCandidateCollision", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-021", "First-Touch Attribution Precedence", ReferralRuleCategory.DUPLICATE_AND_CONFLICT,
                "When multiple referrers recommend the same candidate for the same role, the earliest valid attributed referral token holds priority.",
                "Provides deterministic and unambiguous attribution resolution.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Earliest verified timestamp wins attribution",
                "RULE_FIRST_TOUCH_PRIORITY", "Module 16", List.of("AttributionEngine"),
                "Planned for Module 16 Attribution Persistence", RuleStatus.PLANNED_FUTURE_MODULE);

        addRule(rules, "REF-DOM-022", "Concurrent Submission Idempotency", ReferralRuleCategory.DUPLICATE_AND_CONFLICT,
                "Idempotency tokens and database uniqueness constraints prevent double-submission race conditions.",
                "Eliminates duplicate referral records from double-clicks or bot retries.",
                RuleEnforcementLayer.DATABASE_CONSTRAINT, "Unique index on (candidate_id, job_id, campaign_id)",
                "ERR_DUPLICATE_SUBMISSION", "Module 03", List.of("PostgreSQL"),
                "Planned for Module 03 Schema Verification", RuleStatus.PLANNED_FUTURE_MODULE);

        addRule(rules, "REF-DOM-023", "Scoped Requisition Attribution", ReferralRuleCategory.DUPLICATE_AND_CONFLICT,
                "Referrals are scoped strictly to the referred job requisition unless company policy explicitly permits general pool attribution.",
                "Prevents generic referrals from claiming cross-department bounties without consent.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Referral must carry explicit job_id binding",
                "RULE_SCOPED_JOB_ATTRIBUTION", "Module 02", List.of("JobService"),
                "ReferralDomainValidationServiceTest#shouldEnforceJobScopedAttribution", RuleStatus.ACTIVE_ENFORCED);

        // Category 4: Lifecycle Integrity
        addRule(rules, "REF-DOM-030", "Valid State Transition Path", ReferralRuleCategory.LIFECYCLE_INTEGRITY,
                "Referrals must follow valid lifecycle stages and cannot bypass intermediate recruitment and probation milestones.",
                "Guarantees that bounties are only paid for legitimate, verified hires who successfully clear probation.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Direct transition from SUBMITTED to REWARD_SETTLED is forbidden",
                "ERR_INVALID_STATE_TRANSITION", "Module 02", List.of("ReferralStatus"),
                "ReferralDomainValidationServiceTest#shouldRejectInvalidStateTransitions", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-031", "Attribution Creation Immutability", ReferralRuleCategory.LIFECYCLE_INTEGRITY,
                "Once accepted, a referral attribution's creation timestamp, referrer ID, and campaign ID are permanently immutable.",
                "Provides tamper-proof legal record for financial audits and dispute resolution.",
                RuleEnforcementLayer.DATABASE_CONSTRAINT, "Columns marked updatable = false in JPA mapping",
                "RULE_RECORD_IMMUTABILITY", "Module 03", List.of("JPA"),
                "Planned for Module 03 Schema Verification", RuleStatus.PLANNED_FUTURE_MODULE);

        addRule(rules, "REF-DOM-032", "Disqualification Finality", ReferralRuleCategory.LIFECYCLE_INTEGRITY,
                "Referrals disqualified due to confirmed fraud or collusion cannot be reopened without formal administrative arbitration.",
                "Prevents rogue status resets by compromised or unauthorized company accounts.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Disqualified status requires SUPER_ADMIN dispute sign-off to reverse",
                "ERR_DISQUALIFIED_FINALITY", "Module 02", List.of("PlatformGovernance"),
                "ReferralDomainValidationServiceTest#shouldEnforceDisqualificationFinality", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-033", "Attribution Lifetime Window Expiry", ReferralRuleCategory.LIFECYCLE_INTEGRITY,
                "Referral attribution expires if the candidate is not hired within the configured attribution window (e.g. 180 days).",
                "Prevents indefinite financial liability exposure for employer partners.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Attribution timestamp + window days < current date",
                "RULE_ATTRIBUTION_WINDOW_EXPIRY", "Module 11", List.of("WorkflowService"),
                "Planned for Module 11 Attribution Lifetime", RuleStatus.PLANNED_FUTURE_MODULE);

        // Category 5: Policy & Configuration Integrity
        addRule(rules, "REF-DOM-040", "Platform Security Precedence", ReferralRuleCategory.POLICY_AND_CONFIGURATION,
                "Company tenant configurations cannot override platform-level anti-fraud, rate-limiting, or anti-self-referral policies.",
                "Guarantees system-wide platform security invariants regardless of employer customization.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Platform policy checks execute prior to tenant policy evaluation",
                "ERR_PLATFORM_POLICY_OVERRIDE_FORBIDDEN", "Module 02", List.of("PolicyEngine"),
                "ReferralDomainValidationServiceTest#shouldEnforcePlatformPrecedence", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-041", "Bounty Maximum Cap Guard", ReferralRuleCategory.POLICY_AND_CONFIGURATION,
                "Company bounty amounts must not exceed platform maximum allowable thresholds without executive review.",
                "Mitigates money laundering, fraud spikes, and abnormal financial exposure.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Bounty <= PlatformMaxBountyCap",
                "ERR_BOUNTY_EXCEEDS_PLATFORM_CAP", "Module 02", List.of("BillingService"),
                "ReferralDomainValidationServiceTest#shouldValidateBountyCapLimits", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-042", "Historical Policy Version Binding", ReferralRuleCategory.POLICY_AND_CONFIGURATION,
                "A referral is evaluated under the campaign policy version active at the exact moment of token attribution.",
                "Protects referrers against retroactive rule changes that diminish earned bounty expectations.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Campaign policy_version is stamped onto attribution record",
                "RULE_HISTORICAL_POLICY_VERSIONING", "Module 02", List.of("CampaignService"),
                "ReferralDomainValidationServiceTest#shouldBindHistoricalPolicyVersion", RuleStatus.ACTIVE_ENFORCED);

        // Category 6: Reward & Financial Boundaries
        addRule(rules, "REF-DOM-050", "Domain Financial Decoupling Invariant", ReferralRuleCategory.REWARD_AND_FINANCIAL_BOUNDARIES,
                "Referral domain entities must never directly execute financial transactions, alter wallets, or debit bank balances.",
                "Enforces strict separation of concerns between talent workflows and double-entry financial ledger accounting.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Referral domain code has zero ledger write permissions",
                "RULE_FINANCIAL_DECOUPLING", "Module 02", List.of("FinancialLedgerService"),
                "ReferralDomainValidationServiceTest#shouldEnforceFinancialDecoupling", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-051", "Retention Milestone Prerequisite", ReferralRuleCategory.REWARD_AND_FINANCIAL_BOUNDARIES,
                "Bounty settlement is strictly conditioned on proof of candidate start and successful completion of retention probation.",
                "Guarantees that employers only pay for candidates who genuinely remain employed past the probationary period.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "Candidate start verified AND retention probation days satisfied",
                "ERR_RETENTION_UNSATISFIED", "Module 02", List.of("PreHireWorkflow"),
                "ReferralDomainValidationServiceTest#shouldValidateRetentionMilestonePrerequisite", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-052", "Early Resignation Bounty Forfeiture", ReferralRuleCategory.REWARD_AND_FINANCIAL_BOUNDARIES,
                "Candidate resignation or termination for cause prior to retention milestone forfeits unvested bounty tranches.",
                "Protects company budgets against short-tenure candidate churn.",
                RuleEnforcementLayer.APPLICATION_SERVICE, "If early_resigned == true, RewardEligibility becomes FORFEITED",
                "RULE_EARLY_RESIGNATION_FORFEITURE", "Module 02", List.of("WorkflowService"),
                "ReferralDomainValidationServiceTest#shouldHandleEarlyResignationForfeiture", RuleStatus.ACTIVE_ENFORCED);

        addRule(rules, "REF-DOM-053", "Valid Bounty Currency Specification", ReferralRuleCategory.REWARD_AND_FINANCIAL_BOUNDARIES,
                "Bounty amounts must specify a valid ISO-4217 currency code and non-negative decimal value.",
                "Prevents accounting corruptions and negative reward bugs.",
                RuleEnforcementLayer.ENTITY_INVARIANT, "Bounty >= 0 and currency matches ISO-4217 standard (e.g. INR, USD)",
                "ERR_INVALID_BOUNTY_CURRENCY", "Module 02", List.of("ISO4217"),
                "ReferralDomainValidationServiceTest#shouldValidateBountyCurrencyAndAmount", RuleStatus.ACTIVE_ENFORCED);

        return rules;
    }

    public List<ReferralPolicyBoundaryDto> getPolicyBoundaries() {
        List<ReferralPolicyBoundaryDto> boundaries = new ArrayList<>();

        boundaries.add(ReferralPolicyBoundaryDto.builder()
                .boundaryId("BND-01")
                .name("Platform Security vs Company Customization")
                .description("Establishes hierarchical authority between global anti-abuse invariants and tenant-specific recruitment preferences.")
                .platformAuthority("Enforces anti-self-referral, rate limiting, duplicate attribution rules, and maximum bounty caps globally.")
                .companyConfigurability("Allows employers to configure eligible jobs, base bounty amounts, custom screening questions, and internal bonus tranches.")
                .immutableInvariants(List.of("No self-referral", "No cross-tenant data leaks", "No retroactive bounty clawbacks on completed milestones"))
                .financialDecouplingPolicy("Company parameters specify desired reward values; actual fund escrow and disbursement are governed by Modules 49-67.")
                .build());

        boundaries.add(ReferralPolicyBoundaryDto.builder()
                .boundaryId("BND-02")
                .name("Eligibility vs Reward Settlement Separation")
                .description("Guarantees that candidate pipeline entry does not incur immediate financial debt or create premature payout claims.")
                .platformAuthority("Evaluates candidate referral validity and admission into the recruitment funnel.")
                .companyConfigurability("Configures retention threshold (e.g. 60, 90, or 180 days) and multi-tranche milestone splits.")
                .immutableInvariants(List.of("Referral admission != Reward payable", "Proof of start required", "Probation verification required"))
                .financialDecouplingPolicy("Referral domain produces eligibility signals; double-entry ledger in Module 46 reserves escrow and executes final settlement.")
                .build());

        return boundaries;
    }

    private void addRule(List<ReferralBusinessRuleDto> list, String id, String name, ReferralRuleCategory cat,
                         String desc, String purpose, RuleEnforcementLayer layer, String outcome,
                         String code, String module, List<String> deps, String test, RuleStatus status) {
        list.add(ReferralBusinessRuleDto.builder()
                .ruleId(id)
                .ruleName(name)
                .category(cat)
                .description(desc)
                .businessPurpose(purpose)
                .enforcementLayer(layer)
                .validationOutcome(outcome)
                .errorCode(code)
                .responsibleModule(module)
                .dependencies(deps)
                .testCoverage(test)
                .status(status)
                .build());
    }
}

