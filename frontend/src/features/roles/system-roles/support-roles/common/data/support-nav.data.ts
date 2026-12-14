import { SupportNavRouteItem } from '../types/support-common.types';

const ADMIN_OVERRIDE = ['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];
const ALL_SUPPORT_ROLES = [
  'SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD',
  'SUPPORT_MANAGER', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR',
  'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST',
  'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', ...ADMIN_OVERRIDE,
];

const r = (...roles: string[]) => [...roles, ...ADMIN_OVERRIDE];

export const SUPPORT_NAV_ROUTES: SupportNavRouteItem[] = [
  { key: 'agent', title: 'Agent Desk', href: '/support-agent', roles: ALL_SUPPORT_ROLES },
  {
    key: 'specialist',
    title: 'Specialist Hub',
    href: '/support-specialist',
    roles: r('SUPPORT_SPECIALIST', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER'),
  },
  { key: 'support-lead', title: 'Queues', href: '/support-lead', roles: r('SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER') },
  { key: 'lead', title: 'Team Lead', href: '/support-team-lead', roles: r('SUPPORT_TEAM_LEAD', 'SUPPORT_LEAD', 'SUPPORT_MANAGER') },
  { key: 'manager', title: 'Manager', href: '/support-manager', roles: r('SUPPORT_MANAGER', 'SUPPORT_TEAM_LEAD') },
  { key: 'technical', title: 'Technical', href: '/technical-support-specialist', roles: r('TECHNICAL_SUPPORT_SPECIALIST', 'SUPPORT_MANAGER') },
  { key: 'billing', title: 'Billing Support', href: '/billing-support-specialist', roles: r('BILLING_SUPPORT_SPECIALIST', 'SUPPORT_MANAGER') },
  { key: 'trust-safety', title: 'Trust & Safety', href: '/trust-safety-specialist', roles: r('TRUST_SAFETY_SPECIALIST', 'SUPPORT_MANAGER') },
  { key: 'escalation', title: 'Escalations', href: '/escalation-manager', roles: r('ESCALATION_MANAGER', 'SUPPORT_MANAGER') },
  { key: 'customer-success', title: 'Customer Success', href: '/customer-success-manager', roles: r('CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_MANAGER') },
  { key: 'auditor', title: 'Support Audit', href: '/support-auditor', roles: r('SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_MANAGER') },
  { key: 'quality-auditor', title: 'Quality Audit', href: '/support-quality-auditor', roles: r('SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'SUPPORT_MANAGER') },
  { key: 'admin', title: 'Support Admin', href: '/support-admin', roles: ADMIN_OVERRIDE },
  { key: 'modules', title: 'All Modules', href: '/support-modules', roles: ALL_SUPPORT_ROLES },
];
