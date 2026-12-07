import { SupportModuleConfig } from '../types/support-module.types';

const ADMIN_AND_MGR = ['SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];
const SYS_ADMINS = ['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'];

export const INFRA_MODULES: SupportModuleConfig[] = [
  {
    slug: 'support-continuity', title: 'Support Business Continuity Console',
    subtitle: 'Failover readiness, regional redundancy & BCP drills', badgeText: 'BC',
    accentColor: '#f59e0b', pillText: 'Continuity', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/continuity/plans',
  },
  {
    slug: 'support-health-monitoring', title: 'Support Service Health Monitoring',
    subtitle: 'Real-time subsystem health checks & dependency probes', badgeText: 'HM',
    accentColor: '#34d399', pillText: 'Health Monitor', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/health-monitoring/status',
  },
  {
    slug: 'support-integration', title: 'Support Integration Testing Console',
    subtitle: 'End-to-end API, UI & inter-service contract verification', badgeText: 'IT',
    accentColor: '#38bdf8', pillText: 'Integration QA', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/integration-testing/runs',
  },
  {
    slug: 'support-job-operations', title: 'Support Background Job Operations',
    subtitle: 'Async worker queues, retry governance & DLQ recovery', badgeText: 'JB',
    accentColor: '#f59e0b', pillText: 'Job Operations', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/jobs',
  },
  {
    slug: 'support-load-recovery', title: 'Load Testing & Disaster Recovery',
    subtitle: 'Stress-test baselines, chaos verification & recovery drills', badgeText: 'LR',
    accentColor: '#ef4444', pillText: 'Load & DR', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/load-recovery/runs',
  },
  {
    slug: 'support-migration', title: 'Support Data Migration & Reconciliation',
    subtitle: 'Schema backfill status, parity checks & migration batches', badgeText: 'MG',
    accentColor: '#38bdf8', pillText: 'Data Migration', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/data-migration/batches',
  },
  {
    slug: 'support-orchestration', title: 'Support Service Orchestration',
    subtitle: 'Environment promotion, deployment gates & service mesh status', badgeText: 'OR',
    accentColor: '#a855f7', pillText: 'Orchestration', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/orchestration/deployments',
  },
  {
    slug: 'support-processing', title: 'Reliable Event Processing & Recovery',
    subtitle: 'Transactional outbox, inbox deduplication & dead-letter replay', badgeText: 'EV',
    accentColor: '#f59e0b', pillText: 'Event Processing', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/processing/events',
  },
  {
    slug: 'support-recovery', title: 'Backup & Disaster Recovery Verification',
    subtitle: 'Snapshot integrity, PITR restore drills & RPO/RTO posture', badgeText: 'DR',
    accentColor: '#f59e0b', pillText: 'Recovery', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/recovery/drills',
  },
  {
    slug: 'support-release', title: 'Release Governance & Rollback Safety',
    subtitle: 'Canary gates, feature flags & automated rollback readiness', badgeText: 'RL',
    accentColor: '#38bdf8', pillText: 'Release Ops', activeNav: 'admin', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/release-governance/releases',
  },
  {
    slug: 'support-roadmap-closure', title: 'Production Acceptance & Roadmap Closure',
    subtitle: 'Final release sign-off, readiness gates & milestone closure', badgeText: 'RC',
    accentColor: '#34d399', pillText: 'Release Closure', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/roadmap-closure/status',
  },
  {
    slug: 'support-sso', title: 'Enterprise SSO & Identity Provisioning',
    subtitle: 'SAML/OIDC federation, SCIM directory sync & SSO diagnostics', badgeText: 'SS',
    accentColor: '#38bdf8', pillText: 'SSO Console', activeNav: 'technical',
    requiredRoles: ['TECHNICAL_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/sso/summary',
  },
];
