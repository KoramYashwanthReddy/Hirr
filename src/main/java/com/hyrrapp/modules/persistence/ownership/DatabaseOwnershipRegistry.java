package com.hyrrapp.modules.persistence.ownership;

import com.hyrrapp.common.exception.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enterprise database ownership registry and write-boundary enforcement engine (Module 13).
 * Declares the single authoritative write owner for every database table in HirrApp.
 */
@Component
@Slf4j
public class DatabaseOwnershipRegistry {

    private final Map<String, TableOwnershipDescriptor> registry = new ConcurrentHashMap<>();

    public DatabaseOwnershipRegistry() {
        initializeRegistry();
    }

    private void initializeRegistry() {
        // 1. IAM Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("users")
                .entityClassName("com.hyrrapp.modules.auth.entity.User")
                .ownerDomain(DatabaseDomain.IAM)
                .targetSchema("iam")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.CRITICAL)
                .writeOwnerService("com.hyrrapp.modules.auth.service.UserService")
                .crossDomainFkPolicy("Shared identity root; all domains reference via soft userId Long")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("refresh_tokens")
                .entityClassName("com.hyrrapp.modules.auth.entity.RefreshToken")
                .ownerDomain(DatabaseDomain.IAM)
                .targetSchema("iam")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.auth.service.RefreshTokenService")
                .crossDomainFkPolicy("Internal to IAM service")
                .build());

        // 2. Company & Tenant Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("companies")
                .entityClassName("com.hyrrapp.modules.superadmin.entity.Company")
                .ownerDomain(DatabaseDomain.COMPANY_TENANT)
                .targetSchema("company")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.CRITICAL)
                .writeOwnerService("com.hyrrapp.modules.company.service.CompanyManagementService")
                .crossDomainFkPolicy("Canonical tenant root; all tenant-scoped domains reference via soft companyId Long")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("company_members")
                .entityClassName("com.hyrrapp.modules.company.entity.CompanyMember")
                .ownerDomain(DatabaseDomain.COMPANY_TENANT)
                .targetSchema("company")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.company.service.CompanyMemberService")
                .crossDomainFkPolicy("Binds user_id to company_id; tenant membership authority")
                .build());

        // 3. Job Management Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("job_postings")
                .entityClassName("com.hyrrapp.modules.superadmin.entity.JobPosting")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.company.service.CompanyJobService")
                .crossDomainFkPolicy("References company_id soft FK")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_stars")
                .entityClassName("com.hyrrapp.modules.jobs.entity.JobStar")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.jobs.repository.JobStarRepository")
                .crossDomainFkPolicy("Soft reference to user_id and job_id")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_posting_quotas")
                .entityClassName("com.hyrrapp.modules.jobs.entity.JobPostingQuota")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("user_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository")
                .crossDomainFkPolicy("Tracks individual & company posting quota consumption")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_quota_usage_ledger")
                .entityClassName("com.hyrrapp.modules.jobs.entity.JobQuotaUsageLedger")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("user_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.jobs.repository.JobQuotaUsageLedgerRepository")
                .crossDomainFkPolicy("Immutable audit ledger of quota consumption and release events")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("individual_poster_verifications")
                .entityClassName("com.hyrrapp.modules.jobs.entity.IndividualPosterVerification")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("user_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository")
                .crossDomainFkPolicy("Enforces individual job poster eligibility & verification lifecycle")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_promotions")
                .entityClassName("com.hyrrapp.modules.jobs.entity.JobPromotion")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.jobs.repository.JobPromotionRepository")
                .crossDomainFkPolicy("Tracks job promotion lifecycle and entitlements; soft references job_id, user_id, company_id")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_categories")
                .entityClassName("com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository")
                .crossDomainFkPolicy("Global hierarchical job category taxonomy; self-referencing parent_id")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("skill_aliases")
                .entityClassName("com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository")
                .crossDomainFkPolicy("References canonical skill_id in skills catalog")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("location_references")
                .entityClassName("com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.jobs.taxonomy.repository.LocationReferenceRepository")
                .crossDomainFkPolicy("Global hierarchical location reference catalog (Country, State, City)")
                .build());

        // 4. Candidate Profile Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("user_profiles")
                .entityClassName("com.hyrrapp.modules.user.entity.UserProfile")
                .ownerDomain(DatabaseDomain.CANDIDATE_PROFILE)
                .targetSchema("candidate")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.user.service.UserProfileService")
                .crossDomainFkPolicy("Soft reference to user_id")
                .build());

        // 5. Job Application Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("job_applications")
                .entityClassName("com.hyrrapp.modules.application.entity.JobApplication")
                .ownerDomain(DatabaseDomain.APPLICATION_PIPELINE)
                .targetSchema("application")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.application.service.JobApplicationService")
                .crossDomainFkPolicy("Dual owned: candidate user_id + job company reference")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("application_status_history")
                .entityClassName("com.hyrrapp.modules.application.entity.ApplicationStatusHistory")
                .ownerDomain(DatabaseDomain.APPLICATION_PIPELINE)
                .targetSchema("application")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.application.service.ApplicationPipelineService")
                .crossDomainFkPolicy("Child of job_applications")
                .build());

        // 6. Interview Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("interviews")
                .entityClassName("com.hyrrapp.modules.interview.entity.Interview")
                .ownerDomain(DatabaseDomain.INTERVIEW_CALENDAR)
                .targetSchema("interview")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.interview.service.InterviewService")
                .crossDomainFkPolicy("Soft reference to application_id")
                .build());

        // 7. Recommendation Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("candidate_job_matches")
                .entityClassName("com.hyrrapp.modules.recommendation.entity.CandidateJobMatch")
                .ownerDomain(DatabaseDomain.RECOMMENDATION)
                .targetSchema("recommendation")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.recommendation.service.RecommendationEngineService")
                .crossDomainFkPolicy("Read-model scoring derived from candidate and job profiles")
                .build());

        // 8. Billing & Entitlement Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("billing_subscription_plans")
                .entityClassName("com.hyrrapp.modules.billing.domain.model.SubscriptionPlan")
                .ownerDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                .targetSchema("billing")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.billing.service.SubscriptionPlanService")
                .crossDomainFkPolicy("System-wide pricing and feature matrix plans")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("billing_invoices")
                .entityClassName("com.hyrrapp.modules.billing.invoice.entity.InvoiceEntity")
                .ownerDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                .targetSchema("billing")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.billing.invoice.service.InvoiceService")
                .crossDomainFkPolicy("Company billing records; references company_id soft FK")
                .build());

        // 9. Governance & Audit Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("super_admin_audit_logs")
                .entityClassName("com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService")
                .crossDomainFkPolicy("Immutable append-only security logs")
                .build());

        // Extended Domain Tables (Modules 42-48)
        // Candidate Profile Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("user_documents")
                .entityClassName("com.hyrrapp.modules.candidate.entity.CandidateDocument")
                .ownerDomain(DatabaseDomain.CANDIDATE_PROFILE)
                .targetSchema("candidate")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.candidate.service.CandidateResumeService")
                .crossDomainFkPolicy("Soft reference to user_id; private candidate files")
                .build());

        // Company & Tenant Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("company_documents")
                .entityClassName("com.hyrrapp.modules.company.entity.CompanyDocument")
                .ownerDomain(DatabaseDomain.COMPANY_TENANT)
                .targetSchema("company")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.company.service.CompanyTenantService")
                .crossDomainFkPolicy("Tenant-scoped company legal and branding files")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("verification_documents")
                .entityClassName("com.hyrrapp.modules.company.entity.VerificationDocument")
                .ownerDomain(DatabaseDomain.COMPANY_TENANT)
                .targetSchema("company")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.company.service.CompanyVerificationService")
                .crossDomainFkPolicy("Company compliance and business verification records")
                .build());

        // Job Management Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("job_form_definitions")
                .entityClassName("com.hyrrapp.modules.jobs.form.entity.JobFormDefinition")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.jobs.form.service.DynamicJobFormService")
                .crossDomainFkPolicy("Dynamic application form definitions; soft FK to company_id")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("job_form_versions")
                .entityClassName("com.hyrrapp.modules.jobs.form.entity.JobFormVersion")
                .ownerDomain(DatabaseDomain.JOB_MANAGEMENT)
                .targetSchema("jobs")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.jobs.form.service.DynamicJobFormService")
                .crossDomainFkPolicy("Immutable form schema snapshots referenced by job applications")
                .build());

        // Billing & Entitlement Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("workspace_entitlements")
                .entityClassName("com.hyrrapp.modules.billing.entitlement.WorkspaceEntitlementEntity")
                .ownerDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                .targetSchema("billing")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.CRITICAL)
                .writeOwnerService("com.hyrrapp.modules.billing.entitlement.WorkspaceEntitlementService")
                .crossDomainFkPolicy("Authoritative tenant entitlement and quota state")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("billing_reconciliation_runs")
                .entityClassName("com.hyrrapp.modules.billing.reconciliation.ReconciliationRunEntity")
                .ownerDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                .targetSchema("billing")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.billing.reconciliation.BillingReconciliationService")
                .crossDomainFkPolicy("Financial audit and reconciliation records")
                .build());

        // Governance & Audit Domain
        register(TableOwnershipDescriptor.builder()
                .tableName("integration_sync_runs")
                .entityClassName("com.hyrrapp.modules.integration.sync.entity.SynchronizationRun")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(true)
                .tenantKeyColumn("company_id")
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.MEDIUM)
                .writeOwnerService("com.hyrrapp.modules.integration.sync.service.SynchronizationService")
                .crossDomainFkPolicy("External ATS and calendar sync history")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("integration_sync_checkpoints")
                .entityClassName("com.hyrrapp.modules.integration.sync.entity.SynchronizationCheckpoint")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.LOW)
                .writeOwnerService("com.hyrrapp.modules.integration.sync.service.SynchronizationService")
                .crossDomainFkPolicy("Durable sync cursors and sequence numbers")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("outbox_events")
                .entityClassName("com.hyrrapp.modules.automation.entity.OutboxEvent")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.modules.automation.service.TransactionalOutboxService")
                .crossDomainFkPolicy("Transactional outbox publication queue; system-wide reliable event relay")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("consumer_inbox")
                .entityClassName("com.hyrrapp.modules.automation.entity.ConsumerInboxEntity")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.HIGH)
                .writeOwnerService("com.hyrrapp.common.inbox.DefaultConsumerInboxService")
                .crossDomainFkPolicy("Consumer inbox deduplication and idempotency records")
                .build());

        register(TableOwnershipDescriptor.builder()
                .tableName("migration_ledger_records")
                .entityClassName("com.hyrrapp.modules.persistence.migration.entity.MigrationLedgerEntity")
                .ownerDomain(DatabaseDomain.GOVERNANCE_AUDIT)
                .targetSchema("governance")
                .primaryKeyColumn("id")
                .tenantScoped(false)
                .migrationRisk(TableOwnershipDescriptor.MigrationRisk.CRITICAL)
                .writeOwnerService("com.hyrrapp.modules.persistence.migration.MigrationRecoveryEngine")
                .crossDomainFkPolicy("Durable database migration ledger, checkpoints, and recovery state")
                .build());

        log.info("Initialized DatabaseOwnershipRegistry with {} authoritative table descriptors across {} domains",
                registry.size(), DatabaseDomain.values().length);
    }

    public void register(TableOwnershipDescriptor descriptor) {
        registry.put(descriptor.getTableName().toLowerCase(), descriptor);
    }

    public Optional<TableOwnershipDescriptor> getDescriptor(String tableName) {
        if (tableName == null) return Optional.empty();
        return Optional.ofNullable(registry.get(tableName.toLowerCase()));
    }

    public DatabaseDomain getOwnerDomain(String tableName) {
        return getDescriptor(tableName)
                .map(TableOwnershipDescriptor::getOwnerDomain)
                .orElse(null);
    }

    public boolean isWritePermitted(String tableName, DatabaseDomain callerDomain) {
        DatabaseDomain owner = getOwnerDomain(tableName);
        if (owner == null) {
            // Unregistered table defaults to permissible within monolith, logged as warning
            log.warn("[DB-OWNERSHIP] Table '{}' has no registered owner; allowing write with warning", tableName);
            return true;
        }
        return owner == callerDomain;
    }

    public void validateWriteOwnership(String tableName, DatabaseDomain callerDomain) {
        if (!isWritePermitted(tableName, callerDomain)) {
            DatabaseDomain owner = getOwnerDomain(tableName);
            String errorMsg = String.format("Cross-domain write violation: Domain '%s' attempted to modify table '%s' owned by '%s'",
                    callerDomain, tableName, owner);
            log.error("[DB-OWNERSHIP-VIOLATION] {}", errorMsg);
            throw new UnauthorizedException(errorMsg);
        }
    }

    public List<TableOwnershipDescriptor> getTablesForDomain(DatabaseDomain domain) {
        return registry.values().stream()
                .filter(desc -> desc.getOwnerDomain() == domain)
                .toList();
    }

    public Collection<TableOwnershipDescriptor> getAllDescriptors() {
        return Collections.unmodifiableCollection(registry.values());
    }
}
