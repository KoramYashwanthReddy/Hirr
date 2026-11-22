import React from 'react';
import { ReferralOutboxEventItem, ReferralOutboxMetrics } from '../../types/system-admin-referrals.types';
import { Send, RefreshCw, AlertTriangle, CheckCircle, Clock } from 'lucide-react';

interface ReferralOutboxTableProps {
  metrics: ReferralOutboxMetrics | null;
  events: ReferralOutboxEventItem[];
  onReplay: (id: string | number) => void;
}

export const ReferralOutboxTable: React.FC<ReferralOutboxTableProps> = ({
  metrics,
  events,
  onReplay,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-slate-500 font-medium">Total Outbox Events</div>
          <div className="text-2xl font-bold text-slate-900 mt-1">{metrics?.totalEvents ?? 0}</div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-amber-600 font-medium flex items-center gap-1.5">
            <Clock className="w-3.5 h-3.5" /> Pending Delivery
          </div>
          <div className="text-2xl font-bold text-amber-600 mt-1">{metrics?.pendingCount ?? 0}</div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-rose-600 font-medium flex items-center gap-1.5">
            <AlertTriangle className="w-3.5 h-3.5" /> Failed / DLQ
          </div>
          <div className="text-2xl font-bold text-rose-600 mt-1">
            {(metrics?.failedCount ?? 0) + (metrics?.deadLetterCount ?? 0)}
          </div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-emerald-600 font-medium flex items-center gap-1.5">
            <CheckCircle className="w-3.5 h-3.5" /> Published
          </div>
          <div className="text-2xl font-bold text-emerald-600 mt-1">{metrics?.publishedCount ?? 0}</div>
        </div>
      </div>

      <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
          <Send className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Transactional Outbox Event Relay</h3>
            <p className="text-xs text-slate-500">
              Audit log and replay facility for distributed event dispatching
            </p>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase font-semibold">
                <th className="py-2.5 px-3">Event ID</th>
                <th className="py-2.5 px-3">Event Type</th>
                <th className="py-2.5 px-3">Aggregate</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3">Retries</th>
                <th className="py-2.5 px-3">Created At</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-slate-700">
              {events.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-slate-400">
                    No outbox events pending or recorded.
                  </td>
                </tr>
              ) : (
                events.map((e) => (
                  <tr key={e.id} className="hover:bg-slate-50/50">
                    <td className="py-2.5 px-3 font-mono font-medium">{e.id}</td>
                    <td className="py-2.5 px-3 font-medium text-slate-900">{e.eventType}</td>
                    <td className="py-2.5 px-3 text-slate-500">{e.aggregateType} #{e.aggregateId}</td>
                    <td className="py-2.5 px-3">
                      <span
                        className={`inline-flex px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                          e.status === 'PUBLISHED'
                            ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                            : e.status === 'PENDING'
                            ? 'bg-amber-50 text-amber-700 border border-amber-200'
                            : 'bg-rose-50 text-rose-700 border border-rose-200'
                        }`}
                      >
                        {e.status}
                      </span>
                    </td>
                    <td className="py-2.5 px-3">{e.retryCount}</td>
                    <td className="py-2.5 px-3 text-slate-500">
                      {e.createdAt ? new Date(e.createdAt).toLocaleString() : '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right">
                      {e.status !== 'PUBLISHED' && (
                        <button
                          onClick={() => onReplay(e.id)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-medium text-blue-700 bg-blue-50 hover:bg-blue-100 rounded-lg transition-colors"
                        >
                          <RefreshCw className="w-3 h-3" /> Replay
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
