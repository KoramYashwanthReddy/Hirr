import {
  SupportTicket,
  SupportKpis,
  SlaPolicy,
  TriageRule,
  MajorIncident,
  SupportAgent,
  KnowledgeMacro,
  SupportAuditRecord,
  TicketMessage,
} from '../types/system-admin-support.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { mapBackendTicket } from './system-admin-support.mappers';

export const systemAdminSupportApiPart3 = {
  async assignTicket(reference: string, agentName: string, team: string): Promise<SupportTicket | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/support/tickets/${reference}/assignment`, h, {
        method: 'POST',
        body: JSON.stringify({
          assignedAgentName: agentName,
          assignedTeamName: team,
        }),
      });
      const json = await res?.json().catch(() => null);
      const updated = json?.data || json;
      if (updated && (updated.id || updated.publicReference)) {
        return mapBackendTicket(updated);
      }
    } catch {}
    return null;
  },

  async addTicketMessage(ticketRef: string, content: string, isInternalNote: boolean): Promise<TicketMessage> {
    const h = await ensureAdminAuthHeaders();
    const endpoint = isInternalNote
      ? `/api/v1/support/tickets/${ticketRef}/internal-notes`
      : `/api/v1/support/tickets/${ticketRef}/conversation`;

    const body = isInternalNote ? JSON.stringify({ note: content }) : JSON.stringify({ message: content });

    const res = await adminFetch(endpoint, h, {
      method: 'POST',
      body,
    });

    const json = await res?.json().catch(() => null);
    const created = json?.data || json;

    return {
      id: String(created?.id || Date.now()),
      senderName: 'System Administrator',
      senderRole: 'AGENT',
      content,
      timestamp: new Date().toISOString(),
      isInternalNote,
    };
  },

  async getSlaPolicies(): Promise<SlaPolicy[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/sla/policies', h);
      const json = await res?.json().catch(() => null);
      const list = json?.data || json;
      if (Array.isArray(list)) {
        return list.map((p: Record<string, any>, idx: number) => ({
          id: String(p.id || `sla-${idx}`),
          name: String(p.name || p.policyName || 'SLA Policy'),
          tierName: (p.tierName || p.tier || 'STANDARD') as SlaPolicy['tierName'],
          p1ResponseTimeMinutes: Number(p.p1ResponseTimeMinutes || 30),
          p1ResolveTimeMinutes: Number(p.p1ResolveTimeMinutes || 240),
          p2ResponseTimeMinutes: Number(p.p2ResponseTimeMinutes || 120),
          p2ResolveTimeMinutes: Number(p.p2ResolveTimeMinutes || 720),
          p3ResponseTimeMinutes: Number(p.p3ResponseTimeMinutes || 480),
          p3ResolveTimeMinutes: Number(p.p3ResolveTimeMinutes || 2880),
          businessHoursSchedule: (p.businessHoursSchedule || '24x7x365') as SlaPolicy['businessHoursSchedule'],
          activeTenantsCount: Number(p.activeTenantsCount || p.tenantsCount || 0),
          complianceRate: Number(p.complianceRate || 99.5),
          autoEscalateOnBreach: Boolean(p.autoEscalateOnBreach),
        }));
      }
    } catch {}
    return [];
  },

  async getTriageRules(): Promise<TriageRule[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/triage/metrics', h);
      const json = await res?.json().catch(() => null);
      const list = json?.data?.rules || json?.rules || json?.data;
      if (Array.isArray(list)) {
        return list.map((r: Record<string, any>, idx: number) => ({
          id: String(r.id || `rule-${idx}`),
          name: String(r.name || r.ruleName || `Triage Rule ${idx + 1}`),
          executionOrder: Number(r.executionOrder || idx + 1),
          isEnabled: Boolean(r.isEnabled ?? true),
          conditionCriteria: String(r.conditionCriteria || r.criteria || 'INBOUND_MATCH'),
          actionRouting: {
            targetTier: (r.targetTier || 'TIER_1_FRONTLINE') as TriageRule['actionRouting']['targetTier'],
            targetTeam: String(r.targetTeam || 'Triage Queue'),
            autoAssignPriority: (r.autoAssignPriority || 'P3_MEDIUM') as TriageRule['actionRouting']['autoAssignPriority'],
            autoTags: Array.isArray(r.autoTags) ? r.autoTags : [],
          },
          matchedCount30d: Number(r.matchedCount30d || r.matchesCount || 0),
        }));
      }
    } catch {}
    return [];
  },
};


