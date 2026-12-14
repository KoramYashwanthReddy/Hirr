import { CompanyNavGroup } from '../types/company-common.types';

export const COMPANY_OWNER_NAV_GROUPS: CompanyNavGroup[] = [
  {
    title: 'Overview',
    items: [
      { id: 'dashboard', label: 'Dashboard', path: '/app/company-owner/dashboard/', iconKey: 'dashboard' },
      { id: 'intelligence', label: 'Intelligence', path: '/app/company-owner/intelligence/', iconKey: 'sparkles' },
      { id: 'analytics', label: 'Analytics', path: '/app/company-owner/analytics/', iconKey: 'chart' },
    ],
  },
  {
    title: 'Recruitment',
    items: [
      { id: 'jobs', label: 'Jobs', path: '/app/company-owner/recruitment/jobs/', iconKey: 'briefcase' },
      { id: 'applications', label: 'Applications', path: '/app/company-owner/recruitment/applications/', iconKey: 'file' },
      { id: 'pipeline', label: 'Pipeline', path: '/app/company-owner/recruitment/pipeline/', iconKey: 'layers' },
      { id: 'interviews', label: 'Interviews', path: '/app/company-owner/recruitment/interviews/', iconKey: 'clock' },
      { id: 'calendar', label: 'Calendar', path: '/app/company-owner/calendar/', iconKey: 'calendar' },
      { id: 'candidates', label: 'Candidates', path: '/app/company-owner/recruitment/candidates/', iconKey: 'users' },
      { id: 'talent-pool', label: 'Talent Pool', path: '/app/company-owner/recruitment/talent-pool/', iconKey: 'layers' },
    ],
  },
  {
    title: 'Organization',
    items: [
      { id: 'team-invitations', label: 'Team & Invitations', path: '/app/company-owner/organization/team-invitations/', iconKey: 'users' },
      { id: 'departments', label: 'Departments', path: '/app/company-owner/organization/departments/', iconKey: 'grid' },
      { id: 'roles-permissions', label: 'Roles & Permissions', path: '/app/company-owner/organization/roles-permissions/', iconKey: 'shield' },
      { id: 'company-profile', label: 'Company Profile', path: '/app/company-owner/organization/company-profile/', iconKey: 'building' },
      { id: 'access-governance', label: 'Access Governance', path: '/company-owner/access-governance', iconKey: 'shield' },
      { id: 'custom-roles', label: 'Custom Roles', path: '/company-owner/custom-roles', iconKey: 'key' },
      { id: 'org-governance', label: 'Org Governance', path: '/company-owner/org-governance', iconKey: 'building' },
    ],
  },
  {
    title: 'Billing & Finance',
    items: [
      { id: 'subscription-billing', label: 'Manage Subscription', path: '/app/company-owner/business/subscription-billing/', iconKey: 'card' },
      { id: 'usage-limits', label: 'Usage & Quotas', path: '/app/company-owner/business/usage-limits/', iconKey: 'gauge' },
      { id: 'invoices', label: 'Invoices', path: '/app/company-owner/business/invoices/', iconKey: 'receipt' },
      { id: 'tax-compliance', label: 'Tax & Compliance', path: '/app/company-owner/business/tax-compliance/', iconKey: 'shield' },
      { id: 'ledger', label: 'Financial Ledger', path: '/app/company-owner/business/ledger/', iconKey: 'wallet' },
    ],
  },
  {
    title: 'Referrals & Budgets',
    items: [
      { id: 'referral-funding', label: 'Referral Funding', path: '/app/company-owner/business/referral-funding/', iconKey: 'wallet' },
      { id: 'campaign-budget', label: 'Campaign Budget', path: '/app/company-owner/business/campaign-budget/', iconKey: 'chart' },
      { id: 'bounty-policies', label: 'Bounty Policies', path: '/app/company-owner/business/bounty-policies/', iconKey: 'shield' },
      { id: 'reward-distribution', label: 'Reward Distribution', path: '/app/company-owner/business/reward-distribution/', iconKey: 'sparkles' },
      { id: 'budget-reconciliation', label: 'Budget Reconciliation', path: '/app/company-owner/business/budget-reconciliation/', iconKey: 'receipt' },
      { id: 'campaign-recovery', label: 'Campaign Recovery', path: '/app/company-owner/business/campaign-recovery/', iconKey: 'refresh' },
      { id: 'contracts', label: 'Contracts', path: '/app/company-owner/business/contracts/', iconKey: 'file' },
      { id: 'exceptions', label: 'Exceptions', path: '/app/company-owner/business/exceptions/', iconKey: 'alert' },
    ],
  },
  {
    title: 'Security & Integrations',
    items: [
      { id: 'security', label: 'Security & Sessions', path: '/app/company-owner/security/', iconKey: 'lock' },
      { id: 'audit-logs', label: 'Audit Logs', path: '/app/company-owner/audit-logs/', iconKey: 'file' },
      { id: 'integrations', label: 'Integrations', path: '/app/company-owner/integrations/', iconKey: 'plug' },
      { id: 'notifications', label: 'Notifications', path: '/app/company-owner/notifications/', iconKey: 'sparkles' },
    ],
  },
];
