import { Dispatch, SetStateAction, useCallback } from 'react';
import {
  MajorIncident, KnowledgeMacro, SlaPolicy, SupportAgent, SupportAuditRecord,
  SupportKpis, SupportTicket, SupportTabId, TicketPriority, TicketStatus, SupportTier, TriageRule,
} from '../types/system-admin-support.types';
import { systemAdminSupportApi } from '../api/system-admin-support.api';

export interface SupportActionDeps {
  showFeedback: (type: 'success' | 'error', message: string) => void;
  setIsLoading: Dispatch<SetStateAction<boolean>>;
  setIsMutating: Dispatch<SetStateAction<boolean>>;
  setKpis: Dispatch<SetStateAction<SupportKpis | null>>;
  setTickets: Dispatch<SetStateAction<SupportTicket[]>>;
  setSlaPolicies: Dispatch<SetStateAction<SlaPolicy[]>>;
  setTriageRules: Dispatch<SetStateAction<TriageRule[]>>;
  setIncidents: Dispatch<SetStateAction<MajorIncident[]>>;
  setAgents: Dispatch<SetStateAction<SupportAgent[]>>;
  setMacros: Dispatch<SetStateAction<KnowledgeMacro[]>>;
  setAuditLogs: Dispatch<SetStateAction<SupportAuditRecord[]>>;
  selectedTicket: SupportTicket | null;
  setSelectedTicket: Dispatch<SetStateAction<SupportTicket | null>>;
  setIsNewTicketOpen: Dispatch<SetStateAction<boolean>>;
  setIsDeclareIncidentOpen: Dispatch<SetStateAction<boolean>>;
}

export const useSystemAdminSupportActions = (d: SupportActionDeps) => {
  const loadAllData = useCallback(async () => {
    d.setIsLoading(true);
    try {
      const [k, t, s, r, i, a, m, l] = await Promise.all([
        systemAdminSupportApi.getKpis(), systemAdminSupportApi.getTickets(), systemAdminSupportApi.getSlaPolicies(),
        systemAdminSupportApi.getTriageRules(), systemAdminSupportApi.getMajorIncidents(), systemAdminSupportApi.getAgents(),
        systemAdminSupportApi.getMacros(), systemAdminSupportApi.getAuditLogs(),
      ]);
      d.setKpis(k); d.setTickets(t); d.setSlaPolicies(s); d.setTriageRules(r);
      d.setIncidents(i); d.setAgents(a); d.setMacros(m); d.setAuditLogs(l);
    } catch { d.showFeedback('error', 'Failed to retrieve support telemetry. Displaying cached state.'); }
    finally { d.setIsLoading(false); }
  }, [d.setIsLoading, d.setKpis, d.setTickets, d.setSlaPolicies, d.setTriageRules,
    d.setIncidents, d.setAgents, d.setMacros, d.setAuditLogs, d.showFeedback]);

  const mutate = useCallback(async (work: () => Promise<void>, message: string) => {
    d.setIsMutating(true);
    try { await work(); } catch { d.showFeedback('error', message); } finally { d.setIsMutating(false); }
  }, [d.setIsMutating, d.showFeedback]);

  const handleCreateTicket = (data: Partial<SupportTicket>) => mutate(async () => {
    const created = await systemAdminSupportApi.createTicket(data);
    d.setTickets(prev => [created, ...prev]); d.setIsNewTicketOpen(false);
    d.showFeedback('success', `Ticket ${created.referenceNumber} created successfully.`);
  }, 'Failed to initialize support ticket.');

  const handleUpdateStatus = (id: string, status: TicketStatus) => mutate(async () => {
    const updated = await systemAdminSupportApi.updateTicketStatus(id, status);
    if (!updated) return;
    d.setTickets(prev => prev.map(t => t.id === id ? updated : t));
    if (d.selectedTicket?.id === id) d.setSelectedTicket(updated);
    d.showFeedback('success', `Ticket status updated to ${status}.`);
  }, 'Status transition could not be committed.');

  const handleAssignTicket = (id: string, agentName: string, team: string) => mutate(async () => {
    const updated = await systemAdminSupportApi.assignTicket(id, agentName, team);
    if (!updated) return;
    d.setTickets(prev => prev.map(t => t.id === id ? updated : t));
    if (d.selectedTicket?.id === id) d.setSelectedTicket(updated);
    d.showFeedback('success', `Ticket successfully routed to ${agentName} (${team}).`);
  }, 'Failed to assign ticket.');

  const handleDeclareIncident = (data: Partial<MajorIncident>) => mutate(async () => {
    const incident = await systemAdminSupportApi.declareMajorIncident(data);
    d.setIncidents(prev => [incident, ...prev]); d.setIsDeclareIncidentOpen(false);
    d.showFeedback('success', `P1 Incident ${incident.incidentNumber} declared. War room bridge open.`);
  }, 'Failed to declare major incident.');

  const handleToggleTriageRule = (id: string) => mutate(async () => {
    const updated = await systemAdminSupportApi.toggleTriageRule(id);
    if (!updated) return;
    d.setTriageRules(prev => prev.map(r => r.id === id ? updated : r));
    d.showFeedback('success', `Triage Rule #${id} is now ${updated.isEnabled ? 'Active' : 'Disabled'}.`);
  }, 'Failed to update rule state.');

  const handleToggleAgentStatus = (id: string, status: SupportAgent['status']) => mutate(async () => {
    const updated = await systemAdminSupportApi.toggleAgentStatus(id, status);
    if (!updated) return;
    d.setAgents(prev => prev.map(a => a.id === id ? updated : a));
    d.showFeedback('success', `Agent ${updated.fullName} presence set to ${status}.`);
  }, 'Failed to update agent status.');

  return { loadAllData, handleCreateTicket, handleUpdateStatus, handleAssignTicket,
    handleDeclareIncident, handleToggleTriageRule, handleToggleAgentStatus };
};

