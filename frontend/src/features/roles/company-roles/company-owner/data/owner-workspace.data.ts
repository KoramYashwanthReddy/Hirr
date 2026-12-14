export const INVITABLE_COMPANY_ROLES = [
  { value: 'COMPANY_ADMIN', label: 'Company Admin' },
  { value: 'RECRUITER', label: 'Recruiter' },
  { value: 'HIRING_MANAGER', label: 'Hiring Manager' },
  { value: 'INTERVIEWER', label: 'Interviewer' },
] as const;

export const RECRUITMENT_VIEW_TITLES = {
  jobs: 'Company Jobs',
  applications: 'Applications',
  pipeline: 'Recruitment Pipeline',
  interviews: 'Interviews',
  calendar: 'Interview Calendar',
  candidates: 'Candidates',
  'talent-pool': 'Talent Pool',
} as const;

export const ORG_PROFILE_VIEW_TITLES = {
  'company-profile': 'Company Profile',
  profile: 'Profile Settings',
  settings: 'Profile Settings',
  security: 'Security & Active Sessions',
  'audit-logs': 'Audit Logs',
} as const;

export const BILLING_VIEW_TITLES = {
  'subscription-billing': 'Manage Subscription',
  'usage-limits': 'Usage & Quotas',
  invoices: 'Invoices',
  'tax-compliance': 'Tax & Compliance',
  ledger: 'Financial Ledger',
} as const;

export const REFERRAL_FINANCE_VIEW_TITLES = {
  'bounty-policies': 'Bounty Policies',
  'campaign-budget': 'Campaign Budget',
  'budget-reconciliation': 'Budget Reconciliation',
  'campaign-recovery': 'Campaign Recovery',
  contracts: 'Referral Contracts',
  exceptions: 'Budget Exceptions',
  'referral-funding': 'Referral Funding',
  'reward-distribution': 'Reward Distribution',
} as const;
