import React from 'react';
import { RefreshCw } from 'lucide-react';
import { companyTeamApi } from '../../api/company-team.api';
import { useCompanyResource } from '../../hooks/useCompanyResource';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { TeamMember } from '../../types/company-team.types';
import { CompanyDataTable, CompanyStateBanner, CompanyStatGrid } from '../index';

interface WorkforceBreakdownRow {
  label: string;
  count: number;
}

function getDistribution(
  members: TeamMember[],
  getLabel: (member: TeamMember) => string | undefined,
): WorkforceBreakdownRow[] {
  const counts = new Map<string, number>();
  members.forEach((member) => {
    const label = getLabel(member)?.trim();
    if (label) counts.set(label, (counts.get(label) ?? 0) + 1);
  });
  return Array.from(counts, ([label, count]) => ({ label, count }))
    .sort((left, right) => right.count - left.count || left.label.localeCompare(right.label));
}

export const CompanyWorkforceIntelligencePanel: React.FC = () => {
  const { data: members, loading, error, reload } = useCompanyResource(() => companyTeamApi.list(), []);
  const teamMembers = members ?? [];
  const roles = getDistribution(teamMembers, (member) => member.role?.replace(/_/g, ' '));
  const departments = getDistribution(teamMembers, (member) => member.department);
  const activeMembers = teamMembers.filter((member) => member.status === 'ACTIVE').length;

  return (
    <div className="space-y-6" aria-busy={loading}>
      <header className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className={companyRoleStyles.sectionTitle}>Workforce Intelligence</h2>
          <p className={companyRoleStyles.pageSubtitle}>Team composition, roles, and department distribution.</p>
        </div>
        <button type="button" disabled={loading} onClick={() => void reload()} className={`${companyRoleStyles.secondaryBtn} min-h-11`}>
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} aria-hidden="true" />
          Refresh
        </button>
      </header>

      {loading ? (
        <CompanyStateBanner variant="loading" title="Loading company team" />
      ) : error ? (
        <CompanyStateBanner
          variant={error.status === 403 ? 'forbidden' : 'error'}
          title={error.status === 403 ? 'Access Restricted' : 'Unable to load company team'}
          message={error.message}
          correlationId={error.correlationId}
          onRetry={() => void reload()}
        />
      ) : (
        <>
          <CompanyStatGrid
            items={[
              { label: 'Team Members', value: teamMembers.length, tone: 'blue' },
              { label: 'Active Members', value: activeMembers, tone: 'green' },
              { label: 'Roles Represented', value: roles.length },
              { label: 'Departments Represented', value: departments.length },
            ]}
          />

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <section aria-labelledby="workforce-roles-title" className={companyRoleStyles.card}>
              <h3 id="workforce-roles-title" className={`${companyRoleStyles.sectionTitle} mb-4`}>Role Distribution</h3>
              <CompanyDataTable<WorkforceBreakdownRow>
                rows={roles}
                getRowKey={(row) => row.label}
                emptyTitle="No role data"
                emptyMessage="Role distribution will appear when team members have assigned roles."
                columns={[
                  { key: 'role', header: 'Role', render: (row) => row.label },
                  { key: 'members', header: 'Members', render: (row) => row.count },
                ]}
              />
            </section>
            <section aria-labelledby="workforce-departments-title" className={companyRoleStyles.card}>
              <h3 id="workforce-departments-title" className={`${companyRoleStyles.sectionTitle} mb-4`}>Department Distribution</h3>
              <CompanyDataTable<WorkforceBreakdownRow>
                rows={departments}
                getRowKey={(row) => row.label}
                emptyTitle="No department data"
                emptyMessage="Department distribution will appear when team members are assigned to departments."
                columns={[
                  { key: 'department', header: 'Department', render: (row) => row.label },
                  { key: 'members', header: 'Members', render: (row) => row.count },
                ]}
              />
            </section>
          </div>

          <section aria-labelledby="workforce-directory-title" className={companyRoleStyles.card}>
            <h3 id="workforce-directory-title" className={`${companyRoleStyles.sectionTitle} mb-4`}>Company Team</h3>
            <CompanyDataTable<TeamMember>
              rows={teamMembers}
              getRowKey={(member) => member.id}
              emptyTitle="No team members"
              emptyMessage="Company team members will appear here."
              columns={[
                { key: 'name', header: 'Member', render: (member) => member.name || 'Team member' },
                { key: 'role', header: 'Role', render: (member) => member.role?.replace(/_/g, ' ') || 'Unassigned' },
                { key: 'department', header: 'Department', render: (member) => member.department || 'Unassigned' },
                { key: 'status', header: 'Status', render: (member) => member.status?.replace(/_/g, ' ') || 'Unspecified' },
                { key: 'title', header: 'Title', render: (member) => member.title || '—' },
              ]}
            />
          </section>
        </>
      )}
    </div>
  );
};
