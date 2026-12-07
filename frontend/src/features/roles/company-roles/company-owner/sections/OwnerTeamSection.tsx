import React, { useState } from 'react';
import { RefreshCw, Search, UserPlus } from 'lucide-react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import {
  CompanyDataTable,
  CompanyStatGrid,
  CompanyStateBanner,
  DeactivatedPoolPanel,
  InvitationsPanel,
  RolePermissionsPanel,
  TeamActivityPanel,
  TeamInviteModal,
  TeamMemberDetailModal,
} from '../../common/components';
import { KpiMetricItem } from '../../common/types/company-common.types';
import { TeamMember } from '../../common/types/company-team.types';
import { useCompanyTeam } from '../hooks/useCompanyTeam';

export interface OwnerTeamSectionProps {
  mode: 'team' | 'roles';
}

type TeamTab = 'members' | 'invitations' | 'deactivated' | 'activity';

export const OwnerTeamSection: React.FC<OwnerTeamSectionProps> = ({ mode }) => {
  const team = useCompanyTeam();
  const [activeTab, setActiveTab] = useState<TeamTab>('members');
  const [inviteOpen, setInviteOpen] = useState(false);

  if (team.error) {
    return (
      <CompanyStateBanner
        variant={team.error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load team workspace"
        message={team.error.message}
        correlationId={team.error.correlationId}
        onRetry={team.reload}
      />
    );
  }

  const kpiItems: KpiMetricItem[] = team.stats
    ? [
        { label: 'Active Members', value: team.stats.activeMembersCount, tone: 'blue' },
        { label: 'Pending Invitations', value: team.stats.pendingInvitationsCount, tone: 'amber' },
        { label: 'Configured Roles', value: team.stats.rolesConfiguredCount, tone: 'green' },
        { label: 'Deactivated Pool', value: team.stats.deletedMembersCount, tone: 'default' },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">
            {mode === 'roles' ? 'Roles, Permissions & Ownership' : 'Team Directory & Invitations'}
          </h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            {mode === 'roles'
              ? 'Manage role permission boundaries and company ownership transfers.'
              : 'Onboard members, manage role assignments, track invitations, and audit team actions.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={team.reload} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-4 h-4" /> Refresh
          </button>
          <button type="button" onClick={() => setInviteOpen(true)} className={companyRoleStyles.primaryBtn}>
            <UserPlus className="w-4 h-4" /> Invite Member
          </button>
        </div>
      </div>

      <CompanyStatGrid items={kpiItems} />

      {mode === 'roles' ? (
        team.loading ? (
          <CompanyStateBanner variant="loading" title="Loading Role Policies" />
        ) : (
          <RolePermissionsPanel
            roleConfigs={team.roleConfigs}
            members={team.members}
            activeTransfer={team.activeTransfer}
            onUpdateRole={team.updateRole}
            onInitiateTransfer={team.initiateTransfer}
            onCancelTransfer={team.cancelTransfer}
          />
        )
      ) : (
        <section aria-labelledby="team-workspace-tabs" className="space-y-4">
          <div id="team-workspace-tabs" className="border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-6 overflow-x-auto text-sm font-medium">
            {([
              ['members', `Active Members (${team.members.length})`],
              ['invitations', `Invitations (${team.invitations.length})`],
              ['deactivated', `Deactivated Pool (${team.deletedMembers.length})`],
              ['activity', 'Activity Log'],
            ] as const).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setActiveTab(key)}
                className={`pb-3 whitespace-nowrap border-b-2 transition-colors cursor-pointer ${
                  activeTab === key
                    ? 'border-[#2563EB] text-[#2563EB]'
                    : 'border-transparent text-[#52525B] dark:text-[#A1A1AA] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          {activeTab === 'members' && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
                <div className="sm:col-span-2 relative">
                  <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
                  <input type="search" value={team.filters.search} onChange={(e) => team.setFilters({ ...team.filters, search: e.target.value })} onKeyDown={(e) => { if (e.key === 'Enter') void team.reload(); }} placeholder="Search by name, email, title..." className={`${companyRoleStyles.input} pl-9`} aria-label="Search team members" />
                </div>
                <select value={team.filters.role} onChange={(e) => team.setFilters({ ...team.filters, role: e.target.value })} className={companyRoleStyles.input} aria-label="Filter by role">
                  <option value="">All Roles</option>
                  <option value="COMPANY_OWNER">Company Owner</option>
                  {team.roleConfigs.map((cfg) => <option key={cfg.role} value={cfg.role}>{cfg.roleNameFormatted}</option>)}
                </select>
                <select value={team.filters.department} onChange={(e) => team.setFilters({ ...team.filters, department: e.target.value })} className={companyRoleStyles.input} aria-label="Filter by department">
                  <option value="ALL">All Departments</option>
                  {team.departments.map((d) => <option key={d} value={d}>{d}</option>)}
                </select>
              </div>

              {team.loading ? (
                <CompanyStateBanner variant="loading" title="Loading Team Members" />
              ) : (
                <CompanyDataTable<TeamMember>
                  rows={team.members}
                  getRowKey={(r) => r.id}
                  emptyTitle="No team members match filters"
                  emptyMessage="Invite recruiters, hiring managers, or interviewers to collaborate."
                  emptyActionLabel="Invite Member"
                  onEmptyAction={() => setInviteOpen(true)}
                  columns={[
                    {
                      key: 'member',
                      header: 'Member',
                      render: (r) => (
                        <div>
                          <div className="font-medium text-sm">{r.name || r.email || `User #${r.userId}`}</div>
                          <div className="font-mono text-xs text-[#71717A]">{r.email || '—'}</div>
                        </div>
                      ),
                    },
                    {
                      key: 'role',
                      header: 'Role & Dept',
                      render: (r) => (
                        <div>
                          <span className={companyRoleStyles.badge}>{(r.role || 'MEMBER').replace(/_/g, ' ')}</span>
                          <div className="text-xs text-[#71717A] mt-1">{r.department || 'General'}</div>
                        </div>
                      ),
                    },
                    {
                      key: 'title',
                      header: 'Title & Reporting',
                      render: (r) => (
                        <div className="text-xs">
                          <div>{r.title || '—'}</div>
                          {r.reportsToMemberName && <div className="text-[#71717A]">Reports to {r.reportsToMemberName}</div>}
                        </div>
                      ),
                    },
                    {
                      key: 'activity',
                      header: 'Last Active',
                      render: (r) => <span className="text-xs text-[#71717A]">{r.lastActiveFormatted || r.joinedAtFormatted || '—'}</span>,
                    },
                    {
                      key: 'manage',
                      header: 'Manage',
                      render: (r) => (
                        <button type="button" onClick={() => team.openMemberDetail(r.id)} className={companyRoleStyles.secondaryBtn}>
                          Details
                        </button>
                      ),
                    },
                  ]}
                />
              )}
            </div>
          )}

          {activeTab === 'invitations' && (
            <InvitationsPanel
              invitations={team.invitations}
              loading={team.loading}
              onResend={team.resendInvitation}
              onRevoke={team.revokeInvitation}
              onLoadEmailLogs={team.loadEmailLogs}
              onRetryEmail={team.retryEmail}
              onOpenInvite={() => setInviteOpen(true)}
            />
          )}

          {activeTab === 'deactivated' && (
            <DeactivatedPoolPanel
              members={team.deletedMembers}
              loading={team.loading}
              onRestore={team.restoreMember}
              onPermanentDelete={team.permanentlyDeleteMember}
            />
          )}

          {activeTab === 'activity' && <TeamActivityPanel logs={team.activityLogs} loading={team.loading} />}
        </section>
      )}

      <TeamInviteModal
        open={inviteOpen}
        roleConfigs={team.roleConfigs}
        departments={team.departments}
        onClose={() => setInviteOpen(false)}
        onSubmit={team.inviteMember}
      />

      <TeamMemberDetailModal
        memberId={team.detailId}
        detail={team.detail}
        loading={team.detailLoading}
        roleConfigs={team.roleConfigs}
        departments={team.departments}
        allMembers={team.members}
        onClose={team.closeMemberDetail}
        onUpdate={team.updateMember}
        onDeactivate={team.deactivateMember}
        onSendMessage={team.sendMessage}
        onSecurityReset={team.sendSecurityReset}
      />
    </div>
  );
};
