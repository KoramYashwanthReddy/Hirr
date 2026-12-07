import React, { useState } from 'react';
import { RotateCcw, Trash2 } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { TeamMember } from '../../types/company-team.types';

export interface DeactivatedPoolPanelProps {
  members: TeamMember[];
  loading: boolean;
  onRestore: (memberId: number) => Promise<void>;
  onPermanentDelete: (memberId: number) => Promise<void>;
}

export const DeactivatedPoolPanel: React.FC<DeactivatedPoolPanelProps> = ({
  members,
  loading,
  onRestore,
  onPermanentDelete,
}) => {
  const [busyId, setBusyId] = useState<number | null>(null);
  const [confirmPurgeId, setConfirmPurgeId] = useState<number | null>(null);

  const run = async (id: number, fn: () => Promise<void>) => {
    setBusyId(id);
    try {
      await fn();
      setConfirmPurgeId(null);
    } finally {
      setBusyId(null);
    }
  };

  if (loading) return <CompanyStateBanner variant="loading" title="Loading Deactivated Pool" />;

  return (
    <CompanyDataTable<TeamMember>
      rows={members}
      getRowKey={(r) => r.id}
      emptyTitle="Deactivated pool is empty"
      emptyMessage="Removed or deactivated team members appear here and can be restored anytime."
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
          header: 'Former Role & Dept',
          render: (r) => (
            <div>
              <span className={companyRoleStyles.badge}>{(r.role || 'MEMBER').replace(/_/g, ' ')}</span>
              <div className="text-xs text-[#71717A] mt-1">{r.department || 'General'}</div>
            </div>
          ),
        },
        {
          key: 'removed',
          header: 'Deactivated',
          render: (r) => (
            <div className="text-xs">
              <div>{r.removedAtFormatted || '—'}</div>
              {r.removedByName && <div className="text-[#71717A]">by {r.removedByName}</div>}
            </div>
          ),
        },
        {
          key: 'actions',
          header: 'Actions',
          render: (r) => (
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={busyId === r.id}
                onClick={() => run(r.id, () => onRestore(r.id))}
                className={companyRoleStyles.secondaryBtn}
              >
                <RotateCcw className="w-3.5 h-3.5" /> Restore
              </button>
              {r.role !== 'COMPANY_OWNER' && (
                confirmPurgeId === r.id ? (
                  <button
                    type="button"
                    disabled={busyId === r.id}
                    onClick={() => run(r.id, () => onPermanentDelete(r.id))}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium bg-red-600 text-white hover:bg-red-700 cursor-pointer"
                  >
                    Confirm Purge
                  </button>
                ) : (
                  <button
                    type="button"
                    disabled={busyId === r.id}
                    onClick={() => setConfirmPurgeId(r.id)}
                    className={`${companyRoleStyles.secondaryBtn} text-red-600 dark:text-red-400`}
                  >
                    <Trash2 className="w-3.5 h-3.5" /> Purge
                  </button>
                )
              )}
            </div>
          ),
        },
      ]}
    />
  );
};
