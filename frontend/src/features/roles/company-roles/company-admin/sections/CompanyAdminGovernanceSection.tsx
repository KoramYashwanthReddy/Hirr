import React from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyProfileSettingsPanel, CompanyStateBanner } from '../../common/components';
import { CompanyIntelligenceWorkspace } from '../../common/components/intelligence/CompanyIntelligenceWorkspace';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companySharedRecruitmentApi } from '../../common/api/company-shared-recruitment.api';
import { companyTeamApi } from '../../common/api/company-team.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export type CompanyAdminGovView = 'team' | 'audit' | 'intelligence' | 'reports' | 'profile' | 'settings';

export const CompanyAdminGovernanceSection: React.FC<{ view: CompanyAdminGovView }> = ({ view }) => {
  const profile = useCompanyResource(() => companySharedRecruitmentApi.getCompanyProfile(), []);

  if (view === 'intelligence' || view === 'reports') {
    return <CompanyIntelligenceWorkspace mode={view === 'intelligence' ? 'intelligence' : 'analytics'} />;
  }

  if (view === 'settings') return <CompanyProfileSettingsPanel />;

  if (view === 'profile') {
    if (profile.loading) return <CompanyStateBanner variant="loading" title="Loading Company Profile" />;
    if (profile.error) return <CompanyStateBanner variant="error" title="Unable to load company profile" message={profile.error.message} onRetry={() => void profile.reload()} />;
    const d = profile.data || {};
    return (
      <section className={`${companyRoleStyles.card} space-y-3 text-xs`}>
        <h2 className={companyRoleStyles.sectionTitle}>{String(d.name || d.companyName || 'Company Profile')}</h2>
        <p className="text-[#52525B] dark:text-[#A1A1AA]">{String(d.description || d.tagline || 'Verified company organization profile.')}</p>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-2">
          <div><span className="text-[#71717A] block">Industry</span><strong>{String(d.industry || '—')}</strong></div>
          <div><span className="text-[#71717A] block">Size</span><strong>{String(d.companySize || d.size || '—')}</strong></div>
          <div><span className="text-[#71717A] block">Location</span><strong>{String(d.headquarters || d.location || '—')}</strong></div>
          <div><span className="text-[#71717A] block">Status</span><strong>{String(d.verificationStatus || d.status || 'ACTIVE')}</strong></div>
        </div>
      </section>
    );
  }

  if (view === 'team') {
    return (
      <CompanyResourceListView
        title="Team Members"
        emptyTitle="No team members"
        emptyMessage="Company team members will appear here."
        loader={() => companyTeamApi.list() as unknown as Promise<Record<string, unknown>[]>}
        columns={[
          { key: 'name', header: 'Member', render: (r) => <span className="font-medium">{String(r.name || r.email || 'Member')}</span> },
          { key: 'email', header: 'Email', render: (r) => String(r.email || '—') },
          { key: 'role', header: 'Role', render: (r) => <span className={companyRoleStyles.badge}>{String(r.role || 'MEMBER')}</span> },
          { key: 'status', header: 'Status', render: (r) => String(r.status || 'ACTIVE') },
        ]}
      />
    );
  }

  return (
    <CompanyResourceListView
      title="Company Audit Logs"
      emptyTitle="No audit events"
      emptyMessage="Administrative and security audit events will appear here."
      loader={() => companySharedRecruitmentApi.getAuditLogs()}
      columns={[
        { key: 'action', header: 'Action', render: (r) => <span className="font-medium">{String(r.action || r.eventType || 'EVENT')}</span> },
        { key: 'actor', header: 'Actor', render: (r) => String(r.actorEmail || r.actor || 'System') },
        { key: 'time', header: 'Timestamp', render: (r) => <span className="font-mono text-xs">{String(r.createdAt || r.timestamp || '—')}</span> },
      ]}
    />
  );
};
