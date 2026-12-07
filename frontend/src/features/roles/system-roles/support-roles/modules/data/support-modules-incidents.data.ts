import { SupportModuleConfig } from '../types/support-module.types';

const ADMIN_AND_MGR = ['SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];
const ALL_STAFF = ['SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_TEAM_LEAD', ...ADMIN_AND_MGR];

export const INCIDENTS_MODULES: SupportModuleConfig[] = [
  {
    slug: 'incident-communications', title: 'Incident Communications & Service Status',
    subtitle: 'Public & internal incident broadcasts and subscriber updates', badgeText: 'IC',
    accentColor: '#38bdf8', pillText: 'Service Status', activeNav: 'escalation', requiredRoles: ALL_STAFF,
    summaryEndpoint: '/api/v1/support/incident-communications/metrics', listEndpoint: '/api/v1/support/incident-communications',
  },
  {
    slug: 'incident-reviews', title: 'Post-Incident Reviews & Root Cause Reports',
    subtitle: 'RCA documentation, blameless postmortems & preventive actions', badgeText: 'IR',
    accentColor: '#f59e0b', pillText: 'Post-Incident RCA', activeNav: 'escalation', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/incident-reviews',
  },
  {
    slug: 'major-incident', title: 'Major Incident Management',
    subtitle: 'SEV-1/SEV-2 command bridge, impact metrics & recovery coordination', badgeText: 'MI',
    accentColor: '#ef4444', pillText: 'Major Incident Hub', activeNav: 'escalation',
    requiredRoles: ['ESCALATION_MANAGER', ...ADMIN_AND_MGR],
    summaryEndpoint: '/api/v1/support/major-incidents/impact-metrics', listEndpoint: '/api/v1/support/major-incidents',
  },
  {
    slug: 'omnichannel-support', title: 'Omnichannel Support Continuity',
    subtitle: 'Cross-channel conversation stitching across email, chat & portal', badgeText: 'OC',
    accentColor: '#38bdf8', pillText: 'Omnichannel Hub', activeNav: 'agent', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/omnichannel/conversations',
  },
  {
    slug: 'self-service-portal', title: 'Customer Self-Service Portal & KB',
    subtitle: 'Guided troubleshooting, knowledge articles & deflection flows', badgeText: 'SS',
    accentColor: '#34d399', pillText: 'Self-Service', activeNav: 'agent', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/self-service-portal/articles',
  },
  {
    slug: 'support-acceptance', title: 'Support Acceptance Testing',
    subtitle: 'Release acceptance criteria & verification sign-offs', badgeText: 'AT',
    accentColor: '#38bdf8', pillText: 'Acceptance QA', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/acceptance-testing',
  },
  {
    slug: 'support-incidents', title: 'Support Incident Response Console',
    subtitle: 'Active operational incidents & triage runbooks', badgeText: 'IN',
    accentColor: '#ef4444', pillText: 'Incident Ops', activeNav: 'escalation', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/incidents',
  },
  {
    slug: 'support-operations', title: 'Production Operations & Incident Runbooks',
    subtitle: 'Operational runbooks, shift handovers & production playbooks', badgeText: 'OP',
    accentColor: '#38bdf8', pillText: 'Operations', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/operations/runbooks',
  },
  {
    slug: 'support-delivery', title: 'Support Delivery & Channel Operations',
    subtitle: 'Outbound email, webhook & notification delivery reliability', badgeText: 'DL',
    accentColor: '#38bdf8', pillText: 'Delivery Ops', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/delivery/status',
  },
  {
    slug: 'support-contracts', title: 'Support Contract Governance',
    subtitle: 'Enterprise SLA commitments, support tiers & entitlement bounds', badgeText: 'CT',
    accentColor: '#38bdf8', pillText: 'Contracts', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/contract-governance/contracts',
  },
  {
    slug: 'support-financial', title: 'Support Financial & Refund Governance',
    subtitle: 'Refund exposure, credit issuance limits & ledger reconciliation', badgeText: 'FN',
    accentColor: '#34d399', pillText: 'Financial Ops', activeNav: 'billing',
    requiredRoles: ['BILLING_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/financial/summary',
  },
  {
    slug: 'support-improvement-coaching', title: 'Quality Improvement & Agent Coaching',
    subtitle: 'Coaching plans, QA feedback loops & skill development', badgeText: 'CO',
    accentColor: '#fbbf24', pillText: 'Coaching', activeNav: 'lead',
    requiredRoles: ['SUPPORT_TEAM_LEAD', 'SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/improvement/plans',
  },
];
