package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Authoritative Topic Resolver grounded in Module 03 Event Contract Registry.
 *
 * Maps canonical event types to target Kafka topics and partition keys.
 * Fails fast with UnmappedEventTopicException on unmapped event types to prevent silent misdirection.
 */
@Component
public class OutboxTopicResolver {

    private final Map<String, String> topicRegistry;

    public OutboxTopicResolver() {
        Map<String, String> map = new HashMap<>();

        // 1. Jobs & Dynamic Forms (hyrrapp-job-service)
        map.put("job.created", "hyrrapp.jobs.lifecycle.v1");
        map.put("job.published", "hyrrapp.jobs.lifecycle.v1");
        map.put("job.closed", "hyrrapp.jobs.lifecycle.v1");
        map.put("job_posting_created", "hyrrapp.jobs.lifecycle.v1");
        map.put("job_posting_published", "hyrrapp.jobs.lifecycle.v1");
        map.put("job_posting_closed", "hyrrapp.jobs.lifecycle.v1");
        map.put("job_posting_expiring_soon", "hyrrapp.jobs.lifecycle.v1");
        map.put("job_alert_matches_found", "hyrrapp.jobs.lifecycle.v1");
        map.put("job.form.version.published", "hyrrapp.jobs.forms.v1");

        // 2. Applications & Pipelines (hyrrapp-application-service)
        map.put("application.created", "hyrrapp.application.pipeline.v1");
        map.put("application_created", "hyrrapp.application.pipeline.v1");
        map.put("application.submitted", "hyrrapp.application.pipeline.v1");
        map.put("application.stage.changed", "hyrrapp.application.pipeline.v1");
        map.put("application.withdrawn", "hyrrapp.application.pipeline.v1");
        map.put("job_application.submitted", "hyrrapp.application.pipeline.v1");
        map.put("job_application.status_changed", "hyrrapp.application.pipeline.v1");
        map.put("job_application.withdrawn", "hyrrapp.application.pipeline.v1");
        map.put("application_submitted", "hyrrapp.application.pipeline.v1");
        map.put("application_status_changed", "hyrrapp.application.pipeline.v1");
        map.put("application_withdrawn", "hyrrapp.application.pipeline.v1");
        map.put("stage_changed", "hyrrapp.application.pipeline.v1");
        map.put("stage.changed", "hyrrapp.application.pipeline.v1");
        map.put("recruiter_assigned", "hyrrapp.application.pipeline.v1");

        // 3. Interviews & Feedback (hyrrapp-interview-service)
        map.put("interview.scheduled", "hyrrapp.interview.lifecycle.v1");
        map.put("interview.rescheduled", "hyrrapp.interview.lifecycle.v1");
        map.put("interview.feedback.submitted", "hyrrapp.interview.feedback.v1");
        map.put("interview_scheduled", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_rescheduled", "hyrrapp.interview.lifecycle.v1");
        map.put("scheduled", "hyrrapp.interview.lifecycle.v1");

        // 4. Company & Tenancy (hyrrapp-company-service)
        map.put("company.created", "hyrrapp.company.lifecycle.v1");
        map.put("company.verified", "hyrrapp.company.lifecycle.v1");
        map.put("company.member.invited", "hyrrapp.company.members.v1");
        map.put("company_created", "hyrrapp.company.lifecycle.v1");

        // 5. Identity & Profiles (hyrrapp-identity-service)
        map.put("auth_security_account_changed", "hyrrapp.identity.lifecycle.v1");
        map.put("auth.security.account.changed", "hyrrapp.identity.lifecycle.v1");
        map.put("user.registered", "hyrrapp.identity.lifecycle.v1");
        map.put("user.email.verified", "hyrrapp.identity.lifecycle.v1");
        map.put("user_registered", "hyrrapp.identity.lifecycle.v1");
        map.put("profile_initialization_requested", "hyrrapp.identity.lifecycle.v1");

        // 6. Billing & Entitlements (hyrrapp-billing-service)
        map.put("subscription.created", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription.activated", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription.cancelled", "hyrrapp.billing.lifecycle.v1");
        map.put("invoice.payment.succeeded", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_activated", "hyrrapp.billing.lifecycle.v1");

        // 7. Recruitment: Hiring Decisions (Module 24)
        map.put("hiring.decision.recorded", "hyrrapp.recruitment.decisions.v1");
        map.put("hiring_decision_recorded", "hyrrapp.recruitment.decisions.v1");
        map.put("hiring.decision.approved", "hyrrapp.recruitment.decisions.v1");
        map.put("hiring_decision_approved", "hyrrapp.recruitment.decisions.v1");

        // 8. Recruitment: Job Offers & Negotiation (Modules 25 & 26)
        map.put("job.offer.generated", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_generated", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.approved", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_approved", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.delivered", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_delivered", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.accepted", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_accepted", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.rejected", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_rejected", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.expired", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_expired", "hyrrapp.recruitment.offers.v1");
        map.put("job.offer.revision.requested", "hyrrapp.recruitment.offers.v1");
        map.put("job_offer_revision_requested", "hyrrapp.recruitment.offers.v1");
        map.put("offer_status_changed", "hyrrapp.recruitment.offers.v1");
        map.put("offer.status.changed", "hyrrapp.recruitment.offers.v1");

        // 9. Recruitment: Pre-Hire Verification & Confirmation (Module 27)
        map.put("pre.hire.verification.initiated", "hyrrapp.recruitment.prehire.v1");
        map.put("pre_hire_verification_initiated", "hyrrapp.recruitment.prehire.v1");
        map.put("pre.hire.evidence.submitted", "hyrrapp.recruitment.prehire.v1");
        map.put("pre_hire_evidence_submitted", "hyrrapp.recruitment.prehire.v1");
        map.put("pre.hire.verification.completed", "hyrrapp.recruitment.prehire.v1");
        map.put("pre_hire_verification_completed", "hyrrapp.recruitment.prehire.v1");
        map.put("final.hiring.confirmed", "hyrrapp.recruitment.prehire.v1");
        map.put("final_hiring_confirmed", "hyrrapp.recruitment.prehire.v1");

        // 10. Recruitment: Communication Management (Module 28)
        map.put("recruitment.communication.sent", "hyrrapp.recruitment.communications.v1");
        map.put("recruitment_communication_sent", "hyrrapp.recruitment.communications.v1");
        map.put("recruitment.communication.delivered", "hyrrapp.recruitment.communications.v1");
        map.put("recruitment_communication_delivered", "hyrrapp.recruitment.communications.v1");

        // 11. Calendar Events (Module 33 / CalendarDomain)
        map.put("calendar.event.created", "hyrrapp.calendar.sync.v1");
        map.put("calendar.event.updated", "hyrrapp.calendar.sync.v1");
        map.put("calendar.event.rescheduled", "hyrrapp.calendar.sync.v1");
        map.put("calendar.event.cancelled", "hyrrapp.calendar.sync.v1");
        map.put("calendar.event.deleted", "hyrrapp.calendar.sync.v1");
        map.put("calendar_event_created", "hyrrapp.calendar.sync.v1");
        map.put("calendar_event_updated", "hyrrapp.calendar.sync.v1");
        map.put("calendar_event_rescheduled", "hyrrapp.calendar.sync.v1");
        map.put("calendar_event_cancelled", "hyrrapp.calendar.sync.v1");
        map.put("calendar_event_deleted", "hyrrapp.calendar.sync.v1");
        map.put("calendar_participant_added", "hyrrapp.calendar.sync.v1");
        map.put("calendar_participant_removed", "hyrrapp.calendar.sync.v1");
        map.put("calendar_invitation_accepted", "hyrrapp.calendar.sync.v1");
        map.put("calendar_invitation_declined", "hyrrapp.calendar.sync.v1");
        map.put("calendar_reminder_due", "hyrrapp.calendar.sync.v1");
        map.put("calendar_followup_due", "hyrrapp.calendar.sync.v1");
        map.put("calendar_sync_failed", "hyrrapp.calendar.sync.v1");
        map.put("calendar_sync_conflict_detected", "hyrrapp.calendar.sync.v1");

        // 12. Interview Lifecycle Extra Variants
        map.put("interview_created", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_cancelled", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_completed", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_no_show", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_reminder_due", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_feedback_overdue", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_followup_required", "hyrrapp.interview.lifecycle.v1");
        map.put("interview_evaluation_submitted", "hyrrapp.interview.feedback.v1");

        // 13. Identity & Profile Extra Variants
        map.put("password_reset_requested", "hyrrapp.identity.lifecycle.v1");
        map.put("user_profile_updated", "hyrrapp.identity.lifecycle.v1");
        map.put("candidate_skills_updated", "hyrrapp.identity.lifecycle.v1");
        map.put("candidate_resume_uploaded", "hyrrapp.identity.lifecycle.v1");
        map.put("candidate_resume_version_created", "hyrrapp.identity.lifecycle.v1");
        map.put("candidate_resume_default_changed", "hyrrapp.identity.lifecycle.v1");
        map.put("candidate_resume_deleted", "hyrrapp.identity.lifecycle.v1");

        // 14. Billing Extra Variants
        map.put("subscription_renewed", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_cancelled", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_expired", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_plan_changed", "hyrrapp.billing.lifecycle.v1");
        map.put("payment_confirmed", "hyrrapp.billing.lifecycle.v1");
        map.put("payment_failed", "hyrrapp.billing.lifecycle.v1");
        map.put("refund_initiated", "hyrrapp.billing.lifecycle.v1");
        map.put("refund_completed", "hyrrapp.billing.lifecycle.v1");
        map.put("invoice_finalized", "hyrrapp.billing.lifecycle.v1");
        map.put("credit_ledger_entry_posted", "hyrrapp.billing.lifecycle.v1");
        map.put("billing_adjustment_applied", "hyrrapp.billing.lifecycle.v1");
        map.put("entitlement_changed", "hyrrapp.billing.lifecycle.v1");
        map.put("usage_threshold_reached", "hyrrapp.billing.lifecycle.v1");
        map.put("quota_limit_reached", "hyrrapp.billing.lifecycle.v1");
        map.put("enterprise_contract_published", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_exception_approved", "hyrrapp.billing.lifecycle.v1");
        map.put("subscription_exception_applied", "hyrrapp.billing.lifecycle.v1");
        map.put("company_seat_allocation_changed", "hyrrapp.billing.lifecycle.v1");
        map.put("billing_audit_event_recorded", "hyrrapp.billing.lifecycle.v1");

        // 15. Recommendation Engine & Governance
        map.put("recommendation_feedback_recorded", "hyrrapp.recommendation.lifecycle.v1");
        map.put("recommendation_dismissed", "hyrrapp.recommendation.lifecycle.v1");
        map.put("recommendation_preferences_changed", "hyrrapp.recommendation.lifecycle.v1");
        map.put("recommendation_refresh_requested", "hyrrapp.recommendation.lifecycle.v1");
        map.put("recommendation_generated", "hyrrapp.recommendation.lifecycle.v1");
        map.put("governance_finding_created", "hyrrapp.governance.findings.v1");

        // 16. Automation & Company Lifecycle
        map.put("inactivity", "hyrrapp.automation.schedule.v1");
        map.put("execution_failed", "hyrrapp.automation.schedule.v1");
        map.put("company_verification_status_changed", "hyrrapp.company.lifecycle.v1");
        map.put("company_registered", "hyrrapp.company.lifecycle.v1");
        map.put("company_profile_updated", "hyrrapp.company.lifecycle.v1");
        map.put("company_activated", "hyrrapp.company.lifecycle.v1");
        map.put("company_suspended", "hyrrapp.company.lifecycle.v1");
        map.put("company_deactivated", "hyrrapp.company.lifecycle.v1");
        map.put("company_member_joined", "hyrrapp.company.members.v1");
        map.put("company_member_removed", "hyrrapp.company.members.v1");
        map.put("company_owner_transferred", "hyrrapp.company.members.v1");

        this.topicRegistry = Collections.unmodifiableMap(map);
    }

    /**
     * Resolves the canonical Kafka destination topic for an event type.
     *
     * @param eventTypeName normalized or dot-notation event type
     * @return destination topic name
     * @throws UnmappedEventTopicException if the event has no registered destination topic
     */
    public String resolveTopic(String eventTypeName) {
        if (eventTypeName == null || eventTypeName.isBlank()) {
            throw new UnmappedEventTopicException("NULL_OR_BLANK");
        }
        String normalized = eventTypeName.trim().toLowerCase();
        String topic = topicRegistry.get(normalized);
        if (topic == null) {
            // Also test underscore variant
            topic = topicRegistry.get(normalized.replace('.', '_'));
        }
        if (topic == null) {
            throw new UnmappedEventTopicException(eventTypeName);
        }
        return topic;
    }

    /**
     * Determines the partition key for an outbox event to guarantee aggregate ordering.
     */
    public String resolvePartitionKey(OutboxEvent event) {
        if (event == null) return "unknown";
        if (event.getAggregateId() != null && event.getAggregateId() != 0L) {
            return String.valueOf(event.getAggregateId());
        }
        if (event.getTenantId() != null && !event.getTenantId().isBlank()) {
            return event.getTenantId();
        }
        return event.getEventId();
    }
}
