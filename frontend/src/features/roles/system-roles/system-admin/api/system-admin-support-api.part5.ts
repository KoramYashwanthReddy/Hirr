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

export const systemAdminSupportApiPart5 = {
  async getAgents(): Promise<SupportAgent[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/teams', h);
      const json = await res?.json().catch(() => null);
      const list = json?.data || json;
      if (Array.isArray(list)) {
        const agents: SupportAgent[] = [];
        list.forEach((team: Record<string, any>) => {
          if (Array.isArray(team.members)) {
            team.members.forEach((m: Record<string, any>) => {
              agents.push({
                id: String(m.id || m.userId || agents.length + 1),
                fullName: String(m.name || m.fullName || m.email?.split('@')[0] || 'Support Agent'),
                email: String(m.email || 'agent@hyrr.internal'),
                role: String(m.role || team.name || 'Support Specialist'),
                tier: (m.tier || 'TIER_1_FRONTLINE') as SupportAgent['tier'],
                team: String(team.name || 'General Support'),
                status: (m.status || 'ONLINE') as SupportAgent['status'],
                activeTicketsCount: Number(m.activeTicketsCount || 0),
                maxCapacity: Number(m.maxCapacity || 10),
                resolvedTodayCount: Number(m.resolvedTodayCount || 0),
                csatScore: Number(m.csatScore || 5.0),
                specialization: Array.isArray(m.skills) ? m.skills : [team.name || 'General'],
              });
            });
          }
        });
        if (agents.length > 0) return agents;
      }
    } catch {}
    return [];
  },

  async toggleAgentStatus(agentId: string, status: SupportAgent['status']): Promise<SupportAgent | null> {
    const h = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/teams/members/${agentId}/status`, h, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    });
    if (!res?.ok) {
      throw new Error(`Failed to update agent status (${res?.status ?? 'network error'})`);
    }
    const json = await res.json().catch(() => null);
    return (json?.data || json || null) as SupportAgent | null;
  },

  async getCopilotTelemetry(): Promise<{
    catalog: Array<Record<string, unknown>>;
    usage: Record<string, unknown> | null;
    aiMetrics: Record<string, unknown> | null;
    analyticsOverview: Record<string, unknown> | null;
    csatAnalytics: Record<string, unknown> | null;
  }> {
    const h = await ensureAdminAuthHeaders();
    const fetchJson = async (url: string) => {
      const res = await adminFetch(url, h);
      if (!res?.ok) throw new Error(`${url} failed with HTTP ${res?.status}`);
      const json = await res.json().catch(() => null);
      return json?.data ?? json;
    };
    const [catalogRaw, usage, aiMetrics, analyticsOverview, csatAnalytics] = await Promise.all([
      fetchJson('/api/v1/support/copilot/catalog'),
      fetchJson('/api/v1/support/copilot/usage'),
      fetchJson('/api/v1/support/ai/admin/metrics'),
      fetchJson('/api/v1/support/analytics/overview'),
      fetchJson('/api/v1/support/experience/analytics/csat'),
    ]);
    return {
      catalog: Array.isArray(catalogRaw) ? catalogRaw : (catalogRaw?.capabilities ?? catalogRaw?.items ?? []),
      usage: usage && typeof usage === 'object' ? usage : null,
      aiMetrics: aiMetrics && typeof aiMetrics === 'object' ? aiMetrics : null,
      analyticsOverview: analyticsOverview && typeof analyticsOverview === 'object' ? analyticsOverview : null,
      csatAnalytics: csatAnalytics && typeof csatAnalytics === 'object' ? csatAnalytics : null,
    };
  },

  async getMacros(): Promise<KnowledgeMacro[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/saved-replies', h);
      const json = await res?.json().catch(() => null);
      const list = json?.data || json;
      if (Array.isArray(list)) {
        return list.map((m: Record<string, any>, idx: number) => ({
          id: String(m.id || `macro-${idx}`),
          title: String(m.title || m.name || 'Macro Reply'),
          shortcut: String(m.shortcut || `#macro-${idx + 1}`),
          category: (m.category || 'GENERAL') as KnowledgeMacro['category'],
          content: String(m.content || m.body || m.template || ''),
          usageCount: Number(m.usageCount || 0),
          lastUsedAt: String(m.lastUsedAt || new Date().toISOString()),
          tierAccess: ['TIER_1_FRONTLINE', 'TIER_2_TECHNICAL', 'TIER_3_ENGINEERING'],
        }));
      }
    } catch {}
    return [];
  },

  async getAuditLogs(): Promise<SupportAuditRecord[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/audit', h);
      const json = await res?.json().catch(() => null);
      const list = json?.data || json;
      if (Array.isArray(list)) {
        return list.map((a: Record<string, any>, idx: number) => ({
          id: String(a.id || `aud-${idx}`),
          ticketReference: String(a.ticketReference || a.reference || 'SYSTEM'),
          action: String(a.action || a.eventType || 'SUPPORT_ACTION'),
          performedBy: String(a.performedBy || a.actorName || 'System Admin'),
          actorRole: String(a.actorRole || 'ADMIN'),
          timestamp: String(a.timestamp || a.createdAt || new Date().toISOString()),
          ipAddress: String(a.ipAddress || '127.0.0.1'),
          sha256Hash: String(a.sha256Hash || '00000000000000000000000000000000'),
          piiRedacted: Boolean(a.piiRedacted),
          details: String(a.details || a.description || ''),
        }));
      }
    } catch {}
    return [];
  },
};


