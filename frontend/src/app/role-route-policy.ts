export type RoleRoutePolicy = { scope: 'global' | 'company'; roles: readonly string[] };

const routeRoles: Record<string, RoleRoutePolicy> = {
  'system-admin': { scope: 'global', roles: ['SYSTEM_ADMIN', 'ADMIN', 'SUPER_ADMIN'] },
  'super-admin': { scope: 'global', roles: ['SUPER_ADMIN'] },
  'security-admin': { scope: 'global', roles: ['SECURITY_ADMIN', 'SUPER_ADMIN'] },
  'audit-admin': { scope: 'global', roles: ['AUDIT_ADMIN', 'SUPER_ADMIN'] },
  'compliance-admin': { scope: 'global', roles: ['COMPLIANCE_ADMIN', 'SUPER_ADMIN'] },
  'finance-admin': { scope: 'global', roles: ['FINANCE_ADMIN', 'SUPER_ADMIN'] },
  'billing-admin': { scope: 'global', roles: ['BILLING_ADMIN', 'SUPER_ADMIN'] },
  'billing-operations': { scope: 'global', roles: ['BILLING_OPERATIONS_SPECIALIST', 'SUPER_ADMIN'] },
  'refund-disputes': { scope: 'global', roles: ['REFUND_DISPUTE_SPECIALIST', 'SUPER_ADMIN'] },
  'revenue-tax': { scope: 'global', roles: ['REVENUE_TAX_SPECIALIST', 'SUPER_ADMIN'] },
  'credits-entitlement': { scope: 'global', roles: ['CREDITS_ENTITLEMENT_SPECIALIST', 'SUPER_ADMIN'] },
  'support-agent': { scope: 'global', roles: ['SUPPORT_AGENT', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-specialist': { scope: 'global', roles: ['SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-lead': { scope: 'global', roles: ['SUPPORT_LEAD', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-team-lead': { scope: 'global', roles: ['SUPPORT_TEAM_LEAD', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-manager': { scope: 'global', roles: ['SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-admin': { scope: 'global', roles: ['SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-auditor': { scope: 'global', roles: ['SUPPORT_AUDITOR', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-quality-auditor': { scope: 'global', roles: ['SUPPORT_QUALITY_AUDITOR', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'technical-support-specialist': { scope: 'global', roles: ['TECHNICAL_SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'billing-support-specialist': { scope: 'global', roles: ['BILLING_SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'trust-safety-specialist': { scope: 'global', roles: ['TRUST_SAFETY_SPECIALIST', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'escalation-manager': { scope: 'global', roles: ['ESCALATION_MANAGER', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'customer-success-manager': { scope: 'global', roles: ['CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN', 'SUPER_ADMIN'] },
  'support-modules': {
    scope: 'global',
    roles: [
      'SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD',
      'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR',
      'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST',
      'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SYSTEM_ADMIN', 'SUPER_ADMIN',
    ],
  },
  'company-owner': { scope: 'company', roles: ['COMPANY_OWNER'] },
  'company-admin': { scope: 'company', roles: ['COMPANY_ADMIN'] },
  recruiter: { scope: 'company', roles: ['RECRUITER'] },
  'hiring-manager': { scope: 'company', roles: ['HIRING_MANAGER'] },
  interviewer: { scope: 'company', roles: ['INTERVIEWER'] },
};

export function getRoleRoutePolicy(pathname: string): RoleRoutePolicy | null {
  const segments = pathname.toLowerCase().split('/').filter(Boolean);
  const route = segments[0] === 'app' ? segments[1] : segments[0];
  return route ? routeRoles[route] || null : null;
}

export function roleRouteAllowed(policy: RoleRoutePolicy, role: unknown): boolean {
  return typeof role === 'string' && policy.roles.includes(role.toUpperCase());
}
