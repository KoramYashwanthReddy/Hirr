import { useCallback, useEffect, useState } from 'react';
import { supportAdminApi } from '../api/support-admin.api';
import {
  SupportAdminGenericRow,
  SupportAdminTab,
  SupportCategoryRecord,
  SupportPriorityRecord,
  SupportStatusRecord,
  SupportTeamRecord,
} from '../types/support-admin.types';

function unwrap<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export function useSupportAdmin() {
  const [activeTab, setActiveTab] = useState<SupportAdminTab>('teams');
  const [teams, setTeams] = useState<SupportTeamRecord[]>([]);
  const [queues, setQueues] = useState<SupportAdminGenericRow[]>([]);
  const [categories, setCategories] = useState<SupportCategoryRecord[]>([]);
  const [priorities, setPriorities] = useState<SupportPriorityRecord[]>([]);
  const [statuses, setStatuses] = useState<SupportStatusRecord[]>([]);
  const [slaPolicies, setSlaPolicies] = useState<SupportAdminGenericRow[]>([]);
  const [routingRules, setRoutingRules] = useState<SupportAdminGenericRow[]>([]);
  const [savedReplies, setSavedReplies] = useState<SupportAdminGenericRow[]>([]);
  const [auditTrail, setAuditTrail] = useState<SupportAdminGenericRow[]>([]);
  const [memberCount, setMemberCount] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [sumRes, tRes, qRes, cRes, pRes, sRes, slaRes, rtRes, srRes, audRes] = await Promise.all([
      supportAdminApi.getTeamsSummary(),
      supportAdminApi.getTeams(),
      supportAdminApi.getQueues(),
      supportAdminApi.getCategories(),
      supportAdminApi.getPriorities(),
      supportAdminApi.getStatuses(),
      supportAdminApi.getSlaPolicies(),
      supportAdminApi.getRoutingRules(),
      supportAdminApi.getSavedReplies(),
      supportAdminApi.getAuditTrail(),
    ]);
    if (!tRes.ok && !cRes.ok) {
      setError(tRes.error || cRes.error || 'Failed to load support administration configuration.');
      setCorrelationId(tRes.correlationId || cRes.correlationId);
    }
    if (sumRes.ok && sumRes.data) setMemberCount(Number(sumRes.data.totalMembers || sumRes.data.activeMembers || 0));
    if (tRes.ok && Array.isArray(tRes.data)) setTeams(tRes.data);
    if (qRes.ok) setQueues(unwrap<SupportAdminGenericRow>(qRes.data));
    if (cRes.ok && Array.isArray(cRes.data)) setCategories(cRes.data);
    if (pRes.ok && Array.isArray(pRes.data)) setPriorities(pRes.data);
    if (sRes.ok && Array.isArray(sRes.data)) setStatuses(sRes.data);
    if (slaRes.ok) setSlaPolicies(unwrap<SupportAdminGenericRow>(slaRes.data));
    if (rtRes.ok) setRoutingRules(unwrap<SupportAdminGenericRow>(rtRes.data));
    if (srRes.ok) setSavedReplies(unwrap<SupportAdminGenericRow>(srRes.data));
    if (audRes.ok) setAuditTrail(unwrap<SupportAdminGenericRow>(audRes.data));
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const toggleTeamStatus = async (team: SupportTeamRecord) => {
    const next = (team.status || '').toUpperCase() === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    await supportAdminApi.updateTeamStatus(team.id, next);
    await refresh();
  };

  const toggleCategoryStatus = async (cat: SupportCategoryRecord) => {
    await supportAdminApi.updateCategoryStatus(cat.id, !cat.active);
    await refresh();
  };

  const toggleSlaPolicy = async (row: SupportAdminGenericRow) => {
    const id = row.policyId ?? row.id;
    if (!id) return;
    const isActive = (row.status || '').toUpperCase() === 'ACTIVE' || row.active === true;
    await supportAdminApi.toggleSlaPolicy(id, !isActive);
    await refresh();
  };

  const toggleSavedReply = async (row: SupportAdminGenericRow) => {
    const id = row.templateId ?? row.id;
    if (!id) return;
    await supportAdminApi.toggleSavedReplyArchive(id, Boolean(row.archived));
    await refresh();
  };

  return {
    activeTab, setActiveTab, teams, queues, categories, priorities, statuses,
    slaPolicies, routingRules, savedReplies, auditTrail, memberCount,
    isLoading, error, correlationId, refresh,
    toggleTeamStatus, toggleCategoryStatus, toggleSlaPolicy, toggleSavedReply,
  };
}
