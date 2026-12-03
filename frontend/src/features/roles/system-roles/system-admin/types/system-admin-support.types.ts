// Enterprise System Admin Support Types (MNC Grade)

export type SupportTabId =
  | 'command-center'
  | 'tickets'
  | 'triage'
  | 'escalations'
  | 'sla'
  | 'teams'
  | 'knowledge'
  | 'copilot'
  | 'audit';

export type TicketPriority = 'P1_CRITICAL' | 'P2_HIGH' | 'P3_MEDIUM' | 'P4_LOW';
export type TicketStatus = 'NEW' | 'TRIAGED' | 'IN_PROGRESS' | 'WAITING_ON_CUSTOMER' | 'ESCALATED' | 'RESOLVED' | 'CLOSED';
export type TicketChannel = 'EMAIL' | 'PORTAL' | 'LIVE_CHAT' | 'API_WEBHOOK' | 'PHONE' | 'INTERNAL_SLACK';
export type SupportTier = 'TIER_1_FRONTLINE' | 'TIER_2_TECHNICAL' | 'TIER_3_ENGINEERING' | 'BILLING_SPECIALIST' | 'SECURITY_INCIDENT';

export interface SupportTicket {
  id: string;
  referenceNumber: string;
  subject: string;
  customerName: string;
  customerEmail: string;
  companyName: string;
  companyId?: string;
  priority: TicketPriority;
  status: TicketStatus;
  channel: TicketChannel;
  tier: SupportTier;
  assignedAgent?: string;
  assignedTeam: string;
  category: string;
  createdAt: string;
  updatedAt: string;
  firstResponseDue: string;
  resolutionDue: string;
  firstResponseBreached: boolean;
  resolutionBreached: boolean;
  csatScore?: number;
  sentimentScore: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE' | 'URGENT';
  tags: string[];
  description: string;
  messagesCount: number;
  internalNotesCount: number;
}

export interface TicketMessage {
  id: string;
  senderName: string;
  senderRole: 'CUSTOMER' | 'AGENT' | 'SYSTEM' | 'AI_COPILOT';
  senderAvatar?: string;
  content: string;
  timestamp: string;
  isInternalNote: boolean;
  attachments?: Array<{ name: string; size: string; url: string }>;
}

export interface SupportKpis {
  totalOpenTickets: number;
  p1CriticalIncidents: number;
  slaCompliancePercentage: number;
  mttrMinutes: number;
  firstContactResolutionRate: number;
  csatAverage: number;
  activeAgentsOnline: number;
  totalAgentsCapacity: number;
  unassignedQueueCount: number;
  escalatedToEngineering: number;
}

export interface SlaPolicy {
  id: string;
  name: string;
  tierName: 'ENTERPRISE_DIAMOND' | 'PLATINUM' | 'GOLD' | 'STANDARD';
  p1ResponseTimeMinutes: number;
  p1ResolveTimeMinutes: number;
  p2ResponseTimeMinutes: number;
  p2ResolveTimeMinutes: number;
  p3ResponseTimeMinutes: number;
  p3ResolveTimeMinutes: number;
  businessHoursSchedule: '24x7x365' | '24x5_WEEKDAY' | 'BUSINESS_8x5';
  activeTenantsCount: number;
  complianceRate: number;
  autoEscalateOnBreach: boolean;
}

export interface TriageRule {
  id: string;
  name: string;
  executionOrder: number;
  isEnabled: boolean;
  conditionCriteria: string;
  actionRouting: {
    targetTier: SupportTier;
    targetTeam: string;
    autoAssignPriority: TicketPriority;
    autoTags: string[];
  };
  matchedCount30d: number;
}

export interface MajorIncident {
  id: string;
  incidentNumber: string;
  title: string;
  severity: 'P1_CRITICAL' | 'P2_MAJOR';
  status: 'INVESTIGATING' | 'IDENTIFIED' | 'MITIGATING' | 'RESOLVED' | 'POST_MORTEM';
  commanderName: string;
  affectedServices: string[];
  impactedEnterpriseTenants: number;
  warRoomBridgeUrl: string;
  startedAt: string;
  targetResolutionAt: string;
  rootCauseSummary?: string;
  updatesCount: number;
}

export interface SupportAgent {
  id: string;
  fullName: string;
  email: string;
  role: string;
  tier: SupportTier;
  team: string;
  status: 'ONLINE' | 'BUSY' | 'AWAY' | 'OFFLINE';
  activeTicketsCount: number;
  maxCapacity: number;
  resolvedTodayCount: number;
  csatScore: number;
  specialization: string[];
}

export interface KnowledgeMacro {
  id: string;
  title: string;
  shortcut: string;
  category: 'BILLING' | 'AUTHENTICATION' | 'API_INTEGRATIONS' | 'DATA_PRIVACY' | 'INCIDENT_RESPONSE';
  content: string;
  usageCount: number;
  lastUsedAt: string;
  tierAccess: SupportTier[];
}

export interface SupportAuditRecord {
  id: string;
  ticketReference: string;
  action: string;
  performedBy: string;
  actorRole: string;
  timestamp: string;
  ipAddress: string;
  sha256Hash: string;
  piiRedacted: boolean;
  details: string;
}

export interface CopilotRecommendation {
  ticketId: string;
  suggestedCategory: string;
  detectedSentiment: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE' | 'URGENT';
  suggestedPriority: TicketPriority;
  suggestedMacroId?: string;
  draftResponse: string;
  confidenceScore: number;
  keyPhrases: string[];
}
