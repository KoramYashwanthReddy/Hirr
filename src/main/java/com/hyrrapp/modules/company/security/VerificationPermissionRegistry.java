package com.hyrrapp.modules.company.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.springframework.stereotype.Component;

import java.util.*;

import static com.hyrrapp.modules.company.security.VerificationPermission.*;

/**
 * Enterprise verification permission registry defining baseline matrix mappings,
 * hierarchical inheritance, and role-based effective permission resolution.
 */
@Component
public class VerificationPermissionRegistry {

    private final Map<Role, Set<String>> platformRoleDefaults = new EnumMap<>(Role.class);
    private final Map<CompanyRole, Set<String>> companyRoleDefaults = new EnumMap<>(CompanyRole.class);

    public VerificationPermissionRegistry() {
        initPlatformRoles();
        initCompanyRoles();
    }

    private void initPlatformRoles() {
        // SUPER_ADMIN & SYSTEM_ADMIN: Universal access across all domains + critical security overrides
        Set<String> superAdminPerms = new LinkedHashSet<>(VerificationPermission.getAllPermissions());
        platformRoleDefaults.put(Role.SUPER_ADMIN, Collections.unmodifiableSet(superAdminPerms));
        platformRoleDefaults.put(Role.SYSTEM_ADMIN, Collections.unmodifiableSet(superAdminPerms));

        // ADMIN: Full administrative, compliance management, queue review, and standard decisions
        Set<String> adminPerms = new LinkedHashSet<>();
        adminPerms.add(DASHBOARD_READ);
        adminPerms.add(QUEUE_READ);
        adminPerms.add(APPLICATION_READ);
        adminPerms.add(APPLICATION_READ_OWN);
        adminPerms.add(APPLICATION_CREATE);
        adminPerms.add(APPLICATION_UPDATE_OWN);
        adminPerms.add(APPLICATION_SUBMIT);
        adminPerms.add(APPLICATION_WITHDRAW);
        adminPerms.add(APPLICATION_RESUBMIT);

        adminPerms.add(ASSIGNMENT_READ);
        adminPerms.add(ASSIGNMENT_ACCEPT);
        adminPerms.add(ASSIGNMENT_RELEASE);
        adminPerms.add(REVIEW_READ);
        adminPerms.add(REVIEW_CREATE);
        adminPerms.add(REVIEW_UPDATE);
        adminPerms.add(CHECKLIST_READ);
        adminPerms.add(CHECKLIST_UPDATE);
        adminPerms.add(DOCUMENT_REVIEW);
        adminPerms.add(DECISION_RECOMMEND);

        adminPerms.add(DECISION_APPROVE);
        adminPerms.add(DECISION_REJECT);
        adminPerms.add(DECISION_REQUEST_CHANGES);
        adminPerms.add(REVERIFICATION_INITIATE);

        adminPerms.add(DOCUMENT_UPLOAD_OWN);
        adminPerms.add(DOCUMENT_READ_AUTHORIZED);
        adminPerms.add(DOCUMENT_DOWNLOAD_AUTHORIZED);
        adminPerms.add(DOCUMENT_DELETE_AUTHORIZED);
        adminPerms.add(DOCUMENT_VALIDATE);
        adminPerms.add(DOCUMENT_MARK_EXPIRED);

        adminPerms.add(ASSIGNMENT_MANAGE);
        adminPerms.add(WORKFLOW_READ);
        adminPerms.add(POLICY_READ);
        adminPerms.add(POLICY_MANAGE);
        adminPerms.add(ESCALATION_MANAGE);
        adminPerms.add(SLA_MANAGE);
        adminPerms.add(DUPLICATE_REVIEW);
        adminPerms.add(CONFLICT_RESOLVE);

        adminPerms.add(AUDIT_READ);
        adminPerms.add(AUDIT_EXPORT);
        adminPerms.add(REPORTS_READ);
        adminPerms.add(REPORTS_EXPORT);

        adminPerms.add(BULK_READ);
        adminPerms.add(BULK_ASSIGN);
        adminPerms.add(BULK_REQUEST_CHANGES);
        adminPerms.add(BULK_APPROVE);
        adminPerms.add(BULK_REJECT);

        adminPerms.add(PERMISSIONS_READ);
        adminPerms.add(SECURITY_EVENTS_READ);

        platformRoleDefaults.put(Role.ADMIN, Collections.unmodifiableSet(adminPerms));

        // MODERATOR: Internal Compliance Reviewer (queue inspection, evidence verification, recommendations)
        // Explicitly does NOT have final approval, mass actions, or policy alteration
        Set<String> reviewerPerms = new LinkedHashSet<>();
        reviewerPerms.add(QUEUE_READ);
        reviewerPerms.add(APPLICATION_READ);
        reviewerPerms.add(ASSIGNMENT_READ);
        reviewerPerms.add(ASSIGNMENT_ACCEPT);
        reviewerPerms.add(ASSIGNMENT_RELEASE);
        reviewerPerms.add(REVIEW_READ);
        reviewerPerms.add(REVIEW_CREATE);
        reviewerPerms.add(REVIEW_UPDATE);
        reviewerPerms.add(CHECKLIST_READ);
        reviewerPerms.add(CHECKLIST_UPDATE);
        reviewerPerms.add(DOCUMENT_REVIEW);
        reviewerPerms.add(DOCUMENT_READ_AUTHORIZED);
        reviewerPerms.add(DOCUMENT_DOWNLOAD_AUTHORIZED);
        reviewerPerms.add(DECISION_RECOMMEND);
        reviewerPerms.add(DECISION_REQUEST_CHANGES);
        reviewerPerms.add(DUPLICATE_REVIEW);
        reviewerPerms.add(AUDIT_READ);

        platformRoleDefaults.put(Role.MODERATOR, Collections.unmodifiableSet(reviewerPerms));

        // USER: Base applicant without elevated platform privileges
        platformRoleDefaults.put(Role.USER, Collections.emptySet());
    }

    private void initCompanyRoles() {
        // COMPANY_OWNER: Primary organization administrator managing own verification lifecycle
        Set<String> ownerPerms = new LinkedHashSet<>();
        ownerPerms.add(DASHBOARD_READ);
        ownerPerms.add(APPLICATION_READ_OWN);
        ownerPerms.add(APPLICATION_CREATE);
        ownerPerms.add(APPLICATION_UPDATE_OWN);
        ownerPerms.add(APPLICATION_SUBMIT);
        ownerPerms.add(APPLICATION_WITHDRAW);
        ownerPerms.add(APPLICATION_RESUBMIT);

        ownerPerms.add(DOCUMENT_UPLOAD_OWN);
        ownerPerms.add(DOCUMENT_READ_AUTHORIZED);
        ownerPerms.add(DOCUMENT_DOWNLOAD_AUTHORIZED);
        ownerPerms.add(DOCUMENT_DELETE_AUTHORIZED);

        companyRoleDefaults.put(CompanyRole.COMPANY_OWNER, Collections.unmodifiableSet(ownerPerms));

        // COMPANY_ADMIN: Organization administrator for authorized company verification operations
        Set<String> adminPerms = new LinkedHashSet<>();
        adminPerms.add(DASHBOARD_READ);
        adminPerms.add(APPLICATION_READ_OWN);
        adminPerms.add(APPLICATION_UPDATE_OWN);
        adminPerms.add(APPLICATION_SUBMIT);
        adminPerms.add(APPLICATION_RESUBMIT);

        adminPerms.add(DOCUMENT_UPLOAD_OWN);
        adminPerms.add(DOCUMENT_READ_AUTHORIZED);
        adminPerms.add(DOCUMENT_DOWNLOAD_AUTHORIZED);
        adminPerms.add(DOCUMENT_DELETE_AUTHORIZED);

        companyRoleDefaults.put(CompanyRole.COMPANY_ADMIN, Collections.unmodifiableSet(adminPerms));

        // RECRUITER, HIRING_MANAGER, INTERVIEWER:
        // Do not receive verification portal access by default (principle of least privilege)
        companyRoleDefaults.put(CompanyRole.RECRUITER, Collections.emptySet());
        companyRoleDefaults.put(CompanyRole.HIRING_MANAGER, Collections.emptySet());
        companyRoleDefaults.put(CompanyRole.INTERVIEWER, Collections.emptySet());
    }

    public Set<String> getDefaultPermissionsForPlatformRole(Role role) {
        if (role == null) return Collections.emptySet();
        return platformRoleDefaults.getOrDefault(role, Collections.emptySet());
    }

    public Set<String> getDefaultPermissionsForCompanyRole(CompanyRole role) {
        if (role == null) return Collections.emptySet();
        return companyRoleDefaults.getOrDefault(role, Collections.emptySet());
    }

    public Map<String, List<String>> getFullMatrix() {
        Map<String, List<String>> matrix = new LinkedHashMap<>();
        for (Role r : List.of(Role.SUPER_ADMIN, Role.ADMIN, Role.MODERATOR, Role.USER)) {
            matrix.put(r.name(), new ArrayList<>(getDefaultPermissionsForPlatformRole(r)));
            matrix.put("PLATFORM_" + r.name(), new ArrayList<>(getDefaultPermissionsForPlatformRole(r)));
        }
        for (CompanyRole cr : CompanyRole.values()) {
            matrix.put(cr.name(), new ArrayList<>(getDefaultPermissionsForCompanyRole(cr)));
            matrix.put("COMPANY_" + cr.name(), new ArrayList<>(getDefaultPermissionsForCompanyRole(cr)));
        }
        return matrix;
    }
}
