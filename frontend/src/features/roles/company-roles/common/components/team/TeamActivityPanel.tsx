import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { CompanyTeamActivityLog } from '../../types/company-team.types';

export interface TeamActivityPanelProps {
  logs: CompanyTeamActivityLog[];
  loading: boolean;
}

export const TeamActivityPanel: React.FC<TeamActivityPanelProps> = ({ logs, loading }) => {
  if (loading) return <CompanyStateBanner variant="loading" title="Loading Team Activity" />;

  return (
    <CompanyDataTable<CompanyTeamActivityLog>
      rows={logs}
      getRowKey={(r) => r.id}
      emptyTitle="No recent team activity"
      emptyMessage="Invitations, role changes, and membership updates will appear here."
      columns={[
        {
          key: 'action',
          header: 'Event',
          render: (r) => (
            <div>
              <span className={companyRoleStyles.badge}>{r.action || 'EVENT'}</span>
              <div className="text-xs text-[#09090B] dark:text-[#FAFAFA] mt-1">{r.description || '—'}</div>
            </div>
          ),
        },
        {
          key: 'actor',
          header: 'Actor',
          render: (r) => <span className="text-xs font-medium">{r.actorName || r.actor || 'System'}</span>,
        },
        {
          key: 'target',
          header: 'Target',
          render: (r) => (
            <div className="text-xs font-mono text-[#52525B] dark:text-[#A1A1AA]">
              {r.targetEmail || '—'} {r.targetRole ? `(${r.targetRole})` : ''}
            </div>
          ),
        },
        {
          key: 'time',
          header: 'Timestamp',
          render: (r) => <span className="text-xs text-[#71717A]">{r.timestampFormatted || r.relativeTime || '—'}</span>,
        },
      ]}
    />
  );
};
