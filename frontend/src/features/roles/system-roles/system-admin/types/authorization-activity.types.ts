export interface AuthorizationActivity {
  companyId: number | null;
  fromTime: string;
  toTime: string;
  coverageStatus: 'INSUFFICIENT_DATA' | 'AUDIT_EVENTS_ONLY';
  recordedAuthorizationEvents: number;
  allowed: number;
  denied: number;
  other: number;
  latestRecordedAt: string | null;
  outcomes: { outcome: string; count: number }[];
  daily: { day: string; allowed: number; denied: number; other: number }[];
  sources: { sourceComponent: string; count: number }[];
}
