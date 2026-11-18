export type ThreatSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type IncidentStatus = 'ACTIVE' | 'INVESTIGATING' | 'QUARANTINED' | 'RESOLVED';

export interface SecurityIncidentItem {
  id: string;
  type: string;
  severity: ThreatSeverity;
  target: string;
  ipAddress: string;
  timestamp: string;
  status: IncidentStatus;
}

export interface PrivilegedPolicyItem {
  roleName: string;
  mfaRequired: boolean;
  maxSessionHours: number;
  ipRestrictionEnabled: boolean;
  activeSessionsCount: number;
}

export interface CryptographicKeyInfo {
  keyId: string;
  algorithm: string;
  purpose: string;
  daysUntilExpiry: number;
  status: 'ACTIVE' | 'ROTATING' | 'REVOKED';
}

export interface SecurityThreatData {
  threatLevel: 'LOW' | 'ELEVATED' | 'HIGH' | 'DEFCON_1';
  activeIncidentsCount: number;
  mfaEnforcementPct: number;
  failedLoginsLastHour: number;
  blockedIpAddressesCount: number;
  certificatesValidCount: number;
  recentSecurityEvents: SecurityIncidentItem[];
  privilegedPolicies: PrivilegedPolicyItem[];
  cryptographicKeys: CryptographicKeyInfo[];
}

export interface SecurityOperationResult {
  action: string;
  success: boolean;
  message: string;
  timestamp: string;
  auditHash: string;
}
