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

export const systemAdminSupportApiPart4 = {
  async toggleTriageRule(id: string): Promise<TriageRule | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/support/triage/rules/${id}/toggle`, h, { method: 'POST' });
      const json = await res?.json().catch(() => null);
      const r = json?.data || json;
      if (r) {
        return {
          id: String(r.id || id),
          name: String(r.name || 'Triage Rule'),
          executionOrder: Number(r.executionOrder || 1),
          isEnabled: Boolean(r.isEnabled),
          conditionCriteria: String(r.conditionCriteria || ''),
          actionRouting: {
            targetTier: (r.targetTier || 'TIER_1_FRONTLINE') as TriageRule['actionRouting']['targetTier'],
            targetTeam: String(r.targetTeam || 'Default Queue'),
            autoAssignPriority: (r.autoAssignPriority || 'P3_MEDIUM') as TriageRule['actionRouting']['autoAssignPriority'],
            autoTags: Array.isArray(r.autoTags) ? r.autoTags : [],
          },
          matchedCount30d: Number(r.matchedCount30d || 0),
        };
      }
    } catch {}
    return null;
  },

  async getMajorIncidents(): Promise<MajorIncident[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/support/major-incidents/dashboard-overview', h)
        || await adminFetch('/api/v1/support/major-incidents', h);

      const json = await res?.json().catch(() => null);
      const list = json?.data?.recentIncidents || json?.recentIncidents || json?.data || (Array.isArray(json) ? json : null);

      if (Array.isArray(list)) {
        return list.map((inc: Record<string, any>, idx: number) => ({
          id: String(inc.id || `inc-${idx}`),
          incidentNumber: String(inc.incidentReference || inc.referenceNumber || `INC-${inc.id || idx}`),
          title: String(inc.title || 'Platform Incident'),
          severity: (inc.severity || 'P1_CRITICAL') as MajorIncident['severity'],
          status: (inc.status || 'INVESTIGATING') as MajorIncident['status'],
          commanderName: String(inc.incidentCommanderName || inc.declaredByName || 'Incident Commander'),
          affectedServices: inc.affectedService ? [String(inc.affectedService)] : (Array.isArray(inc.affectedServices) ? inc.affectedServices : ['Core Platform']),
          impactedEnterpriseTenants: Number(inc.linkedCaseCount || inc.impactedTenants || 0),
          warRoomBridgeUrl: String(inc.warRoomBridgeUrl || 'https://meet.hyrr.internal/incident-war-room'),
          startedAt: String(inc.declaredAt || inc.createdAt || new Date().toISOString()),
          targetResolutionAt: String(inc.targetResolutionAt || new Date(Date.now() + 120 * 60 * 1000).toISOString()),
          rootCauseSummary: inc.summary || inc.rootCauseSummary || undefined,
          updatesCount: Number(inc.openTaskCount || 1),
        }));
      }
    } catch {}
    return [];
  },

  async declareMajorIncident(data: Partial<MajorIncident>): Promise<MajorIncident> {
    const h = await ensureAdminAuthHeaders();
    const payload = {
      title: data.title,
      summary: data.rootCauseSummary || data.title,
      severity: data.severity || 'P1_CRITICAL',
      affectedService: Array.isArray(data.affectedServices) ? data.affectedServices.join(', ') : 'Core Services',
      incidentCommanderName: data.commanderName || 'Incident Commander',
    };

    const res = await adminFetch('/api/v1/support/major-incidents', h, {
      method: 'POST',
      body: JSON.stringify(payload),
    });

    const json = await res?.json().catch(() => null);
    const inc = json?.data || json;
    if (inc && (inc.id || inc.incidentReference)) {
      return {
        id: String(inc.id),
        incidentNumber: String(inc.incidentReference || `INC-${inc.id}`),
        title: String(inc.title || data.title),
        severity: (inc.severity || data.severity || 'P1_CRITICAL') as MajorIncident['severity'],
        status: (inc.status || 'INVESTIGATING') as MajorIncident['status'],
        commanderName: String(inc.incidentCommanderName || data.commanderName || 'Incident Commander'),
        affectedServices: inc.affectedService ? [String(inc.affectedService)] : ['Core Platform'],
        impactedEnterpriseTenants: Number(inc.linkedCaseCount || data.impactedEnterpriseTenants || 1),
        warRoomBridgeUrl: String(inc.warRoomBridgeUrl || 'https://meet.hyrr.internal/incident-war-room'),
        startedAt: String(inc.declaredAt || new Date().toISOString()),
        targetResolutionAt: String(new Date(Date.now() + 120 * 60 * 1000).toISOString()),
        rootCauseSummary: inc.summary || data.rootCauseSummary,
        updatesCount: 1,
      };
    }

    return {
      id: `inc-${Date.now()}`,
      incidentNumber: `INC-2026-${Math.floor(100 + Math.random() * 900)}`,
      title: data.title || 'Platform Incident',
      severity: data.severity || 'P1_CRITICAL',
      status: 'INVESTIGATING',
      commanderName: data.commanderName || 'Incident Commander',
      affectedServices: data.affectedServices || ['Core Gateway'],
      impactedEnterpriseTenants: data.impactedEnterpriseTenants || 1,
      warRoomBridgeUrl: 'https://meet.hyrr.internal/incident-war-room',
      startedAt: new Date().toISOString(),
      targetResolutionAt: new Date(Date.now() + 120 * 60 * 1000).toISOString(),
      rootCauseSummary: data.rootCauseSummary,
      updatesCount: 1,
    };
  },
};


