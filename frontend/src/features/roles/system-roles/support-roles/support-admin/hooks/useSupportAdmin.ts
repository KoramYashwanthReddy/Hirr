import { useCallback, useEffect, useState } from 'react';
import { supportAdminApi } from '../api/support-admin.api';
import {
  SupportAdminTab,
  SupportCategoryRecord,
  SupportPriorityRecord,
  SupportStatusRecord,
  SupportTeamRecord,
} from '../types/support-admin.types';

export function useSupportAdmin() {
  const [activeTab, setActiveTab] = useState<SupportAdminTab>('teams');
  const [teams, setTeams] = useState<SupportTeamRecord[]>([]);
  const [categories, setCategories] = useState<SupportCategoryRecord[]>([]);
  const [priorities, setPriorities] = useState<SupportPriorityRecord[]>([]);
  const [statuses, setStatuses] = useState<SupportStatusRecord[]>([]);
  const [memberCount, setMemberCount] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [sumRes, tRes, cRes, pRes, sRes] = await Promise.all([
      supportAdminApi.getTeamsSummary(),
      supportAdminApi.getTeams(),
      supportAdminApi.getCategories(),
      supportAdminApi.getPriorities(),
      supportAdminApi.getStatuses(),
    ]);
    if (!tRes.ok && !cRes.ok) {
      setError(tRes.error || cRes.error || 'Failed to load support administration configuration.');
      setCorrelationId(tRes.correlationId || cRes.correlationId);
    }
    if (sumRes.ok && sumRes.data) setMemberCount(Number(sumRes.data.totalMembers || sumRes.data.activeMembers || 0));
    if (tRes.ok && Array.isArray(tRes.data)) setTeams(tRes.data);
    if (cRes.ok && Array.isArray(cRes.data)) setCategories(cRes.data);
    if (pRes.ok && Array.isArray(pRes.data)) setPriorities(pRes.data);
    if (sRes.ok && Array.isArray(sRes.data)) setStatuses(sRes.data);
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

  return {
    activeTab,
    setActiveTab,
    teams,
    categories,
    priorities,
    statuses,
    memberCount,
    isLoading,
    error,
    correlationId,
    refresh,
    toggleTeamStatus,
    toggleCategoryStatus,
  };
}
