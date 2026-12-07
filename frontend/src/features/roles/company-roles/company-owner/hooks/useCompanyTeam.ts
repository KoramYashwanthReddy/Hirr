import { useCallback, useEffect, useState } from 'react';
import { companyTeamApi } from '../../common/api/company-team.api';
import { companyInvitationsApi } from '../../common/api/company-invitations.api';
import { ownerOrganizationApi } from '../api/owner-organization.api';
import { CompanyApiError } from '../../common/types/company-common.types';
import {
  CompanyTeamActivityLog,
  InviteMemberPayload,
  OwnershipTransferInfo,
  RolePermissionConfig,
  TeamFilterState,
  TeamInvitation,
  TeamMember,
  TeamMemberDetail,
  TeamSectionStats,
  UpdateMemberPayload,
  UpdateRolePermissionsPayload,
} from '../../common/types/company-team.types';

export function useCompanyTeam() {
  const [members, setMembers] = useState<TeamMember[]>([]);
  const [stats, setStats] = useState<TeamSectionStats | null>(null);
  const [invitations, setInvitations] = useState<TeamInvitation[]>([]);
  const [deletedMembers, setDeletedMembers] = useState<TeamMember[]>([]);
  const [roleConfigs, setRoleConfigs] = useState<RolePermissionConfig[]>([]);
  const [departments, setDepartments] = useState<string[]>([]);
  const [activeTransfer, setActiveTransfer] = useState<OwnershipTransferInfo | null>(null);
  const [activityLogs, setActivityLogs] = useState<CompanyTeamActivityLog[]>([]);
  const [filters, setFilters] = useState<TeamFilterState>({ search: '', role: '', department: 'ALL' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const [detailId, setDetailId] = useState<number | null>(null);
  const [detail, setDetail] = useState<TeamMemberDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const loadAll = useCallback(async (activeFilters: TeamFilterState = filters) => {
    setLoading(true);
    setError(null);
    try {
      const [mList, sData, invList, delList, roles, depts, transfer, logs] = await Promise.all([
        companyTeamApi.list(activeFilters),
        companyTeamApi.getStats().catch(() => null),
        companyInvitationsApi.list().catch(() => []),
        companyTeamApi.getDeleted().catch(() => []),
        companyTeamApi.getRoles().catch(() => []),
        ownerOrganizationApi.getDepartments().catch(() => []),
        companyInvitationsApi.getActiveOwnershipTransfer().catch(() => null),
        companyTeamApi.getActivity(0, 30).catch(() => []),
      ]);
      setMembers(mList);
      setStats(sData);
      setInvitations(invList);
      setDeletedMembers(delList);
      setRoleConfigs(roles);
      setDepartments(depts.map((d) => d.name).filter(Boolean));
      setActiveTransfer(transfer);
      setActivityLogs(logs);
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setError({
        status: apiErr?.status || 500,
        message: apiErr?.message || 'Unable to load company team data.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    void loadAll(filters);
  }, [filters.role, filters.department]);

  const openMemberDetail = useCallback(async (id: number) => {
    setDetailId(id);
    setDetailLoading(true);
    try {
      setDetail(await companyTeamApi.getDetail(id));
    } finally {
      setDetailLoading(false);
    }
  }, []);

  const closeMemberDetail = useCallback(() => {
    setDetailId(null);
    setDetail(null);
  }, []);

  const refreshAfterMutation = useCallback(async () => {
    await loadAll(filters);
  }, [loadAll, filters]);

  return {
    members,
    stats,
    invitations,
    deletedMembers,
    roleConfigs,
    departments,
    activeTransfer,
    activityLogs,
    filters,
    setFilters,
    loading,
    error,
    detailId,
    detail,
    detailLoading,
    openMemberDetail,
    closeMemberDetail,
    reload: () => loadAll(filters),
    inviteMember: async (p: InviteMemberPayload) => { await companyInvitationsApi.invite(p); await refreshAfterMutation(); },
    resendInvitation: async (id: number) => { await companyInvitationsApi.resend(id); await refreshAfterMutation(); },
    revokeInvitation: async (id: number) => { await companyInvitationsApi.revoke(id); await refreshAfterMutation(); },
    loadEmailLogs: (id: number) => companyInvitationsApi.getEmailLogs(id),
    retryEmail: (invId: number, emailId: number) => companyInvitationsApi.retryEmail(invId, emailId),
    updateMember: async (id: number, p: UpdateMemberPayload) => {
      await companyTeamApi.updateMember(id, p);
      await refreshAfterMutation();
      if (detailId === id) setDetail(await companyTeamApi.getDetail(id));
    },
    deactivateMember: async (id: number) => { await companyTeamApi.removeMember(id); await refreshAfterMutation(); },
    restoreMember: async (id: number) => { await companyTeamApi.restoreMember(id); await refreshAfterMutation(); },
    permanentlyDeleteMember: async (id: number) => { await companyTeamApi.permanentlyDelete(id); await refreshAfterMutation(); },
    sendMessage: (id: number, sub: string, msg: string) => companyTeamApi.sendMessage(id, sub, msg),
    sendSecurityReset: (id: number) => companyTeamApi.sendSecurityReset(id),
    updateRole: async (r: string, p: UpdateRolePermissionsPayload) => { await companyTeamApi.updateRole(r, p); await refreshAfterMutation(); },
    initiateTransfer: async (uid: number) => { await companyInvitationsApi.initiateOwnershipTransfer(uid); await refreshAfterMutation(); },
    cancelTransfer: async () => { await companyInvitationsApi.cancelOwnershipTransfer(); await refreshAfterMutation(); },
  };
}
