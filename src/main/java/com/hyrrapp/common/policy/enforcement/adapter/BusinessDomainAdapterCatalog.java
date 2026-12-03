package com.hyrrapp.common.policy.enforcement.adapter;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Discovered bounded-context adapters aligned with actual HirrApp modules (Part O Sections 207-233).
 * Adapters start in REGISTERED/SHADOW_READY state until parity & security gates pass;
 * none claim complete application-wide migration prematurely.
 */
@Component
public class BusinessDomainAdapterCatalog {

    private static final Set<EnforcementMode> DEFAULT_MODES = Set.of(
            EnforcementMode.LEGACY_ONLY,
            EnforcementMode.LEGACY_WITH_SHADOW,
            EnforcementMode.DUAL_RESTRICTIVE,
            EnforcementMode.CANONICAL_PILOT,
            EnforcementMode.RESTRICTED
    );

    private static final Set<String> CORE_CONTEXT = Set.of("IDENTITY", "SESSION", "ROLE", "PERMISSION", "TENANT");

    public List<DomainAuthorizationAdapter> builtInAdapters() {
        return List.of(
                adapter("adapter-identity-auth", "identity-auth", "modules.auth,modules.identity", "hyrrapp-core", "1.0.0",
                        Set.of("user_account", "user_session", "mfa_device", "oauth_identity"),
                        Set.of("read", "update", "revoke_session", "manage_mfa", "suspend"),
                        Set.of("identity.account.read", "identity.session.revoke", "identity.mfa.manage"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "AUDIT_LOG"),
                        "AuthController", "/api/auth/**", "user_session", "revoke_session", "identity.session.revoke"),
                adapter("adapter-roles-permissions", "roles-permissions", "common.contract", "hyrrapp-core", "1.0.0",
                        Set.of("role_definition", "permission_definition", "role_assignment", "permission_grant"),
                        Set.of("read", "assign", "revoke", "suspend"),
                        Set.of("iam.role.assign", "iam.permission.grant", "iam.assignment.revoke"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "APPROVAL_REQUIREMENT", "AUDIT_LOG"),
                        "AccessAssignmentController", "/api/v1/access-assignments/**", "role_assignment", "assign", "iam.role.assign"),
                adapter("adapter-company-management", "company-management", "modules.company", "hyrrapp-core", "1.0.0",
                        Set.of("company", "company_member", "company_role", "organization_scope"),
                        Set.of("read", "update", "manage_members", "manage_roles"),
                        Set.of("company.profile.update", "company.member.manage", "company.role.manage"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "CompanyController", "/api/v1/company/**", "company_member", "manage_members", "company.member.manage"),
                adapter("adapter-jobs", "jobs", "modules.jobs", "hyrrapp-core", "1.0.0",
                        Set.of("job_posting", "job_moderation"),
                        Set.of("read", "create", "update", "publish", "delete", "moderate"),
                        Set.of("jobs.posting.create", "jobs.posting.update", "jobs.posting.publish", "jobs.posting.moderate"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "JobPostingController", "/api/v1/jobs/**", "job_posting", "publish", "jobs.posting.publish"),
                adapter("adapter-recruitment", "recruitment", "modules.recruitment,modules.recruiter", "hyrrapp-core", "1.0.0",
                        Set.of("requisition", "talent_pool", "hiring_team"),
                        Set.of("read", "create", "update", "assign"),
                        Set.of("recruitment.requisition.manage", "recruitment.talentpool.read"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "FIELD_MASKING", "AUDIT_LOG"),
                        "RecruitmentPipelineController", "/api/v1/recruitment/**", "requisition", "update", "recruitment.requisition.manage"),
                adapter("adapter-applications", "applications", "modules.application", "hyrrapp-core", "1.0.0",
                        Set.of("job_application", "candidate_note"),
                        Set.of("read", "create", "review", "transition_status", "withdraw"),
                        Set.of("applications.application.read", "applications.application.review", "applications.application.withdraw"),
                        CORE_CONTEXT, Set.of("FIELD_MASKING", "FIELD_OMISSION", "QUERY_RESTRICTION", "AUDIT_LOG"),
                        "JobApplicationController", "/api/applications/**", "job_application", "transition_status", "applications.application.review"),
                adapter("adapter-interviews-hiring", "interviews-hiring", "modules.interview,modules.evaluation", "hyrrapp-core", "1.0.0",
                        Set.of("interview", "interview_feedback", "hiring_decision", "job_offer"),
                        Set.of("schedule", "assign_interviewer", "submit_feedback", "decide", "manage_offer"),
                        Set.of("interviews.schedule.manage", "interviews.feedback.submit", "hiring.decision.approve"),
                        CORE_CONTEXT, Set.of("FIELD_OMISSION", "QUERY_RESTRICTION", "AUDIT_LOG"),
                        "InterviewController", "/api/interviews/**", "interview", "schedule", "interviews.schedule.manage"),
                adapter("adapter-company-verification", "company-verification", "modules.company,modules.support.verification", "hyrrapp-core", "1.0.0",
                        Set.of("verification_case", "verification_document"),
                        Set.of("read", "upload", "assign_reviewer", "approve", "reject"),
                        Set.of("verification.case.read", "verification.document.read", "verification.case.approve"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "APPROVAL_REQUIREMENT", "FIELD_MASKING", "AUDIT_LOG"),
                        "EmployerVerificationController", "/api/v1/company-verification/**", "verification_case", "approve", "verification.case.approve"),
                adapter("adapter-invitations", "invitations", "modules.company", "hyrrapp-core", "1.0.0",
                        Set.of("company_invitation"),
                        Set.of("create", "read", "accept", "revoke"),
                        Set.of("company.invitation.create", "company.invitation.revoke"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "CompanyInvitationController", "/api/company/invitations/**", "company_invitation", "create", "company.invitation.create"),
                adapter("adapter-profiles", "profiles", "modules.user", "hyrrapp-core", "1.0.0",
                        Set.of("user_profile", "candidate_profile"),
                        Set.of("read_public", "read_private", "update", "administer"),
                        Set.of("profile.private.read", "profile.self.update", "profile.admin.manage"),
                        CORE_CONTEXT, Set.of("FIELD_MASKING", "FIELD_OMISSION", "AUDIT_LOG"),
                        "ProfileController", "/api/v1/profile/**", "candidate_profile", "read_private", "profile.private.read"),
                adapter("adapter-resume-intelligence", "resume-intelligence", "modules.resumeintelligence", "hyrrapp-core", "1.0.0",
                        Set.of("resume_document", "parsed_resume"),
                        Set.of("upload", "read", "parse", "review", "enrich_profile"),
                        Set.of("resume.document.read", "resume.document.parse", "resume.review.manage"),
                        CORE_CONTEXT, Set.of("FIELD_MASKING", "EXPORT_RESTRICTION", "AUDIT_LOG"),
                        "ResumeReviewController", "/api/v1/candidates/resumes/**", "resume_document", "read", "resume.document.read"),
                adapter("adapter-enterprise-search", "enterprise-search", "modules.search", "hyrrapp-core", "1.0.0",
                        Set.of("search_index", "search_export", "saved_search"),
                        Set.of("query", "facets", "suggest", "export", "administer"),
                        Set.of("search.query.execute", "search.export.generate", "search.admin.manage"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "FIELD_MASKING", "FIELD_OMISSION", "EXPORT_RESTRICTION", "AUDIT_LOG"),
                        "GlobalSearchController", "/api/search/**", "search_index", "query", "search.query.execute"),
                adapter("adapter-enterprise-support", "enterprise-support", "modules.support", "hyrrapp-core", "1.0.0",
                        Set.of("support_ticket", "internal_note", "support_queue", "escalation_case"),
                        Set.of("read", "assign", "add_internal_note", "escalate", "resolve"),
                        Set.of("support.ticket.read", "support.internal_note.read", "support.ticket.escalate"),
                        CORE_CONTEXT, Set.of("PURPOSE_RESTRICTION", "QUERY_RESTRICTION", "FIELD_MASKING", "AUDIT_LOG"),
                        "SupportTicketController", "/api/v1/support/tickets/**", "support_ticket", "read", "support.ticket.read"),
                adapter("adapter-customer-success", "customer-success", "modules.customersuccess", "hyrrapp-core", "1.0.0",
                        Set.of("account_health", "cs_engagement"),
                        Set.of("read", "update", "administer"),
                        Set.of("customersuccess.account.read", "customersuccess.engagement.manage"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "CustomerSuccessController", "/api/v1/customer-success/**", "account_health", "read", "customersuccess.account.read"),
                adapter("adapter-knowledge-management", "knowledge-management", "modules.support,modules.search", "hyrrapp-core", "1.0.0",
                        Set.of("knowledge_article", "internal_macro"),
                        Set.of("read", "create", "update", "review", "publish"),
                        Set.of("knowledge.article.read", "knowledge.article.publish"),
                        CORE_CONTEXT, Set.of("FIELD_OMISSION", "AUDIT_LOG"),
                        "KnowledgeSearchController", "/api/v1/support/self-service-portal/articles/**", "knowledge_article", "publish", "knowledge.article.publish"),
                adapter("adapter-billing", "billing", "modules.billing", "hyrrapp-billing-service", "1.0.0",
                        Set.of("billing_account", "billing_invoice", "payment_record", "refund_request"),
                        Set.of("read", "adjust", "refund", "administer"),
                        Set.of("billing.account.read", "billing.invoice.read", "billing.refund.approve"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "APPROVAL_REQUIREMENT", "FIELD_MASKING", "AUDIT_LOG"),
                        "SuperAdminBillingController", "/api/v1/billing/**", "billing_invoice", "read", "billing.invoice.read"),
                adapter("adapter-subscriptions-entitlements", "subscriptions-entitlements", "modules.billing", "hyrrapp-billing-service", "1.0.0",
                        Set.of("subscription_plan", "company_subscription", "entitlement_quota"),
                        Set.of("read", "change_plan", "override_quota"),
                        Set.of("subscription.plan.read", "subscription.quota.override"),
                        CORE_CONTEXT, Set.of("APPROVAL_REQUIREMENT", "AUDIT_LOG"),
                        "EntitlementAdminController", "/api/v1/system-roles/billing/**", "entitlement_quota", "override_quota", "subscription.quota.override"),
                adapter("adapter-referrals", "referrals", "modules.referral", "hyrrapp-core", "1.0.0",
                        Set.of("referral_campaign", "referral_attribution", "referral_bounty"),
                        Set.of("create", "read", "review", "approve_bounty"),
                        Set.of("referral.attribution.read", "referral.bounty.approve"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "APPROVAL_REQUIREMENT", "AUDIT_LOG"),
                        "SuperAdminReferralCommandCenterController", "/api/v1/referrals/**", "referral_bounty", "approve_bounty", "referral.bounty.approve"),
                adapter("adapter-credits", "credits", "modules.billing,modules.referral", "hyrrapp-core", "1.0.0",
                        Set.of("credit_wallet", "credit_ledger"),
                        Set.of("read_balance", "redeem", "adjust", "recover"),
                        Set.of("credits.wallet.read", "credits.wallet.redeem", "credits.ledger.adjust"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "APPROVAL_REQUIREMENT", "AUDIT_LOG"),
                        "CreditCustomerController", "/api/v1/credits/**", "credit_wallet", "redeem", "credits.wallet.redeem"),
                adapter("adapter-notifications", "notifications", "modules.notification", "hyrrapp-notification-service", "1.0.0",
                        Set.of("notification", "notification_preference", "broadcast"),
                        Set.of("read", "update_preference", "dispatch"),
                        Set.of("notification.inbox.read", "notification.broadcast.dispatch"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "NotificationController", "/api/notifications/**", "notification", "dispatch", "notification.broadcast.dispatch"),
                adapter("adapter-messaging", "messaging", "modules.messaging,modules.websocket", "hyrrapp-core", "1.0.0",
                        Set.of("conversation", "message", "message_attachment"),
                        Set.of("read", "send", "moderate", "download_attachment"),
                        Set.of("messaging.conversation.read", "messaging.message.send"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "FIELD_OMISSION", "AUDIT_LOG"),
                        "WebSocketAuthInterceptor", "/ws/**", "conversation", "send", "messaging.message.send"),
                adapter("adapter-api-keys", "api-keys", "modules.integration.apikey", "hyrrapp-core", "1.0.0",
                        Set.of("api_key"),
                        Set.of("create", "read", "update_scopes", "revoke"),
                        Set.of("integration.apikey.create", "integration.apikey.revoke"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "FIELD_OMISSION", "AUDIT_LOG"),
                        "PlatformApiKeyController", "/api/v1/integrations/api-keys/**", "api_key", "create", "integration.apikey.create"),
                adapter("adapter-integrations", "integrations", "modules.integration", "hyrrapp-core", "1.0.0",
                        Set.of("integration_connection", "integration_credential"),
                        Set.of("configure", "read", "rotate_credential", "execute"),
                        Set.of("integration.connection.configure", "integration.credential.rotate"),
                        CORE_CONTEXT, Set.of("STEP_UP_AUTH", "FIELD_OMISSION", "AUDIT_LOG"),
                        "IntegrationCredentialVaultController", "/api/v1/integrations/**", "integration_credential", "rotate_credential", "integration.credential.rotate"),
                adapter("adapter-webhooks", "webhooks", "modules.webhook", "hyrrapp-notification-service", "1.0.0",
                        Set.of("webhook_endpoint", "webhook_delivery"),
                        Set.of("configure", "read", "deliver", "replay"),
                        Set.of("webhook.endpoint.configure", "webhook.delivery.replay"),
                        CORE_CONTEXT, Set.of("FIELD_MASKING", "QUERY_RESTRICTION", "AUDIT_LOG"),
                        "WebhookEndpointController", "/api/v1/webhooks/**", "webhook_endpoint", "configure", "webhook.endpoint.configure"),
                adapter("adapter-automation", "automation", "modules.automation", "hyrrapp-core", "1.0.0",
                        Set.of("automation_rule", "scheduled_task", "workflow_execution"),
                        Set.of("create", "modify", "execute", "emergency_halt"),
                        Set.of("automation.rule.manage", "automation.execution.run"),
                        CORE_CONTEXT, Set.of("APPROVAL_REQUIREMENT", "AUDIT_LOG"),
                        "AdminAutomationController", "/api/v1/automations/**", "automation_rule", "execute", "automation.execution.run"),
                adapter("adapter-feedback-contact", "feedback-contact", "modules.support,modules.jobs", "hyrrapp-core", "1.0.0",
                        Set.of("feedback_entry", "contact_request"),
                        Set.of("read", "assign", "respond"),
                        Set.of("support.feedback.read", "support.contact.assign"),
                        CORE_CONTEXT, Set.of("QUERY_RESTRICTION", "AUDIT_LOG"),
                        "PublicContactController", "/api/public/contact/**", "contact_request", "read", "support.contact.assign")
        );
    }

    private DomainAuthorizationAdapter adapter(
            String id,
            String domainId,
            String owningModule,
            String owningService,
            String version,
            Set<String> resources,
            Set<String> actions,
            Set<String> permissions,
            Set<String> requiredContext,
            Set<String> supportedObligations,
            String controllerName,
            String routePattern,
            String primaryResource,
            String primaryAction,
            String primaryPermission) {
        return new DomainAuthorizationAdapter() {
            @Override public String adapterId() { return id; }
            @Override public String domainId() { return domainId; }
            @Override public String owningModule() { return owningModule; }
            @Override public String owningService() { return owningService; }
            @Override public String adapterVersion() { return version; }
            @Override public Set<String> supportedResourceTypes() { return resources; }
            @Override public Set<String> supportedActions() { return actions; }
            @Override public Set<String> supportedPermissions() { return permissions; }
            @Override public Set<String> requiredContextProviders() { return requiredContext; }
            @Override public Set<String> supportedObligations() { return supportedObligations; }
            @Override public Set<EnforcementMode> supportedModes() { return DEFAULT_MODES; }
            @Override public List<EnforcementPointBlueprint> enforcementPoints() {
                return List.of(
                        new EnforcementPointBlueprint(
                                "ep:" + domainId + ":http:" + primaryAction,
                                "HTTP_CONTROLLER",
                                controllerName + " (" + routePattern + ")",
                                primaryResource,
                                primaryAction,
                                primaryPermission,
                                supportedObligations.stream().sorted().toList(),
                                true,
                                false,
                                "Verified Spring Security + Adapter mapping"
                        ),
                        new EnforcementPointBlueprint(
                                "ep:" + domainId + ":service:" + primaryAction,
                                "SERVICE_LAYER",
                                owningModule + ".*Service",
                                primaryResource,
                                primaryAction,
                                primaryPermission,
                                supportedObligations.stream().sorted().toList(),
                                false,
                                false,
                                "Canonical PEP bridge registered; legacy service guard active"
                        )
                );
            }
        };
    }
}
