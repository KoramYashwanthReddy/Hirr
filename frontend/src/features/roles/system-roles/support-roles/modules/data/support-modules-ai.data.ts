import { SupportModuleConfig } from '../types/support-module.types';

const ADMIN_AND_MGR = ['SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];
const ALL_STAFF = ['SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_TEAM_LEAD', ...ADMIN_AND_MGR];

export const AI_MODULES: SupportModuleConfig[] = [
  {
    slug: 'support-agent-copilot', title: 'Support Agent Copilot & Reply Assistance',
    subtitle: 'AI-assisted draft replies, summarization & resolution suggestions', badgeText: 'CP',
    accentColor: '#38bdf8', pillText: 'Agent Copilot', activeNav: 'agent', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/tickets/agent?page=0&size=25',
  },
  {
    slug: 'support-ai-admin', title: 'AI Support Service Administration',
    subtitle: 'Model routing, prompt templates & AI service configuration', badgeText: 'AI',
    accentColor: '#c084fc', pillText: 'AI Admin', activeNav: 'admin',
    requiredRoles: ['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'],
    listEndpoint: '/api/v1/support/ai/models',
  },
  {
    slug: 'support-ai-governance', title: 'AI Governance & Confidence Thresholds',
    subtitle: 'Human-in-the-loop guardrails, safety policies & escalation gates', badgeText: 'AG',
    accentColor: '#f59e0b', pillText: 'AI Governance', activeNav: 'auditor',
    requiredRoles: ['SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/ai/governance/policies',
  },
  {
    slug: 'support-ai-triage', title: 'Intelligent Ticket Classification & Routing',
    subtitle: 'Automated intent classification, priority prediction & queue routing', badgeText: 'TR',
    accentColor: '#38bdf8', pillText: 'AI Triage', activeNav: 'lead', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/triage/queue',
  },
  {
    slug: 'support-copilot', title: 'AI Support Case Copilot',
    subtitle: 'Interactive case diagnostics, next-best-action & KB synthesis', badgeText: 'SC',
    accentColor: '#38bdf8', pillText: 'Case Copilot', activeNav: 'agent', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/tickets/agent?page=0&size=25',
  },
  {
    slug: 'support-knowledge-search', title: 'Natural-Language Knowledge Discovery',
    subtitle: 'Semantic KB search, article effectiveness & gap detection', badgeText: 'KB',
    accentColor: '#38bdf8', pillText: 'Knowledge Search', activeNav: 'agent', requiredRoles: ALL_STAFF,
    listEndpoint: '/api/v1/support/knowledge/articles',
  },
  {
    slug: 'support-automation-monitoring', title: 'Support Automation Monitoring',
    subtitle: 'Rule execution telemetry, trigger health & dead-letter alerts', badgeText: 'AM',
    accentColor: '#38bdf8', pillText: 'Automation Ops', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/monitoring/automations',
  },
  {
    slug: 'support-workflow-automation', title: 'Support Workflow Automation Rules',
    subtitle: 'Event-driven triggers, auto-assignment & SLA escalation macros', badgeText: 'WA',
    accentColor: '#a855f7', pillText: 'Workflow Rules', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/automation/rules',
  },
  {
    slug: 'support-workflow-verification', title: 'Role-by-Role Support Workflow Verification',
    subtitle: 'End-to-end support workflow certification & regression matrix', badgeText: 'WV',
    accentColor: '#34d399', pillText: 'Verification', activeNav: 'auditor',
    requiredRoles: ['SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/workflow-verification/runs',
  },
  {
    slug: 'support-quality-management', title: 'Support Quality Management & QA Forms',
    subtitle: 'QA evaluation rubrics, calibration reviews & coaching scores', badgeText: 'QM',
    accentColor: '#34d399', pillText: 'Quality Mgmt', activeNav: 'auditor',
    requiredRoles: ['SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR],
    summaryEndpoint: '/api/v1/support/quality/dashboard', listEndpoint: '/api/v1/support/quality/reviews',
  },
  {
    slug: 'support-notification-governance', title: 'Support Notification Governance',
    subtitle: 'Alert routing policies, quiet hours & delivery templates', badgeText: 'NG',
    accentColor: '#fbbf24', pillText: 'Notifications', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/notifications/policies',
  },
  {
    slug: 'support-external-integrations', title: 'Support External Integrations',
    subtitle: 'CRM, Jira, Slack & webhook connector health', badgeText: 'EI',
    accentColor: '#38bdf8', pillText: 'Integrations', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/integrations',
  },
];
