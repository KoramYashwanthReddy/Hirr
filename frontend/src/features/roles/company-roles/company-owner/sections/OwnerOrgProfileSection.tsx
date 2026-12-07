import React, { useState } from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyDataTable, CompanyProfileSettingsPanel, CompanyStateBanner } from '../../common/components';
import { CompanyProfileWorkspace } from '../../common/components/profile/CompanyProfileWorkspace';
import { useOwnerResource } from '../hooks/useOwnerResource';
import { ownerOverviewApi, AuditActivityRow, SecuritySessionRow } from '../api/owner-overview.api';

export type OrgProfileView = 'company-profile' | 'profile' | 'settings' | 'security' | 'audit-logs';

const OwnerSecurityAuditSection: React.FC<{ view: 'security' | 'audit-logs' }> = ({ view }) => {
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const resource = useOwnerResource(async () => {
    if (view === 'security') return ownerOverviewApi.getSecuritySessions();
    return ownerOverviewApi.getAuditLogs();
  }, [view]);

  const handleRevokeOthers = async () => {
    setActionMessage(null);
    try {
      await ownerOverviewApi.revokeOtherSessions();
      setActionMessage('All other active sessions were revoked.');
      await resource.reload();
    } catch (err) {
      setActionMessage((err as { message?: string })?.message || 'Failed to revoke sessions.');
    }
  };

  if (resource.loading) return <CompanyStateBanner variant="loading" title="Loading Workspace Details" />;
  if (resource.error) {
    return (
      <CompanyStateBanner
        variant={resource.error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load data"
        message={resource.error.message}
        correlationId={resource.error.correlationId}
        onRetry={resource.reload}
      />
    );
  }

  if (view === 'audit-logs') {
    const rows = (resource.data as AuditActivityRow[]) || [];
    return (
      <CompanyDataTable<AuditActivityRow>
        rows={rows}
        getRowKey={(r, i) => r.id ?? i}
        emptyTitle="No audit events recorded"
        emptyMessage="Company activity and security audit events will appear here."
        columns={[
          { key: 'action', header: 'Action', render: (r) => <span className="font-mono text-xs">{r.action || 'EVENT'}</span> },
          { key: 'actor', header: 'Actor', render: (r) => r.actorEmail || 'System' },
          { key: 'desc', header: 'Details', render: (r) => r.description || r.targetType || '—' },
          { key: 'time', header: 'Timestamp', render: (r) => r.createdAt || '—' },
        ]}
      />
    );
  }

  const sessions = (resource.data as SecuritySessionRow[]) || [];
  return (
    <div className="space-y-4">
      <div className={companyRoleStyles.cardHeader}>
        <h2 className={companyRoleStyles.sectionTitle}>Active Sessions</h2>
        <button type="button" onClick={handleRevokeOthers} className={companyRoleStyles.secondaryBtn}>
          Revoke Other Sessions
        </button>
      </div>
      {actionMessage && <p className="text-xs text-[#2563EB]">{actionMessage}</p>}
      <CompanyDataTable<SecuritySessionRow>
        rows={sessions}
        getRowKey={(r, i) => r.id ?? i}
        emptyTitle="No active sessions"
        emptyMessage="Active sign-in sessions will be listed here."
        columns={[
          { key: 'device', header: 'Device', render: (r) => r.device || 'Browser Session' },
          { key: 'ip', header: 'IP Address', render: (r) => <span className="font-mono text-xs">{r.ipAddress || '—'}</span> },
          { key: 'last', header: 'Last Active', render: (r) => r.lastActiveAt || '—' },
          { key: 'curr', header: 'State', render: (r) => <span className={companyRoleStyles.badge}>{r.current ? 'CURRENT' : 'ACTIVE'}</span> },
        ]}
      />
    </div>
  );
};

export const OwnerOrgProfileSection: React.FC<{ view: OrgProfileView }> = ({ view }) => {
  if (view === 'settings' || view === 'profile') return <CompanyProfileSettingsPanel />;
  if (view === 'company-profile') return <CompanyProfileWorkspace />;
  return <OwnerSecurityAuditSection view={view} />;
};
