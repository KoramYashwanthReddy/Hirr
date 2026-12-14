import React from 'react';
import { ActivityLogItem, IntegrationLogData } from '../../types/system-admin-integrations.types';
import { Search, CheckCircle2, XCircle, Clock } from 'lucide-react';

interface Props {
  activities: ActivityLogItem[];
  legacyLogs: IntegrationLogData[];
  searchQuery: string;
  onSearchChange: (q: string) => void;
  loading: boolean;
}

export const IntegrationActivityExplorerTable: React.FC<Props> = ({
  activities,
  legacyLogs,
  searchQuery,
  onSearchChange,
  loading,
}) => {
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
        <div>
          <h3 className="text-base font-semibold text-slate-900">Integration Activity Explorer & Audit Trace</h3>
          <p className="text-xs text-slate-500">Unified audit trail across inbound hooks, outbound API calls, and background sync</p>
        </div>
        <div className="relative w-full sm:w-64">
          <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-500" />
          <input
            type="text"
            value={searchQuery}
            onChange={e => onSearchChange(e.target.value)}
            placeholder="Search trace or event..."
            className="w-full pl-8 pr-3 py-1.5 text-xs rounded-lg border border-slate-200/50 bg-slate-50 text-slate-900"
          />
        </div>
      </div>

      <div className="overflow-x-auto rounded-lg border border-slate-100">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
            <tr>
              <th className="py-2.5 px-3">Event / Trace ID</th>
              <th className="py-2.5 px-3">Provider</th>
              <th className="py-2.5 px-3">Category / Action</th>
              <th className="py-2.5 px-3">Outcome</th>
              <th className="py-2.5 px-3">Duration</th>
              <th className="py-2.5 px-3">Timestamp</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border/20">
            {loading ? (
              <tr><td colSpan={6} className="py-8 text-center text-slate-500 animate-pulse">Loading activity logs...</td></tr>
            ) : activities.length > 0 ? (
              activities.map(a => (
                <tr key={a.id || a.eventId} className="hover:bg-slate-50/20 transition">
                  <td className="py-2.5 px-3 font-mono font-medium text-slate-900 text-[11px] truncate max-w-[160px]">{a.eventId}</td>
                  <td className="py-2.5 px-3 font-semibold text-slate-900">{a.provider}</td>
                  <td className="py-2.5 px-3 text-slate-500">{a.category} / <span className="text-slate-900">{a.action}</span></td>
                  <td className="py-2.5 px-3">
                    <span className={`inline-flex items-center gap-1 text-[10px] font-semibold px-2 py-0.5 rounded-full ${
                      a.outcome === 'SUCCESS' ? 'bg-emerald-500/10 text-emerald-500' : 'bg-destructive/10 text-destructive'
                    }`}>
                      {a.outcome === 'SUCCESS' ? <CheckCircle2 className="w-3 h-3" /> : <XCircle className="w-3 h-3" />}
                      {a.outcome}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 font-mono text-slate-500">{a.durationMs != null ? `${a.durationMs}ms` : '—'}</td>
                  <td className="py-2.5 px-3 text-slate-500">{new Date(a.timestamp).toLocaleString()}</td>
                </tr>
              ))
            ) : legacyLogs.length > 0 ? (
              legacyLogs.map(l => (
                <tr key={l.id} className="hover:bg-slate-50/20 transition">
                  <td className="py-2.5 px-3 font-mono font-medium text-slate-900 text-[11px]">log_{l.id}</td>
                  <td className="py-2.5 px-3 font-semibold text-slate-900">{l.integrationKey}</td>
                  <td className="py-2.5 px-3 text-slate-500">{l.eventTitle}</td>
                  <td className="py-2.5 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                      {l.status}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 font-mono text-slate-500">—</td>
                  <td className="py-2.5 px-3 text-slate-500">{l.timestampStr || 'Recent'}</td>
                </tr>
              ))
            ) : (
              <tr><td colSpan={6} className="py-8 text-center text-slate-500">No activity records found.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
