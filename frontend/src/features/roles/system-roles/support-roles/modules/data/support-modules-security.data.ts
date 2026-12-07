import { SupportModuleConfig } from '../types/support-module.types';

const ADMIN_AND_MGR = ['SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];
const SYS_ADMINS = ['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'];
const AUDITORS = ['SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR];

export const SECURITY_MODULES: SupportModuleConfig[] = [
  {
    slug: 'support-accessibility', title: 'Support Accessibility Governance',
    subtitle: 'WCAG 2.2 AA compliance audits & assistive technology readiness', badgeText: 'A11Y',
    accentColor: '#a855f7', pillText: 'Accessibility', activeNav: 'auditor',
    requiredRoles: ['SUPPORT_QUALITY_AUDITOR', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/accessibility',
  },
  {
    slug: 'support-audit', title: 'Support Audit Platform',
    subtitle: 'Immutable audit trails & operational compliance verification', badgeText: 'AU',
    accentColor: '#34d399', pillText: 'Audit Platform', activeNav: 'auditor', requiredRoles: AUDITORS,
    listEndpoint: '/api/v1/support/audit-platform/events',
  },
  {
    slug: 'support-audit-reporting', title: 'Enterprise Audit Integrity & Compliance Reporting',
    subtitle: 'Cryptographic log verification & regulatory export reports', badgeText: 'AR',
    accentColor: '#34d399', pillText: 'Audit Reporting', activeNav: 'auditor', requiredRoles: AUDITORS,
    listEndpoint: '/api/v1/audit/reports',
  },
  {
    slug: 'support-compliance', title: 'Support Compliance Console',
    subtitle: 'SOC 2, ISO 27001 & GDPR operational control posture', badgeText: 'CM',
    accentColor: '#34d399', pillText: 'Compliance', activeNav: 'auditor', requiredRoles: AUDITORS,
    listEndpoint: '/api/v1/support/compliance/controls',
  },
  {
    slug: 'support-identity-security', title: 'Support Identity Security Dashboard',
    subtitle: 'Agent MFA, session posture & privileged access verification', badgeText: 'IS',
    accentColor: '#ef4444', pillText: 'Identity Security', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/iam-security/sessions',
  },
  {
    slug: 'support-privacy', title: 'Enterprise Data Privacy & Retention',
    subtitle: 'GDPR erasure requests, PII redaction & retention schedules', badgeText: 'PR',
    accentColor: '#ef4444', pillText: 'Data Privacy', activeNav: 'auditor', requiredRoles: AUDITORS,
    listEndpoint: '/api/v1/support/privacy/requests',
  },
  {
    slug: 'support-secrets-management', title: 'Secrets Management & Credential Rotation',
    subtitle: 'API key rotation schedules, vault health & token hygiene', badgeText: 'SM',
    accentColor: '#ef4444', pillText: 'Secrets Vault', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/secrets-management/rotations',
  },
  {
    slug: 'support-security', title: 'Support Security Posture Console',
    subtitle: 'Security controls, threat alerts & vulnerability posture', badgeText: 'SC',
    accentColor: '#ef4444', pillText: 'Security', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/security/posture',
  },
  {
    slug: 'support-security-operations', title: 'Support Security Operations (SecOps)',
    subtitle: 'Active security investigations, SIEM alerts & containment', badgeText: 'SO',
    accentColor: '#ef4444', pillText: 'SecOps', activeNav: 'trust-safety',
    requiredRoles: ['TRUST_SAFETY_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/security-operations/alerts',
  },
  {
    slug: 'support-security-protection', title: 'Support Security Protection & WAF',
    subtitle: 'Rate limiting, abuse mitigation & DDoS protection rules', badgeText: 'SP',
    accentColor: '#ef4444', pillText: 'Protection', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/security-protection/rules',
  },
  {
    slug: 'support-supply-chain', title: 'Software Supply-Chain & Dependency Security',
    subtitle: 'SBOM inventory, CVE advisories & dependency verification', badgeText: 'SC',
    accentColor: '#f59e0b', pillText: 'Supply Chain', activeNav: 'admin', requiredRoles: SYS_ADMINS,
    listEndpoint: '/api/v1/support/supply-chain/findings',
  },
  {
    slug: 'support-tenant-security', title: 'Tenant Isolation & Cross-Company Security',
    subtitle: 'Multi-tenant boundary checks, access audits & isolation posture', badgeText: 'TS',
    accentColor: '#ef4444', pillText: 'Tenant Security', activeNav: 'auditor', requiredRoles: AUDITORS,
    listEndpoint: '/api/v1/support/tenant-security/checks',
  },
];
