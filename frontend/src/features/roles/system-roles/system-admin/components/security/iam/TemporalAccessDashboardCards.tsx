import React from 'react';
import { AlertTriangle, Clock, ShieldAlert } from 'lucide-react';
import type { TemporalAccessDashboard } from '../../../types/temporal-access.types';

interface Props {
  dashboard: TemporalAccessDashboard | null;
}

export const TemporalAccessDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Active', value: dashboard.activeCount, tone: 'text-emerald-700 bg-emerald-50 border-emerald-200' },
    { label: 'Scheduled', value: dashboard.scheduledCount, tone: 'text-blue-700 bg-blue-50 border-blue-200' },
    { label: 'Expiring Soon', value: dashboard.expiringSoonCount, tone: 'text-amber-700 bg-amber-50 border-amber-200' },
    { label: 'Pending Approval', value: dashboard.pendingApprovalCount, tone: 'text-indigo-700 bg-indigo-50 border-indigo-200' },
    { label: 'Expired', value: dashboard.expiredCount, tone: 'text-slate-700 bg-slate-50 border-slate-200' },
    { label: 'Revoked', value: dashboard.revokedCount, tone: 'text-rose-700 bg-rose-50 border-rose-200' },
    { label: 'Activation Blocked', value: dashboard.activationBlockedCount, tone: 'text-red-800 bg-red-50 border-red-200' },
  ];

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-7">
        {cards.map((c) => (
          <div key={c.label} className={`rounded-2xl border p-3.5 shadow-xs ${c.tone}`}>
            <p className="text-[11px] font-semibold uppercase tracking-wide opacity-80">{c.label}</p>
            <p className="mt-1 text-2xl font-bold font-space-grotesk">{c.value}</p>
          </div>
        ))}
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-700">
        <span className="inline-flex items-center gap-1.5 font-medium">
          <Clock className="h-3.5 w-3.5 text-blue-600" />
          Authoritative enforcement: backend UTC <code className="font-mono">effectiveFrom &lt;= now &lt; expiresAt</code>. UI countdowns are informational only.
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
          <ShieldAlert className="h-3.5 w-3.5" />
          Delegation: {dashboard.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'}
        </span>
      </div>

      {dashboard.expiringSoonItems.length > 0 && (
        <div role="status" className="rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900 space-y-1">
          <div className="flex items-center gap-1.5 font-semibold">
            <AlertTriangle className="h-4 w-4 text-amber-700" />
            Expiring Access Notifications ({dashboard.expiringSoonItems.length})
          </div>
          <ul className="list-disc pl-5 space-y-0.5">
            {dashboard.expiringSoonItems.slice(0, 5).map((item) => (
              <li key={item.id}>
                #{item.id} ({item.canonicalIdentifier}) for principal #{item.principalId} expires at{' '}
                <span className="font-mono">{item.expiresAt}</span> ({new Date(item.expiresAt).toLocaleString()})
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
};
