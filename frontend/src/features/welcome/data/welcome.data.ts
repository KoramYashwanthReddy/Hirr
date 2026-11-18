import { WelcomeRoleConfig } from '../types/welcome.types';

export const ROLE_WELCOME_CONFIGS: Record<string, WelcomeRoleConfig> = {
  SUPER_ADMIN: {
    role: 'SUPER_ADMIN',
    roleBadge: 'Platform Super Administrator',
    headline: 'Executive Cluster & Governance Console',
    description: 'You have full global control over platform security, tenant isolation, and infrastructure compliance.',
    defaultPath: '/app/superadmin/',
    highlights: [
      { title: 'Global Identity & RBAC', description: 'Monitor multi-tenant access, 2FA enforcement, and security policies.', iconName: 'shield' },
      { title: 'Cluster Infrastructure', description: 'Inspect health telemetry, background job queues, and distributed workers.', iconName: 'zap' },
      { title: 'Cryptographic Audit', description: 'Access tamper-proof hash chains and SOC-2 Type II audit ledgers.', iconName: 'bar-chart' },
    ],
  },
  ADMIN: {
    role: 'ADMIN',
    roleBadge: 'System Administrator',
    headline: 'Platform Operations & User Management',
    description: 'Manage users, organization onboarding, third-party integrations, and automated communications.',
    defaultPath: '/app/admin/',
    highlights: [
      { title: 'User Governance', description: 'Provision enterprise seats, verify identities, and review activity logs.', iconName: 'users' },
      { title: 'Integrations Hub', description: 'Configure ATS connectors, webhook endpoints, and corporate SSO.', iconName: 'settings' },
      { title: 'Security Policies', description: 'Enforce session timeouts, IP whitelisting, and credential controls.', iconName: 'shield' },
    ],
  },
  COMPANY_OWNER: {
    role: 'COMPANY_OWNER',
    roleBadge: 'Organization Owner',
    headline: 'Company Talent Headquarters',
    description: 'Oversee corporate recruiting pipelines, team allocation, subscription tiers, and hiring performance.',
    defaultPath: '/app/company-owner/dashboard/dashboard.html',
    highlights: [
      { title: 'Hiring Pipelines', description: 'Track talent requisitions from application through final offer dispatch.', iconName: 'briefcase' },
      { title: 'Team Seat Management', description: 'Invite recruiters, hiring managers, and interviewers with granular roles.', iconName: 'users' },
      { title: 'Billing & Entitlements', description: 'Manage corporate subscription, active licenses, and candidate volume.', iconName: 'award' },
    ],
  },
  COMPANY_ADMIN: {
    role: 'COMPANY_ADMIN',
    roleBadge: 'Company Administrator',
    headline: 'Recruitment Operations Center',
    description: 'Lead recruitment workflows, manage requisition approvals, and coordinate hiring team schedules.',
    defaultPath: '/app/company-admin/',
    highlights: [
      { title: 'Requisition Approvals', description: 'Review and greenlight new positions with team compensation limits.', iconName: 'briefcase' },
      { title: 'Talent Sourcing', description: 'Search verified talent pools with automated AI competency scoring.', iconName: 'zap' },
      { title: 'Team Analytics', description: 'Monitor stage conversion velocities, offer acceptance rates, and SLAs.', iconName: 'bar-chart' },
    ],
  },
  RECRUITER: {
    role: 'RECRUITER',
    roleBadge: 'Talent Acquisition Partner',
    headline: 'Candidate Pipeline & Sourcing Hub',
    description: 'Source top candidates, screen incoming applications, and orchestrate interview feedback loops.',
    defaultPath: '/app/recruiter/',
    highlights: [
      { title: 'Active Applications', description: 'Screen candidates with automated resume parsing and match telemetry.', iconName: 'briefcase' },
      { title: 'Interview Scheduling', description: 'Sync calendar slots, book interview rounds, and assign scorecards.', iconName: 'users' },
      { title: 'Offer Management', description: 'Draft, verify, and dispatch digital offers with audit verification.', iconName: 'award' },
    ],
  },
  USER: {
    role: 'USER',
    roleBadge: 'Candidate & Career Seeker',
    headline: 'Your Career Command Center',
    description: 'Track job applications in real time, benchmark skills, and discover high-alignment opportunities.',
    defaultPath: '/app/user/',
    highlights: [
      { title: 'Application Ledger', description: 'Know where every submission stands from first review to offer dispatch.', iconName: 'briefcase' },
      { title: 'Resume Intelligence', description: 'Optimize your CV against hiring criteria with instant score diagnostics.', iconName: 'zap' },
      { title: 'Curated Opportunities', description: 'Explore verified roles with transparent compensation and team metrics.', iconName: 'award' },
    ],
  },
  SUPPORT_AGENT: {
    role: 'SUPPORT_AGENT',
    roleBadge: 'Support Operations Specialist',
    headline: 'Enterprise Support Command Center',
    description: 'Resolve customer inquiries, coordinate escalations, and manage SLA telemetry across support queues.',
    defaultPath: '/app/support-agent/',
    highlights: [
      { title: 'Ticket Workload', description: 'Triage, claim, and resolve customer support tickets across queues.', iconName: 'briefcase' },
      { title: 'Escalation Engine', description: 'Route complex technical or billing issues to specialized tier 2 teams.', iconName: 'zap' },
      { title: 'SLA Telemetry', description: 'Monitor first-response and resolution velocities in real time.', iconName: 'bar-chart' },
    ],
  },
};

export const DEFAULT_WELCOME_CONFIG: WelcomeRoleConfig = ROLE_WELCOME_CONFIGS.USER;
