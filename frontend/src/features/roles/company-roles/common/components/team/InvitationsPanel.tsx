import React, { useMemo, useState } from 'react';
import { Mail, RefreshCw, RotateCcw, Search, Trash2 } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { InvitationEmailLog, TeamInvitation } from '../../types/company-team.types';

export interface InvitationsPanelProps {
  invitations: TeamInvitation[];
  loading: boolean;
  onResend: (id: number) => Promise<void>;
  onRevoke: (id: number) => Promise<void>;
  onLoadEmailLogs: (id: number) => Promise<InvitationEmailLog[]>;
  onRetryEmail: (invitationId: number, emailId: number) => Promise<void>;
  onOpenInvite: () => void;
}

const STATUS_BADGE: Record<string, string> = {
  PENDING: 'bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-950/40 dark:text-amber-300 dark:border-amber-900',
  ACCEPTED: 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-900',
  EXPIRED: 'bg-zinc-100 text-zinc-600 border-zinc-200 dark:bg-zinc-800 dark:text-zinc-400 dark:border-zinc-700',
  REVOKED: 'bg-red-50 text-red-700 border-red-200 dark:bg-red-950/40 dark:text-red-300 dark:border-red-900',
};

export const InvitationsPanel: React.FC<InvitationsPanelProps> = ({
  invitations,
  loading,
  onResend,
  onRevoke,
  onLoadEmailLogs,
  onRetryEmail,
  onOpenInvite,
}) => {
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [search, setSearch] = useState('');
  const [busyId, setBusyId] = useState<number | null>(null);
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [emailLogs, setEmailLogs] = useState<InvitationEmailLog[]>([]);
  const [logsLoading, setLogsLoading] = useState(false);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return invitations.filter((inv) => {
      if (statusFilter !== 'ALL' && inv.status !== statusFilter) return false;
      if (!q) return true;
      return (
        inv.email.toLowerCase().includes(q) ||
        (inv.fullName || '').toLowerCase().includes(q) ||
        (inv.department || '').toLowerCase().includes(q)
      );
    });
  }, [invitations, statusFilter, search]);

  const handleToggleLogs = async (id: number) => {
    if (expandedId === id) {
      setExpandedId(null);
      return;
    }
    setExpandedId(id);
    setLogsLoading(true);
    try {
      setEmailLogs(await onLoadEmailLogs(id));
    } finally {
      setLogsLoading(false);
    }
  };

  const handleAction = async (id: number, fn: () => Promise<void>) => {
    setBusyId(id);
    try {
      await fn();
    } finally {
      setBusyId(null);
    }
  };

  if (loading) return <CompanyStateBanner variant="loading" title="Loading Invitations" />;

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
        <div className="relative flex-1 max-w-sm">
          <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Filter invitations by email or name..."
            className={`${companyRoleStyles.input} pl-9`}
            aria-label="Filter invitations"
          />
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          {(['ALL', ...Array.from(new Set(invitations.map((i) => i.status).filter(Boolean)))]).map((st) => (
            <button
              key={st}
              type="button"
              onClick={() => setStatusFilter(st)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
                statusFilter === st
                  ? 'bg-[#2563EB] text-white border-[#2563EB]'
                  : 'bg-[#FFFFFF] dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]'
              }`}
            >
              {st === 'ALL' ? 'All' : st.charAt(0) + st.slice(1).toLowerCase()}
            </button>
          ))}
        </div>
      </div>

      <CompanyDataTable<TeamInvitation>
        rows={filtered}
        getRowKey={(r) => r.id}
        emptyTitle="No invitations found"
        emptyMessage="Send a new team invitation to onboard recruiters, hiring managers, or interviewers."
        emptyActionLabel="Invite Member"
        onEmptyAction={onOpenInvite}
        columns={[
          {
            key: 'invitee',
            header: 'Invitee',
            render: (r) => (
              <div>
                <div className="font-medium text-sm">{r.fullName || r.email}</div>
                <div className="font-mono text-xs text-[#52525B] dark:text-[#A1A1AA]">{r.email}</div>
              </div>
            ),
          },
          {
            key: 'role',
            header: 'Role & Dept',
            render: (r) => (
              <div>
                <span className={companyRoleStyles.badge}>{r.role.replace(/_/g, ' ')}</span>
                <div className="text-xs text-[#71717A] mt-1">{r.department || 'General'}</div>
              </div>
            ),
          },
          {
            key: 'status',
            header: 'Status',
            render: (r) => (
              <span className={`${companyRoleStyles.badge} ${STATUS_BADGE[r.status] || ''}`}>
                {r.statusFormatted || r.status}
              </span>
            ),
          },
          {
            key: 'expiry',
            header: 'Expires / Invited By',
            render: (r) => (
              <div className="text-xs">
                <div>{r.expiresAtFormatted || '—'}</div>
                <div className="text-[#71717A]">by {r.invitedByName || r.invitedByEmail || 'Admin'}</div>
              </div>
            ),
          },
          {
            key: 'email',
            header: 'Email Status',
            render: (r) => (
              <button
                type="button"
                onClick={() => handleToggleLogs(r.id)}
                className="inline-flex items-center gap-1.5 text-xs text-[#2563EB] hover:underline cursor-pointer"
              >
                <Mail className="w-3.5 h-3.5" />
                {r.lastEmailStatus || 'View logs'}
              </button>
            ),
          },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => (
              <div className="flex items-center gap-2">
                {(r.status === 'PENDING' || r.status === 'EXPIRED') && (
                  <button
                    type="button"
                    disabled={busyId === r.id}
                    onClick={() => handleAction(r.id, () => onResend(r.id))}
                    className={companyRoleStyles.secondaryBtn}
                    title="Resend invitation"
                  >
                    <RefreshCw className="w-3.5 h-3.5" /> Resend
                  </button>
                )}
                {r.status === 'PENDING' && (
                  <button
                    type="button"
                    disabled={busyId === r.id}
                    onClick={() => handleAction(r.id, () => onRevoke(r.id))}
                    className={`${companyRoleStyles.secondaryBtn} text-red-600 dark:text-red-400`}
                    title="Revoke invitation"
                  >
                    <Trash2 className="w-3.5 h-3.5" /> Revoke
                  </button>
                )}
              </div>
            ),
          },
        ]}
      />

      {expandedId !== null && (
        <div className={companyRoleStyles.card}>
          <div className="flex items-center justify-between mb-3">
            <h3 className="font-display text-sm font-semibold">Email Delivery Audit (Invitation #{expandedId})</h3>
            <button type="button" onClick={() => setExpandedId(null)} className="text-xs text-[#52525B] hover:underline cursor-pointer">
              Hide
            </button>
          </div>
          {logsLoading ? (
            <p className="text-xs text-[#71717A]">Loading email logs...</p>
          ) : emailLogs.length === 0 ? (
            <p className="text-xs text-[#71717A]">No email delivery logs recorded for this invitation.</p>
          ) : (
            <div className="space-y-2">
              {emailLogs.map((log) => (
                <div
                  key={log.id}
                  className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs"
                >
                  <div>
                    <div className="font-medium">{log.subject || log.emailTypeFormatted || 'Invitation Email'}</div>
                    <div className="text-[#71717A] font-mono">
                      {log.recipientEmail} • {log.status} • {log.sentAtFormatted || log.createdAtFormatted || '—'}
                    </div>
                    {log.errorMessage && <div className="text-red-600 mt-1">{log.errorMessage}</div>}
                  </div>
                  {log.status === 'FAILED' && (
                    <button
                      type="button"
                      onClick={() => onRetryEmail(expandedId, log.id)}
                      className={companyRoleStyles.secondaryBtn}
                    >
                      <RotateCcw className="w-3.5 h-3.5" /> Retry Email
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
