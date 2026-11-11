/**
 * HirrApp Referral Role-Based Access Control & Permission Matrix UI Controller (Module 05)
 * Renders the 23 canonical referral permissions, 9 role mappings (4 platform + 5 company),
 * effective user permissions inspector, and live access/privilege-escalation evaluator.
 */

import { referralPermissionsApi } from './permissions.api.js';
import { referralPermissionGuard, getActiveCompanyId } from './referral-client.js';

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

export function getScopeBadgeClass(scope) {
    switch ((scope || '').toUpperCase()) {
        case 'PLATFORM': return 'badge-scope-platform';
        case 'COMPANY': return 'badge-scope-company';
        case 'PERSONAL': return 'badge-scope-personal';
        default: return 'badge-scope-authenticated';
    }
}

export const FALLBACK_PERMISSION_OVERVIEW = {
    moduleId: 'MOD-05',
    moduleName: 'Referral Role-Based Access Control & Permission Matrix',
    version: '1.0.0',
    totalPermissions: 23,
    platformRoleCount: 4,
    companyRoleCount: 5,
    highRiskPermissionsCount: 5,
    deniedByDefaultCount: 1,
    spelBeanName: 'referralSecurity',
    companyMembershipIsolationEnforced: true,
    ownershipVerificationEnforced: true,
    financialDisbursementLocked: true,
    evaluatedAt: new Date().toISOString(),
    permissions: [
        { code: 'REFERRAL_SYSTEM_VIEW', resource: 'SYSTEM', action: 'VIEW', category: 'PLATFORM_GOVERNANCE', scope: 'PLATFORM', description: 'Inspect referral architecture readiness, schema health, API contracts, and permission matrices.', requiresOwnership: false, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR'], allowedCompanyRoles: [] },
        { code: 'REFERRAL_SYSTEM_CONFIGURE', resource: 'SYSTEM', action: 'CONFIGURE', category: 'PLATFORM_GOVERNANCE', scope: 'PLATFORM', description: 'Execute schema validations, error simulations, and platform-level referral configuration.', requiresOwnership: false, requiresCompanyContext: false, highRisk: true, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: [] },
        { code: 'REFERRAL_AUDIT_VIEW_PLATFORM', resource: 'AUDIT', action: 'VIEW_PLATFORM', category: 'PLATFORM_GOVERNANCE', scope: 'PLATFORM', description: 'View cross-tenant referral security, compliance, and audit logs across the entire platform.', requiresOwnership: false, requiresCompanyContext: false, highRisk: true, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR'], allowedCompanyRoles: [] },
        { code: 'REFERRAL_POLICY_VIEW', resource: 'POLICY', action: 'VIEW', category: 'COMPANY_POLICY', scope: 'COMPANY', description: 'View company-specific referral eligibility rules, cooling-off windows, and attribution policies.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'] },
        { code: 'REFERRAL_POLICY_MANAGE', resource: 'POLICY', action: 'MANAGE', category: 'COMPANY_POLICY', scope: 'COMPANY', description: 'Create or update company referral policy settings, attribution rules, and eligibility constraints.', requiresOwnership: false, requiresCompanyContext: true, highRisk: true, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN'] },
        { code: 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', resource: 'CAMPAIGN', action: 'VIEW_PUBLIC', category: 'CAMPAIGN_MANAGEMENT', scope: 'AUTHENTICATED', description: 'Browse published and active referral campaigns and eligible job opportunities.', requiresOwnership: false, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_CAMPAIGN_VIEW_COMPANY', resource: 'CAMPAIGN', action: 'VIEW_COMPANY', category: 'CAMPAIGN_MANAGEMENT', scope: 'COMPANY', description: 'View internal company referral campaigns, including draft, paused, and closed campaigns.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_CAMPAIGN_MANAGE', resource: 'CAMPAIGN', action: 'MANAGE', category: 'CAMPAIGN_MANAGEMENT', scope: 'COMPANY', description: 'Create, edit, publish, pause, or close referral campaigns for a company.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER'] },
        { code: 'REFERRAL_LINK_CREATE_OWN', resource: 'LINK', action: 'CREATE_OWN', category: 'REFERRAL_LIFECYCLE', scope: 'PERSONAL', description: 'Generate and manage personal referral tracking links for active campaigns.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_SUBMISSION_CREATE', resource: 'SUBMISSION', action: 'CREATE', category: 'REFERRAL_LIFECYCLE', scope: 'PERSONAL', description: 'Submit a candidate referral for an active referral campaign.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_SUBMISSION_VIEW_OWN', resource: 'SUBMISSION', action: 'VIEW_OWN', category: 'REFERRAL_LIFECYCLE', scope: 'PERSONAL', description: 'View status, timeline, and reward progress for referrals submitted by the current user.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_SUBMISSION_WITHDRAW_OWN', resource: 'SUBMISSION', action: 'WITHDRAW_OWN', category: 'REFERRAL_LIFECYCLE', scope: 'PERSONAL', description: 'Withdraw a referral submission owned by the current user prior to terminal hiring decision.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_SUBMISSION_VIEW_COMPANY', resource: 'SUBMISSION', action: 'VIEW_COMPANY', category: 'RECRUITMENT_PIPELINE', scope: 'COMPANY', description: 'View referral submissions and candidate attribution details within the company pipeline.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_STAGE_EVALUATE', resource: 'STAGE', action: 'EVALUATE', category: 'RECRUITMENT_PIPELINE', scope: 'COMPANY', description: 'Submit interview assessments and stage evaluation feedback on referred candidates.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_STAGE_TRANSITION', resource: 'STAGE', action: 'TRANSITION', category: 'RECRUITMENT_PIPELINE', scope: 'COMPANY', description: 'Advance or reject referred candidates across canonical referral lifecycle stages.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'] },
        { code: 'REFERRAL_REWARD_VIEW_OWN', resource: 'REWARD', action: 'VIEW_OWN', category: 'REWARD_AND_FINANCIAL', scope: 'PERSONAL', description: 'View personal referral bounty accruals, milestone eligibility, and payout history.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_REWARD_VIEW_COMPANY', resource: 'REWARD', action: 'VIEW_COMPANY', category: 'REWARD_AND_FINANCIAL', scope: 'COMPANY', description: 'View company referral reward liabilities, milestone schedules, and bounty breakdowns.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'] },
        { code: 'REFERRAL_REWARD_APPROVE', resource: 'REWARD', action: 'APPROVE', category: 'REWARD_AND_FINANCIAL', scope: 'COMPANY', description: 'Approve earned referral milestone rewards for company settlement processing.', requiresOwnership: false, requiresCompanyContext: true, highRisk: true, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN'] },
        { code: 'REFERRAL_FINANCIAL_DISBURSE', resource: 'FINANCIAL', action: 'DISBURSE', category: 'REWARD_AND_FINANCIAL', scope: 'PLATFORM', description: 'Execute ledger settlement or escrow disbursement. Denied by default until Modules 46/50/81 are enabled.', requiresOwnership: false, requiresCompanyContext: true, highRisk: true, deniedByDefault: true, allowedPlatformRoles: [], allowedCompanyRoles: [] },
        { code: 'REFERRAL_DISPUTE_CREATE_OWN', resource: 'DISPUTE', action: 'CREATE_OWN', category: 'DISPUTE_AND_COMPLIANCE', scope: 'PERSONAL', description: 'Raise an attribution or reward eligibility dispute on a personal referral submission.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] },
        { code: 'REFERRAL_DISPUTE_RESOLVE', resource: 'DISPUTE', action: 'RESOLVE', category: 'DISPUTE_AND_COMPLIANCE', scope: 'COMPANY', description: 'Adjudicate and resolve referral attribution or reward disputes.', requiresOwnership: false, requiresCompanyContext: true, highRisk: true, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN'] },
        { code: 'REFERRAL_ANALYTICS_VIEW_COMPANY', resource: 'ANALYTICS', action: 'VIEW_COMPANY', category: 'ANALYTICS_AND_REPORTING', scope: 'COMPANY', description: 'View company referral funnel conversion metrics, channel performance, and time-to-hire analytics.', requiresOwnership: false, requiresCompanyContext: true, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'] },
        { code: 'REFERRAL_CANDIDATE_CONSENT_RESPOND', resource: 'CANDIDATE_CONSENT', action: 'RESPOND', category: 'CANDIDATE_SELF_SERVICE', scope: 'PERSONAL', description: 'Confirm or decline candidate referral consent and attribution acknowledgement.', requiresOwnership: true, requiresCompanyContext: false, highRisk: false, deniedByDefault: false, allowedPlatformRoles: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER'], allowedCompanyRoles: ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'] }
    ],
    roleMappings: [
        { roleName: 'SUPER_ADMIN', roleType: 'PLATFORM', displayName: 'Platform Super Administrator', summary: 'Full platform governance, architecture/schema/API diagnostics, and cross-tenant oversight (excluding locked financial disbursement).', requiresActiveCompanyMembership: false, canAccessPlatformDiagnostics: true, canManageCompanyCampaigns: true, canEvaluateStages: true, canApproveRewards: true, grantedPermissionsCount: 22, grantedPermissions: ['REFERRAL_SYSTEM_VIEW', 'REFERRAL_SYSTEM_CONFIGURE', 'REFERRAL_AUDIT_VIEW_PLATFORM', 'REFERRAL_POLICY_VIEW', 'REFERRAL_POLICY_MANAGE', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_REWARD_APPROVE', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_DISPUTE_RESOLVE', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'ADMIN', roleType: 'PLATFORM', displayName: 'Platform Administrator', summary: 'Platform operational administration, referral diagnostics, dispute resolution, and support oversight.', requiresActiveCompanyMembership: false, canAccessPlatformDiagnostics: true, canManageCompanyCampaigns: true, canEvaluateStages: true, canApproveRewards: true, grantedPermissionsCount: 22, grantedPermissions: ['REFERRAL_SYSTEM_VIEW', 'REFERRAL_SYSTEM_CONFIGURE', 'REFERRAL_AUDIT_VIEW_PLATFORM', 'REFERRAL_POLICY_VIEW', 'REFERRAL_POLICY_MANAGE', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_REWARD_APPROVE', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_DISPUTE_RESOLVE', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'MODERATOR', roleType: 'PLATFORM', displayName: 'Platform Compliance & Dispute Moderator', summary: 'Read-only platform diagnostics, audit review, and cross-tenant referral dispute adjudication.', requiresActiveCompanyMembership: false, canAccessPlatformDiagnostics: true, canManageCompanyCampaigns: false, canEvaluateStages: false, canApproveRewards: false, grantedPermissionsCount: 11, grantedPermissions: ['REFERRAL_SYSTEM_VIEW', 'REFERRAL_AUDIT_VIEW_PLATFORM', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_DISPUTE_RESOLVE', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'USER', roleType: 'PLATFORM', displayName: 'Authenticated User (Referrer / Candidate)', summary: 'Standard authenticated user capable of browsing public campaigns, generating personal referral links, submitting referrals, tracking own rewards, and responding to candidate consent.', requiresActiveCompanyMembership: false, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: false, canEvaluateStages: false, canApproveRewards: false, grantedPermissionsCount: 8, grantedPermissions: ['REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'COMPANY_OWNER', roleType: 'COMPANY', displayName: 'Company Owner (Tenant Principal)', summary: 'Full tenant-scoped authority over company referral policies, campaigns, pipeline transitions, reward approvals, and dispute resolution.', requiresActiveCompanyMembership: true, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: true, canEvaluateStages: true, canApproveRewards: true, grantedPermissionsCount: 19, grantedPermissions: ['REFERRAL_POLICY_VIEW', 'REFERRAL_POLICY_MANAGE', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_REWARD_APPROVE', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_DISPUTE_RESOLVE', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'COMPANY_ADMIN', roleType: 'COMPANY', displayName: 'Company Administrator', summary: 'Full tenant-scoped operational administration over company referral policies, campaigns, pipeline transitions, and reward approvals.', requiresActiveCompanyMembership: true, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: true, canEvaluateStages: true, canApproveRewards: true, grantedPermissionsCount: 19, grantedPermissions: ['REFERRAL_POLICY_VIEW', 'REFERRAL_POLICY_MANAGE', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_REWARD_APPROVE', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_DISPUTE_RESOLVE', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'RECRUITER', roleType: 'COMPANY', displayName: 'Company Recruiter', summary: 'Manages company referral campaigns, reviews company referral submissions, evaluates and transitions candidate stages, and views analytics.', requiresActiveCompanyMembership: true, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: true, canEvaluateStages: true, canApproveRewards: false, grantedPermissionsCount: 16, grantedPermissions: ['REFERRAL_POLICY_VIEW', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'HIRING_MANAGER', roleType: 'COMPANY', displayName: 'Hiring Manager', summary: 'Reviews referred candidates for assigned requisitions, evaluates interview stages, transitions pipeline stages, and views company referral analytics.', requiresActiveCompanyMembership: true, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: false, canEvaluateStages: true, canApproveRewards: false, grantedPermissionsCount: 15, grantedPermissions: ['REFERRAL_POLICY_VIEW', 'REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_STAGE_TRANSITION', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_REWARD_VIEW_COMPANY', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_ANALYTICS_VIEW_COMPANY', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] },
        { roleName: 'INTERVIEWER', roleType: 'COMPANY', displayName: 'Interviewer', summary: 'Views company campaigns and referred candidate submissions, and records stage evaluations without stage transition or reward approval authority.', requiresActiveCompanyMembership: true, canAccessPlatformDiagnostics: false, canManageCompanyCampaigns: false, canEvaluateStages: true, canApproveRewards: false, grantedPermissionsCount: 11, grantedPermissions: ['REFERRAL_CAMPAIGN_VIEW_PUBLIC', 'REFERRAL_CAMPAIGN_VIEW_COMPANY', 'REFERRAL_LINK_CREATE_OWN', 'REFERRAL_SUBMISSION_CREATE', 'REFERRAL_SUBMISSION_VIEW_OWN', 'REFERRAL_SUBMISSION_WITHDRAW_OWN', 'REFERRAL_SUBMISSION_VIEW_COMPANY', 'REFERRAL_STAGE_EVALUATE', 'REFERRAL_REWARD_VIEW_OWN', 'REFERRAL_DISPUTE_CREATE_OWN', 'REFERRAL_CANDIDATE_CONSENT_RESPOND'] }
    ]
};

/**
 * Client-side deterministic simulator matching ReferralAuthorizationServiceImpl for offline/fallback preview.
 */
export function evaluateSimulatedAccessLocal(req) {
    const permCode = (req.permissionCode || '').trim().toUpperCase();
    const perm = FALLBACK_PERMISSION_OVERVIEW.permissions.find(p => p.code === permCode);
    if (!perm) {
        return {
            permissionCode: permCode,
            scope: 'UNKNOWN',
            allowed: false,
            decisionCode: 'REF_ERR_UNKNOWN_PERMISSION',
            ruleId: 'REF-RBAC-000',
            reason: `Unknown referral permission code: ${permCode}`,
            evaluatedPlatformRole: req.simulatedPlatformRole || 'USER',
            evaluatedCompanyRole: req.simulatedCompanyRole || null,
            companyId: req.companyId || null,
            companyMembershipVerified: false,
            ownershipVerified: false,
            remediationHint: 'Use a canonical permission code from ReferralPermission.'
        };
    }

    const platRole = (req.simulatedPlatformRole || 'USER').toUpperCase();
    const compRole = req.simulatedCompanyRole ? req.simulatedCompanyRole.toUpperCase() : null;
    const compId = req.companyId ? Number(req.companyId) : null;
    const memberActive = Boolean(req.simulatedCompanyMemberActive);
    const ownerId = req.resourceOwnerUserId ? Number(req.resourceOwnerUserId) : null;
    const currentUserId = 1001; // Default preview principal ID

    if (perm.deniedByDefault) {
        return {
            permissionCode: perm.code,
            scope: perm.scope,
            allowed: false,
            decisionCode: 'REF_ERR_FINANCIAL_LOCK',
            ruleId: 'REF-AUTH-001',
            reason: 'Financial disbursement is locked by default until Ledger (Module 46), Escrow (Module 50), and Dual-Control Governance (Module 81) are active.',
            evaluatedPlatformRole: platRole,
            evaluatedCompanyRole: compRole,
            companyId: compId,
            companyMembershipVerified: false,
            ownershipVerified: false,
            remediationHint: 'Direct financial settlement cannot be invoked prior to Modules 46, 50, and 81.'
        };
    }

    if (perm.scope === 'PLATFORM') {
        const allowed = perm.allowedPlatformRoles.includes(platRole);
        return {
            permissionCode: perm.code,
            scope: perm.scope,
            allowed,
            decisionCode: allowed ? 'ACCESS_GRANTED_PLATFORM' : 'REF_ERR_ACCESS_DENIED',
            ruleId: 'REF-RBAC-001',
            reason: allowed
                ? `Granted via platform role ${platRole}.`
                : `Platform permission ${perm.code} requires one of ${JSON.stringify(perm.allowedPlatformRoles)}; company roles cannot escalate to platform scope.`,
            evaluatedPlatformRole: platRole,
            evaluatedCompanyRole: compRole,
            companyId: compId,
            companyMembershipVerified: false,
            ownershipVerified: true,
            remediationHint: allowed ? 'None' : 'Authenticate with an authorized platform administration role.'
        };
    }

    if (perm.scope === 'COMPANY') {
        if (perm.allowedPlatformRoles.includes(platRole)) {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: true,
                decisionCode: 'ACCESS_GRANTED_PLATFORM_OVERRIDE',
                ruleId: 'REF-RBAC-002',
                reason: `Granted via platform administrative oversight (${platRole}).`,
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: compId,
                companyMembershipVerified: true,
                ownershipVerified: true,
                remediationHint: 'None'
            };
        }
        if (!compId || compId <= 0) {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: false,
                decisionCode: 'REF_ERR_TENANT_MISMATCH',
                ruleId: 'REF-TENANT-001',
                reason: `Company permission ${perm.code} requires a valid target companyId context.`,
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: null,
                companyMembershipVerified: false,
                ownershipVerified: false,
                remediationHint: 'Provide a valid companyId in the request or X-Company-ID header.'
            };
        }
        if (!memberActive || !compRole) {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: false,
                decisionCode: 'REF_ERR_TENANT_MISMATCH',
                ruleId: 'REF-TENANT-001',
                reason: `User does not have an ACTIVE CompanyMember record in company ${compId}.`,
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: compId,
                companyMembershipVerified: false,
                ownershipVerified: false,
                remediationHint: 'Verify active membership in the target company.'
            };
        }
        const allowed = perm.allowedCompanyRoles.includes(compRole);
        return {
            permissionCode: perm.code,
            scope: perm.scope,
            allowed,
            decisionCode: allowed ? 'ACCESS_GRANTED_COMPANY_ROLE' : 'REF_ERR_ACCESS_DENIED',
            ruleId: 'REF-RBAC-003',
            reason: allowed
                ? `Granted via active company role ${compRole} in company ${compId}.`
                : `Company role ${compRole} in company ${compId} is not granted ${perm.code}. Allowed: ${JSON.stringify(perm.allowedCompanyRoles)}.`,
            evaluatedPlatformRole: platRole,
            evaluatedCompanyRole: compRole,
            companyId: compId,
            companyMembershipVerified: true,
            ownershipVerified: true,
            remediationHint: allowed ? 'None' : `Request ${ JSON.stringify(perm.allowedCompanyRoles) } privileges from a COMPANY_OWNER or COMPANY_ADMIN.`
        };
    }

    if (perm.scope === 'PERSONAL') {
        if (!ownerId || ownerId === currentUserId) {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: true,
                decisionCode: 'ACCESS_GRANTED_PERSONAL_OWNER',
                ruleId: 'REF-RBAC-004',
                reason: 'Granted to authenticated user for personal referral resource.',
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: compId,
                companyMembershipVerified: false,
                ownershipVerified: true,
                remediationHint: 'None'
            };
        }
        if (platRole === 'SUPER_ADMIN' || platRole === 'ADMIN') {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: true,
                decisionCode: 'ACCESS_GRANTED_PLATFORM_OVERRIDE',
                ruleId: 'REF-RBAC-004',
                reason: `Cross-user personal resource access permitted via platform role ${platRole}.`,
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: compId,
                companyMembershipVerified: true,
                ownershipVerified: true,
                remediationHint: 'None'
            };
        }
        if (compId && memberActive && (compRole === 'COMPANY_OWNER' || compRole === 'COMPANY_ADMIN' || compRole === 'RECRUITER')) {
            return {
                permissionCode: perm.code,
                scope: perm.scope,
                allowed: true,
                decisionCode: 'ACCESS_GRANTED_COMPANY_OVERSIGHT',
                ruleId: 'REF-RBAC-004',
                reason: `Access to resource owned by user ${ownerId} granted via company oversight role ${compRole} in company ${compId}.`,
                evaluatedPlatformRole: platRole,
                evaluatedCompanyRole: compRole,
                companyId: compId,
                companyMembershipVerified: true,
                ownershipVerified: true,
                remediationHint: 'None'
            };
        }
        return {
            permissionCode: perm.code,
            scope: perm.scope,
            allowed: false,
            decisionCode: 'REF_ERR_ACCESS_DENIED',
            ruleId: 'REF-RBAC-004',
            reason: `Personal referral resource is owned by user ${ownerId} and cannot be accessed or modified by another user without tenant oversight.`,
            evaluatedPlatformRole: platRole,
            evaluatedCompanyRole: compRole,
            companyId: compId,
            companyMembershipVerified: false,
            ownershipVerified: false,
            remediationHint: 'Only the resource owner (referrer/candidate) may perform personal scope actions.'
        };
    }

    return {
        permissionCode: perm.code,
        scope: perm.scope,
        allowed: true,
        decisionCode: 'ACCESS_GRANTED_AUTHENTICATED',
        ruleId: 'REF-RBAC-005',
        reason: 'Granted to authenticated user.',
        evaluatedPlatformRole: platRole,
        evaluatedCompanyRole: compRole,
        companyId: compId,
        companyMembershipVerified: false,
        ownershipVerified: true,
        remediationHint: 'None'
    };
}

let state = {
    overview: FALLBACK_PERMISSION_OVERVIEW,
    permissions: FALLBACK_PERMISSION_OVERVIEW.permissions,
    roleMappings: FALLBACK_PERMISSION_OVERVIEW.roleMappings
};

function renderPermissionsTable() {
    const tbody = document.getElementById('permissions-table-body');
    if (!tbody) return;

    const searchVal = (document.getElementById('permission-search-input')?.value || '').toLowerCase().trim();
    const scopeVal = document.getElementById('permission-scope-filter')?.value || '';
    const catVal = document.getElementById('permission-category-filter')?.value || '';

    const filtered = state.permissions.filter(p => {
        const matchesSearch = !searchVal ||
            p.code.toLowerCase().includes(searchVal) ||
            p.description.toLowerCase().includes(searchVal) ||
            p.resource.toLowerCase().includes(searchVal) ||
            p.action.toLowerCase().includes(searchVal);
        const matchesScope = !scopeVal || p.scope === scopeVal;
        const matchesCat = !catVal || p.category === catVal;
        return matchesSearch && matchesScope && matchesCat;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#64748b;padding:24px;">No permissions match the current filter criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(p => {
        const flags = [];
        if (p.requiresCompanyContext) flags.push('<span class="ref-badge badge-scope-company">Tenant Scoped</span>');
        if (p.requiresOwnership) flags.push('<span class="ref-badge badge-scope-personal">Owner Check</span>');
        if (p.highRisk) flags.push('<span class="ref-badge badge-risk-high">High Risk</span>');
        if (p.deniedByDefault) flags.push('<span class="ref-badge badge-denied-default">Locked (Mod 46/50/81)</span>');

        const allRoles = [...(p.allowedPlatformRoles || []), ...(p.allowedCompanyRoles || [])];
        const rolesSummary = p.deniedByDefault
            ? '<span class="ref-badge badge-denied">Denied by Default</span>'
            : allRoles.slice(0, 3).map(r => `<span class="ref-code-span">${escapeHtml(r)}</span>`).join(' ') +
              (allRoles.length > 3 ? ` <span style="font-size:11px;color:#64748b;">+${allRoles.length - 3} more</span>` : '');

        return `
            <tr>
                <td><code class="ref-code-span" style="font-weight:700;">${escapeHtml(p.code)}</code></td>
                <td><span class="ref-badge ${getScopeBadgeClass(p.scope)}">${escapeHtml(p.scope)}</span></td>
                <td><span style="font-size:12px;font-weight:600;color:#334155;">${escapeHtml(p.category)}</span></td>
                <td>${escapeHtml(p.description)}</td>
                <td><div style="display:flex;flex-wrap:wrap;gap:4px;">${flags.join('') || '<span style="color:#94a3b8;font-size:12px;">Standard</span>'}</div></td>
                <td>${rolesSummary}</td>
                <td style="text-align:right;">
                    <button type="button" class="ref-btn-secondary btn-inspect-perm" data-code="${escapeHtml(p.code)}" style="padding:4px 10px;font-size:12px;">
                        Details
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-inspect-perm').forEach(btn => {
        btn.addEventListener('click', () => openPermissionDrawer(btn.getAttribute('data-code')));
    });
}

function renderRolesGrid() {
    const container = document.getElementById('roles-grid-container');
    if (!container) return;

    const searchVal = (document.getElementById('role-search-input')?.value || '').toLowerCase().trim();
    const typeVal = document.getElementById('role-type-filter')?.value || '';

    const filtered = state.roleMappings.filter(r => {
        const matchesType = !typeVal || r.roleType === typeVal;
        const matchesSearch = !searchVal ||
            r.roleName.toLowerCase().includes(searchVal) ||
            r.displayName.toLowerCase().includes(searchVal) ||
            r.summary.toLowerCase().includes(searchVal) ||
            (r.grantedPermissions || []).some(p => p.toLowerCase().includes(searchVal));
        return matchesType && matchesSearch;
    });

    if (filtered.length === 0) {
        container.innerHTML = `<p style="color:#64748b;">No roles match the filter criteria.</p>`;
        return;
    }

    container.innerHTML = filtered.map(r => {
        const badgeClass = r.roleType === 'PLATFORM' ? 'badge-scope-platform' : 'badge-scope-company';
        const pills = (r.grantedPermissions || []).map(p => `<span class="ref-perm-pill">${escapeHtml(p)}</span>`).join('');
        return `
            <div class="ref-role-card">
                <div class="ref-role-card-header">
                    <h4>${escapeHtml(r.displayName)} (<code class="ref-code-span">${escapeHtml(r.roleName)}</code>)</h4>
                    <span class="ref-badge ${badgeClass}">${escapeHtml(r.roleType)}</span>
                </div>
                <p style="margin:0;font-size:13px;color:#475569;">${escapeHtml(r.summary)}</p>
                <div style="font-size:12px;color:#64748b;display:flex;gap:12px;flex-wrap:wrap;">
                    <span>Membership Required: <strong>${r.requiresActiveCompanyMembership ? 'Yes (ACTIVE)' : 'No'}</strong></span>
                    <span>Granted Permissions: <strong>${r.grantedPermissionsCount}</strong></span>
                </div>
                <div class="ref-perm-pills">${pills}</div>
            </div>
        `;
    }).join('');
}

function populateEvaluatorPermissionsSelect() {
    const select = document.getElementById('eval-permission-select');
    if (!select) return;
    select.innerHTML = state.permissions.map(p =>
        `<option value="${escapeHtml(p.code)}">${escapeHtml(p.code)} [${escapeHtml(p.scope)}]</option>`
    ).join('');
}

function openPermissionDrawer(code) {
    const perm = state.permissions.find(p => p.code === code);
    if (!perm) return;

    const backdrop = document.getElementById('ref-drawer-backdrop');
    const drawer = document.getElementById('ref-drawer');
    const content = document.getElementById('drawer-content');
    if (!backdrop || !drawer || !content) return;

    content.innerHTML = `
        <div style="display:flex;flex-direction:column;gap:14px;font-size:13px;">
            <div>
                <span class="ref-badge ${getScopeBadgeClass(perm.scope)}">${escapeHtml(perm.scope)}</span>
                ${perm.highRisk ? '<span class="ref-badge badge-risk-high">HIGH RISK</span>' : ''}
                ${perm.deniedByDefault ? '<span class="ref-badge badge-denied-default">DENIED BY DEFAULT</span>' : ''}
            </div>
            <div>
                <strong>Canonical Code:</strong> <code class="ref-code-span">${escapeHtml(perm.code)}</code>
            </div>
            <div>
                <strong>Resource / Action:</strong> <code>${escapeHtml(perm.resource)}</code> / <code>${escapeHtml(perm.action)}</code>
            </div>
            <div>
                <strong>Category:</strong> ${escapeHtml(perm.category)}
            </div>
            <div>
                <strong>Description:</strong>
                <p style="margin:4px 0 0 0;color:#334155;">${escapeHtml(perm.description)}</p>
            </div>
            <div>
                <strong>Enforcement Flags:</strong>
                <ul style="margin:6px 0;padding-left:20px;">
                    <li>Requires Active Company Context: <strong>${perm.requiresCompanyContext ? 'Yes' : 'No'}</strong></li>
                    <li>Requires Personal Ownership Check: <strong>${perm.requiresOwnership ? 'Yes' : 'No'}</strong></li>
                    <li>Denied by Default: <strong>${perm.deniedByDefault ? 'Yes (Locked until Mod 46/50/81)' : 'No'}</strong></li>
                </ul>
            </div>
            <div>
                <strong>Allowed Platform Roles (<code>User.role</code>):</strong>
                <div style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
                    ${(perm.allowedPlatformRoles || []).map(r => `<span class="ref-code-span">${escapeHtml(r)}</span>`).join('') || '<span style="color:#64748b;">None</span>'}
                </div>
            </div>
            <div>
                <strong>Allowed Company Roles (Active <code>CompanyMember.role</code>):</strong>
                <div style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
                    ${(perm.allowedCompanyRoles || []).map(r => `<span class="ref-code-span">${escapeHtml(r)}</span>`).join('') || '<span style="color:#64748b;">None</span>'}
                </div>
            </div>
            <div>
                <strong>Spring Security SpEL Usage:</strong>
                <pre class="ref-code-block" style="margin-top:6px;">@PreAuthorize("@referralSecurity.hasPermission('${escapeHtml(perm.code)}'${perm.requiresCompanyContext ? ', #companyId' : ''})")</pre>
            </div>
        </div>
    `;

    backdrop.style.display = 'block';
    drawer.style.display = 'block';
}

function closeDrawer() {
    const backdrop = document.getElementById('ref-drawer-backdrop');
    const drawer = document.getElementById('ref-drawer');
    if (backdrop) backdrop.style.display = 'none';
    if (drawer) drawer.style.display = 'none';
}

async function loadEffectivePermissions(companyId = null) {
    const summaryEl = document.getElementById('effective-summary-text');
    const jsonEl = document.getElementById('effective-json-output');
    const previewContainer = document.getElementById('guard-preview-container');

    let effectiveContext;
    try {
        effectiveContext = await referralPermissionsApi.getEffectivePermissions(companyId);
    } catch (err) {
        // Fallback preview context when running offline
        effectiveContext = {
            userId: 1001,
            email: 'admin.preview@hyrrapp.com',
            platformRole: 'ADMIN',
            companyId: companyId ? Number(companyId) : null,
            companyRole: companyId ? 'COMPANY_ADMIN' : null,
            companyMembershipActive: Boolean(companyId),
            platformAdmin: true,
            effectivePermissions: FALLBACK_PERMISSION_OVERVIEW.permissions
                .filter(p => !p.deniedByDefault)
                .map(p => p.code),
            deniedPermissions: ['REFERRAL_FINANCIAL_DISBURSE'],
            evaluatedAt: new Date().toISOString()
        };
    }

    if (summaryEl) {
        summaryEl.textContent = `Principal Platform Role: ${effectiveContext.platformRole} | Company ID: ${effectiveContext.companyId || 'None'} | Active Membership: ${effectiveContext.companyMembershipActive} | Granted: ${(effectiveContext.effectivePermissions || []).length}`;
    }
    if (jsonEl) {
        jsonEl.textContent = JSON.stringify(effectiveContext, null, 2);
    }
    if (previewContainer) {
        referralPermissionGuard.applyPermissionVisibility(previewContainer, effectiveContext);
    }
}

async function runAccessEvaluation(requestPayload) {
    const pill = document.getElementById('eval-decision-pill');
    const summaryEl = document.getElementById('eval-decision-summary');
    const jsonEl = document.getElementById('eval-json-output');

    let result;
    try {
        result = await referralPermissionsApi.evaluateAccess(requestPayload);
    } catch (err) {
        result = evaluateSimulatedAccessLocal(requestPayload);
    }

    if (pill) {
        pill.style.display = 'inline-block';
        pill.className = `ref-badge ${result.allowed ? 'badge-granted' : 'badge-denied'}`;
        pill.textContent = result.allowed ? `ALLOWED (${result.decisionCode})` : `DENIED (${result.decisionCode})`;
    }
    if (summaryEl) {
        summaryEl.textContent = `[${result.ruleId}] ${result.reason}`;
    }
    if (jsonEl) {
        jsonEl.textContent = JSON.stringify(result, null, 2);
    }
}

async function loadOverviewData() {
    try {
        const overview = await referralPermissionsApi.getOverview();
        if (overview && Array.isArray(overview.permissions)) {
            state.overview = overview;
            state.permissions = overview.permissions;
            state.roleMappings = overview.roleMappings || FALLBACK_PERMISSION_OVERVIEW.roleMappings;
        }
    } catch (err) {
        state.overview = FALLBACK_PERMISSION_OVERVIEW;
        state.permissions = FALLBACK_PERMISSION_OVERVIEW.permissions;
        state.roleMappings = FALLBACK_PERMISSION_OVERVIEW.roleMappings;
    }

    const totalPermsEl = document.getElementById('metric-total-permissions');
    const tabPermsCountEl = document.getElementById('tab-permissions-count');
    const totalRolesEl = document.getElementById('metric-total-roles');
    const tabRolesCountEl = document.getElementById('tab-roles-count');
    const lastAuditEl = document.getElementById('ref-last-audit-label');

    if (totalPermsEl) totalPermsEl.textContent = String(state.permissions.length);
    if (tabPermsCountEl) tabPermsCountEl.textContent = String(state.permissions.length);
    if (totalRolesEl) totalRolesEl.textContent = String(state.roleMappings.length);
    if (tabRolesCountEl) tabRolesCountEl.textContent = String(state.roleMappings.length);
    if (lastAuditEl) lastAuditEl.textContent = new Date().toLocaleTimeString();

    renderPermissionsTable();
    renderRolesGrid();
    populateEvaluatorPermissionsSelect();
}

export function initPermissionsDashboard() {
    if (typeof document === 'undefined') return;

    // Tab switching
    const tabBtns = document.querySelectorAll('.ref-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');

            const target = btn.getAttribute('data-tab');
            ['catalogue', 'roles', 'effective', 'evaluator'].forEach(tabId => {
                const panel = document.getElementById(`tab-content-${tabId}`);
                if (panel) {
                    panel.style.display = tabId === target ? 'block' : 'none';
                }
            });
        });
    });

    // Filters
    ['permission-search-input', 'permission-scope-filter', 'permission-category-filter'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            el.addEventListener('input', renderPermissionsTable);
            el.addEventListener('change', renderPermissionsTable);
        }
    });

    ['role-search-input', 'role-type-filter'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            el.addEventListener('input', renderRolesGrid);
            el.addEventListener('change', renderRolesGrid);
        }
    });

    // Drawer close
    document.getElementById('drawer-close-btn')?.addEventListener('click', closeDrawer);
    document.getElementById('ref-drawer-backdrop')?.addEventListener('click', closeDrawer);

    // Refresh button
    document.getElementById('ref-btn-refresh')?.addEventListener('click', () => {
        loadOverviewData();
        const compInput = document.getElementById('effective-company-id');
        loadEffectivePermissions(compInput && compInput.value ? Number(compInput.value) : getActiveCompanyId());
    });

    // Effective permissions form
    document.getElementById('effective-permissions-form')?.addEventListener('submit', e => {
        e.preventDefault();
        const compIdVal = document.getElementById('effective-company-id')?.value;
        loadEffectivePermissions(compIdVal ? Number(compIdVal) : null);
    });

    // Quick Scenario Buttons
    document.querySelectorAll('.btn-scenario').forEach(btn => {
        btn.addEventListener('click', () => {
            const permCode = btn.getAttribute('data-perm');
            const platRole = btn.getAttribute('data-plat-role') || 'USER';
            const compRole = btn.getAttribute('data-comp-role') || '';
            const compId = btn.getAttribute('data-comp-id');
            const memberActive = btn.getAttribute('data-member-active') === 'true';
            const ownerId = btn.getAttribute('data-owner-id');

            const permSelect = document.getElementById('eval-permission-select');
            const platSelect = document.getElementById('eval-platform-role');
            const compSelect = document.getElementById('eval-company-role');
            const compInput = document.getElementById('eval-company-id');
            const ownerInput = document.getElementById('eval-resource-owner-id');
            const activeCheck = document.getElementById('eval-member-active');

            if (permSelect) permSelect.value = permCode;
            if (platSelect) platSelect.value = platRole;
            if (compSelect) compSelect.value = compRole;
            if (compInput) compInput.value = compId || '';
            if (ownerInput) ownerInput.value = ownerId || '';
            if (activeCheck) activeCheck.checked = memberActive;

            runAccessEvaluation({
                permissionCode: permCode,
                simulatedPlatformRole: platRole,
                simulatedCompanyRole: compRole || null,
                companyId: compId ? Number(compId) : null,
                simulatedCompanyMemberActive: memberActive,
                resourceOwnerUserId: ownerId ? Number(ownerId) : null
            });
        });
    });

    // Evaluator Form
    document.getElementById('access-evaluator-form')?.addEventListener('submit', e => {
        e.preventDefault();
        const permCode = document.getElementById('eval-permission-select')?.value;
        const platRole = document.getElementById('eval-platform-role')?.value;
        const compRole = document.getElementById('eval-company-role')?.value;
        const compId = document.getElementById('eval-company-id')?.value;
        const ownerId = document.getElementById('eval-resource-owner-id')?.value;
        const memberActive = Boolean(document.getElementById('eval-member-active')?.checked);

        runAccessEvaluation({
            permissionCode: permCode,
            simulatedPlatformRole: platRole || null,
            simulatedCompanyRole: compRole || null,
            companyId: compId ? Number(compId) : null,
            simulatedCompanyMemberActive: memberActive,
            resourceOwnerUserId: ownerId ? Number(ownerId) : null
        });
    });

    loadOverviewData();
    loadEffectivePermissions(getActiveCompanyId());
}

if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initPermissionsDashboard);
    } else {
        initPermissionsDashboard();
    }
}

