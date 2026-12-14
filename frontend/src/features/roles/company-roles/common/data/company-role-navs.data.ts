import { CompanyNavGroup } from '../types/company-common.types';

export const COMPANY_ADMIN_NAV_GROUPS: CompanyNavGroup[] = [
  {
    title: 'Overview',
    items: [
      { id: 'dashboard', label: 'Dashboard', path: '/app/company-admin/dashboard/', iconKey: 'dashboard' },
      { id: 'intelligence', label: 'Intelligence', path: '/app/company-admin/intelligence/', iconKey: 'sparkles' },
      { id: 'reports', label: 'Reports & Analytics', path: '/app/company-admin/reports/', iconKey: 'chart' },
    ],
  },
  {
    title: 'Recruitment',
    items: [
      { id: 'jobs', label: 'Jobs', path: '/app/company-admin/jobs/', iconKey: 'briefcase' },
      { id: 'applications', label: 'Applications', path: '/app/company-admin/applications/', iconKey: 'file' },
      { id: 'pipeline', label: 'Pipeline', path: '/app/company-admin/pipeline/', iconKey: 'layers' },
      { id: 'interviews', label: 'Interviews', path: '/app/company-admin/interviews/', iconKey: 'clock' },
      { id: 'calendar', label: 'Calendar', path: '/app/company-admin/calendar/', iconKey: 'calendar' },
    ],
  },
  {
    title: 'Organization & Governance',
    items: [
      { id: 'team', label: 'Team & Invitations', path: '/app/company-admin/team/', iconKey: 'users' },
      { id: 'access-governance', label: 'Access Governance', path: '/app/company-admin/access-governance/', iconKey: 'shield' },
      { id: 'custom-roles', label: 'Custom Roles', path: '/app/company-admin/custom-roles/', iconKey: 'key' },
      { id: 'org-governance', label: 'Org Governance', path: '/app/company-admin/org-governance/', iconKey: 'building' },
      { id: 'audit', label: 'Audit Logs', path: '/app/company-admin/audit/', iconKey: 'file' },
    ],
  },
  {
    title: 'Account',
    items: [
      { id: 'profile', label: 'Company Profile', path: '/app/company-admin/profile/', iconKey: 'building' },
      { id: 'notifications', label: 'Notifications', path: '/app/company-admin/notifications/', iconKey: 'sparkles' },
      { id: 'settings', label: 'Settings', path: '/app/company-admin/settings/', iconKey: 'settings' },
    ],
  },
];

export const HIRING_MANAGER_NAV_GROUPS: CompanyNavGroup[] = [
  {
    title: 'Overview',
    items: [
      { id: 'dashboard', label: 'Dashboard', path: '/app/hiring-manager/dashboard/', iconKey: 'dashboard' },
      { id: 'reports', label: 'Reports', path: '/app/hiring-manager/reports/', iconKey: 'chart' },
    ],
  },
  {
    title: 'Hiring & Requisitions',
    items: [
      { id: 'jobs', label: 'Jobs & Requisitions', path: '/app/hiring-manager/jobs/', iconKey: 'briefcase' },
      { id: 'pipeline', label: 'Pipeline', path: '/app/hiring-manager/pipeline/', iconKey: 'layers' },
      { id: 'candidates', label: 'Candidates', path: '/app/hiring-manager/candidates/', iconKey: 'users' },
      { id: 'interviews', label: 'Interviews', path: '/app/hiring-manager/interviews/', iconKey: 'clock' },
      { id: 'decisions', label: 'Hiring Decisions', path: '/app/hiring-manager/decisions/', iconKey: 'shield' },
      { id: 'calendar', label: 'Calendar', path: '/app/hiring-manager/calendar/', iconKey: 'calendar' },
    ],
  },
  {
    title: 'Workspace',
    items: [
      { id: 'notifications', label: 'Notifications', path: '/app/hiring-manager/notifications/', iconKey: 'sparkles' },
      { id: 'support', label: 'Support', path: '/app/hiring-manager/support/', iconKey: 'lifeBuoy' },
      { id: 'profile', label: 'Profile', path: '/app/hiring-manager/profile/', iconKey: 'user' },
      { id: 'settings', label: 'Settings', path: '/app/hiring-manager/settings/', iconKey: 'settings' },
    ],
  },
];

export const INTERVIEWER_NAV_GROUPS: CompanyNavGroup[] = [
  {
    title: 'Overview',
    items: [
      { id: 'dashboard', label: 'Dashboard', path: '/app/interviewer/dashboard/', iconKey: 'dashboard' },
      { id: 'calendar', label: 'Calendar', path: '/app/interviewer/calendar/', iconKey: 'calendar' },
    ],
  },
  {
    title: 'Interviews & Evaluations',
    items: [
      { id: 'interviews', label: 'My Interviews', path: '/app/interviewer/interviews/', iconKey: 'clock' },
      { id: 'pipeline', label: 'Pipeline', path: '/app/interviewer/pipeline/', iconKey: 'layers' },
      { id: 'evaluations', label: 'Evaluations', path: '/app/interviewer/evaluations/', iconKey: 'file' },
      { id: 'candidates', label: 'Candidates', path: '/app/interviewer/candidates/', iconKey: 'users' },
    ],
  },
  {
    title: 'Workspace',
    items: [
      { id: 'notifications', label: 'Notifications', path: '/app/interviewer/notifications/', iconKey: 'sparkles' },
      { id: 'profile', label: 'Profile', path: '/app/interviewer/profile/', iconKey: 'user' },
      { id: 'settings', label: 'Settings', path: '/app/interviewer/settings/', iconKey: 'settings' },
    ],
  },
];

export const RECRUITER_NAV_GROUPS: CompanyNavGroup[] = [
  {
    title: 'Overview',
    items: [
      { id: 'dashboard', label: 'Dashboard', path: '/app/recruiter/dashboard/', iconKey: 'dashboard' },
      { id: 'analytics', label: 'Analytics', path: '/app/recruiter/analytics/', iconKey: 'chart' },
      { id: 'tasks', label: 'Tasks', path: '/app/recruiter/tasks/', iconKey: 'clock' },
    ],
  },
  {
    title: 'Recruitment Pipeline',
    items: [
      { id: 'jobs', label: 'Jobs', path: '/app/recruiter/jobs/', iconKey: 'briefcase' },
      { id: 'applications', label: 'Applications', path: '/app/recruiter/applications/', iconKey: 'file' },
      { id: 'pipeline', label: 'Pipeline', path: '/app/recruiter/pipeline/', iconKey: 'layers' },
      { id: 'candidates', label: 'Candidates', path: '/app/recruiter/candidates/', iconKey: 'users' },
      { id: 'talent-pools', label: 'Talent Pools', path: '/app/recruiter/talent-pools/', iconKey: 'grid' },
      { id: 'screening', label: 'Screening', path: '/app/recruiter/screening/', iconKey: 'shield' },
    ],
  },
  {
    title: 'Interviews & Offers',
    items: [
      { id: 'interviews', label: 'Interviews', path: '/app/recruiter/interviews/', iconKey: 'clock' },
      { id: 'calendar', label: 'Calendar', path: '/app/recruiter/calendar/', iconKey: 'calendar' },
      { id: 'feedback', label: 'Feedback', path: '/app/recruiter/feedback/', iconKey: 'file' },
      { id: 'decisions', label: 'Decisions', path: '/app/recruiter/decisions/', iconKey: 'shield' },
      { id: 'offers', label: 'Offers', path: '/app/recruiter/offers/', iconKey: 'sparkles' },
      { id: 'calibration', label: 'Calibration', path: '/app/recruiter/calibration/', iconKey: 'gauge' },
    ],
  },
  {
    title: 'Operations & Account',
    items: [
      { id: 'communications', label: 'Communications', path: '/app/recruiter/communications/', iconKey: 'file' },
      { id: 'referrals', label: 'Referrals', path: '/app/recruiter/referrals/', iconKey: 'wallet' },
      { id: 'workflows', label: 'Workflows', path: '/app/recruiter/workflows/', iconKey: 'refresh' },
      { id: 'notifications', label: 'Notifications', path: '/app/recruiter/notifications/', iconKey: 'sparkles' },
      { id: 'profile', label: 'Profile', path: '/app/recruiter/profile/', iconKey: 'user' },
      { id: 'settings', label: 'Settings', path: '/app/recruiter/settings/', iconKey: 'settings' },
    ],
  },
];
