package com.hyrrapp.modules.company.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Enterprise permission constants taxonomy for Company Verification in HirrApp (Module 22).
 */
public final class VerificationPermission {

    private VerificationPermission() {}

    // A. VERIFICATION ACCESS
    public static final String DASHBOARD_READ = "verification.dashboard.read";
    public static final String QUEUE_READ = "verification.queue.read";
    public static final String APPLICATION_READ = "verification.application.read";
    public static final String APPLICATION_READ_OWN = "verification.application.read_own_company";
    public static final String APPLICATION_CREATE = "verification.application.create";
    public static final String APPLICATION_UPDATE_OWN = "verification.application.update_own_company";
    public static final String APPLICATION_SUBMIT = "verification.application.submit";
    public static final String APPLICATION_WITHDRAW = "verification.application.withdraw";
    public static final String APPLICATION_RESUBMIT = "verification.application.resubmit";

    // B. REVIEWER OPERATIONS
    public static final String ASSIGNMENT_READ = "verification.assignment.read";
    public static final String ASSIGNMENT_ACCEPT = "verification.assignment.accept";
    public static final String ASSIGNMENT_RELEASE = "verification.assignment.release";
    public static final String REVIEW_READ = "verification.review.read";
    public static final String REVIEW_CREATE = "verification.review.create";
    public static final String REVIEW_UPDATE = "verification.review.update";
    public static final String CHECKLIST_READ = "verification.checklist.read";
    public static final String CHECKLIST_UPDATE = "verification.checklist.update";
    public static final String DOCUMENT_REVIEW = "verification.document.review";
    public static final String DECISION_RECOMMEND = "verification.decision.recommend";

    // C. DECISION OPERATIONS
    public static final String DECISION_APPROVE = "verification.decision.approve";
    public static final String DECISION_REJECT = "verification.decision.reject";
    public static final String DECISION_REQUEST_CHANGES = "verification.decision.request_changes";
    public static final String DECISION_OVERRIDE = "verification.decision.override";
    public static final String REVERIFICATION_INITIATE = "verification.reverification.initiate";

    // D. DOCUMENT OPERATIONS
    public static final String DOCUMENT_UPLOAD_OWN = "verification.document.upload_own_company";
    public static final String DOCUMENT_READ_AUTHORIZED = "verification.document.read_authorized";
    public static final String DOCUMENT_DOWNLOAD_AUTHORIZED = "verification.document.download_authorized";
    public static final String DOCUMENT_DELETE_AUTHORIZED = "verification.document.delete_authorized";
    public static final String DOCUMENT_VALIDATE = "verification.document.validate";
    public static final String DOCUMENT_MARK_EXPIRED = "verification.document.mark_expired";

    // E. ADMINISTRATIVE OPERATIONS
    public static final String ASSIGNMENT_MANAGE = "verification.assignment.manage";
    public static final String WORKFLOW_READ = "verification.workflow.read";
    public static final String WORKFLOW_MANAGE = "verification.workflow.manage";
    public static final String POLICY_READ = "verification.policy.read";
    public static final String POLICY_MANAGE = "verification.policy.manage";
    public static final String ESCALATION_MANAGE = "verification.escalation.manage";
    public static final String SLA_MANAGE = "verification.sla.manage";
    public static final String DUPLICATE_REVIEW = "verification.duplicate.review";
    public static final String CONFLICT_RESOLVE = "verification.conflict.resolve";

    // F. AUDIT AND REPORTING
    public static final String AUDIT_READ = "verification.audit.read";
    public static final String AUDIT_EXPORT = "verification.audit.export";
    public static final String REPORTS_READ = "verification.reports.read";
    public static final String REPORTS_EXPORT = "verification.reports.export";

    // G. BULK OPERATIONS
    public static final String BULK_READ = "verification.bulk.read";
    public static final String BULK_ASSIGN = "verification.bulk.assign";
    public static final String BULK_REQUEST_CHANGES = "verification.bulk.request_changes";
    public static final String BULK_APPROVE = "verification.bulk.approve";
    public static final String BULK_REJECT = "verification.bulk.reject";

    // H. SECURITY ADMINISTRATION
    public static final String PERMISSIONS_READ = "verification.permissions.read";
    public static final String PERMISSIONS_MANAGE = "verification.permissions.manage";
    public static final String SECURITY_EVENTS_READ = "verification.security_events.read";

    private static final Set<String> ALL_PERMISSIONS;

    static {
        Set<String> perms = new LinkedHashSet<>();
        perms.add(DASHBOARD_READ);
        perms.add(QUEUE_READ);
        perms.add(APPLICATION_READ);
        perms.add(APPLICATION_READ_OWN);
        perms.add(APPLICATION_CREATE);
        perms.add(APPLICATION_UPDATE_OWN);
        perms.add(APPLICATION_SUBMIT);
        perms.add(APPLICATION_WITHDRAW);
        perms.add(APPLICATION_RESUBMIT);

        perms.add(ASSIGNMENT_READ);
        perms.add(ASSIGNMENT_ACCEPT);
        perms.add(ASSIGNMENT_RELEASE);
        perms.add(REVIEW_READ);
        perms.add(REVIEW_CREATE);
        perms.add(REVIEW_UPDATE);
        perms.add(CHECKLIST_READ);
        perms.add(CHECKLIST_UPDATE);
        perms.add(DOCUMENT_REVIEW);
        perms.add(DECISION_RECOMMEND);

        perms.add(DECISION_APPROVE);
        perms.add(DECISION_REJECT);
        perms.add(DECISION_REQUEST_CHANGES);
        perms.add(DECISION_OVERRIDE);
        perms.add(REVERIFICATION_INITIATE);

        perms.add(DOCUMENT_UPLOAD_OWN);
        perms.add(DOCUMENT_READ_AUTHORIZED);
        perms.add(DOCUMENT_DOWNLOAD_AUTHORIZED);
        perms.add(DOCUMENT_DELETE_AUTHORIZED);
        perms.add(DOCUMENT_VALIDATE);
        perms.add(DOCUMENT_MARK_EXPIRED);

        perms.add(ASSIGNMENT_MANAGE);
        perms.add(WORKFLOW_READ);
        perms.add(WORKFLOW_MANAGE);
        perms.add(POLICY_READ);
        perms.add(POLICY_MANAGE);
        perms.add(ESCALATION_MANAGE);
        perms.add(SLA_MANAGE);
        perms.add(DUPLICATE_REVIEW);
        perms.add(CONFLICT_RESOLVE);

        perms.add(AUDIT_READ);
        perms.add(AUDIT_EXPORT);
        perms.add(REPORTS_READ);
        perms.add(REPORTS_EXPORT);

        perms.add(BULK_READ);
        perms.add(BULK_ASSIGN);
        perms.add(BULK_REQUEST_CHANGES);
        perms.add(BULK_APPROVE);
        perms.add(BULK_REJECT);

        perms.add(PERMISSIONS_READ);
        perms.add(PERMISSIONS_MANAGE);
        perms.add(SECURITY_EVENTS_READ);

        ALL_PERMISSIONS = Collections.unmodifiableSet(perms);
    }

    public static Set<String> getAllPermissions() {
        return ALL_PERMISSIONS;
    }

    public static boolean isValidPermission(String permission) {
        return permission != null && ALL_PERMISSIONS.contains(permission.trim());
    }
}
