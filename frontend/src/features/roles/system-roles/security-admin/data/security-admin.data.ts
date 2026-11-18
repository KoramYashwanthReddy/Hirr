import { SecurityThreatData } from '../types/security-admin.types';

export const DEFAULT_SECURITY_DATA: SecurityThreatData = {
  threatLevel: 'LOW',
  activeIncidentsCount: 0,
  mfaEnforcementPct: 100,
  failedLoginsLastHour: 2,
  blockedIpAddressesCount: 14,
  certificatesValidCount: 8,
  recentSecurityEvents: [
    {
      id: 'SEC-101',
      type: 'ADMIN_SESSION_ELEVATION',
      severity: 'LOW',
      target: 'admin@hyrrapp.com',
      ipAddress: '127.0.0.1',
      timestamp: '10 mins ago',
      status: 'RESOLVED',
    },
    {
      id: 'SEC-102',
      type: 'IP_GEO_MISMATCH_CHALLENGE',
      severity: 'MEDIUM',
      target: '198.51.100.4',
      ipAddress: '198.51.100.4',
      timestamp: '34 mins ago',
      status: 'INVESTIGATING',
    },
    {
      id: 'SEC-103',
      type: 'MFA_DEVICE_ATTESTED',
      severity: 'LOW',
      target: 'sec-admin@hyrrapp.com',
      ipAddress: '10.0.4.12',
      timestamp: '1 hour ago',
      status: 'RESOLVED',
    },
  ],
  privilegedPolicies: [
    { roleName: 'SUPER_ADMIN', mfaRequired: true, maxSessionHours: 2, ipRestrictionEnabled: true, activeSessionsCount: 1 },
    { roleName: 'SYSTEM_ADMIN', mfaRequired: true, maxSessionHours: 4, ipRestrictionEnabled: true, activeSessionsCount: 1 },
    { roleName: 'SECURITY_ADMIN', mfaRequired: true, maxSessionHours: 2, ipRestrictionEnabled: true, activeSessionsCount: 1 },
    { roleName: 'COMPLIANCE_ADMIN', mfaRequired: true, maxSessionHours: 8, ipRestrictionEnabled: false, activeSessionsCount: 0 },
    { roleName: 'AUDIT_ADMIN', mfaRequired: true, maxSessionHours: 8, ipRestrictionEnabled: false, activeSessionsCount: 0 },
    { roleName: 'FINANCE_ADMIN', mfaRequired: true, maxSessionHours: 4, ipRestrictionEnabled: false, activeSessionsCount: 0 },
  ],
  cryptographicKeys: [
    { keyId: 'KEY-JWT-HS512-2026', algorithm: 'HS512', purpose: 'User & Admin Bearer Token Signing', daysUntilExpiry: 45, status: 'ACTIVE' },
    { keyId: 'KEY-AUDIT-HMAC-2026', algorithm: 'HMAC-SHA256', purpose: 'Immutable Audit Journal Attestation', daysUntilExpiry: 120, status: 'ACTIVE' },
    { keyId: 'KEY-ENCRYPT-AES256', algorithm: 'AES-256-GCM', purpose: 'PII Field & Secret Storage Encryption', daysUntilExpiry: 310, status: 'ACTIVE' },
  ],
};
