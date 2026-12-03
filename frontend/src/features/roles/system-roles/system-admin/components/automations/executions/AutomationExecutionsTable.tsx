import React from 'react';
import { Activity, RefreshCw, AlertCircle, CheckCircle2, Clock, RotateCcw } from 'lucide-react';
import { AutomationExecutionItem } from '../../../types/system-admin-automations.types';

interface Props {
  executions: AutomationExecutionItem[];
  total: number;
  loading: boolean;
  status: string;
  onStatusChange: (v: string) => void;
  retryingId: number | null;
  onRetry: (id: number) => Promise<boolean>;
  onRefresh: () => void;
}

export const AutomationExecutionsTable: React.FC<Props> = ({
  executions,
  loading,
  status,
  onStatusChange,
  retryingId,
  onRetry,
}) => {
  const statuses = ['ALL', 'SUCCESS', 'FAILED', 'RUNNING', 'PENDING'];

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="font-bold text-sm text-slate-900">Event Execution Stream &amp; Audit</h3>
          <p className="text-xs text-slate-500 mt-0.5">Real-time asynchronous execution history, attempt counters, and failure dead-letter recovery</p>
        </div>

        <select
          value={status}
          onChange={(e) => onStatusChange(e.target.value)}
          className="py-1.5 px-3 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 focus:outline-none"
        >
          {statuses.map((s) => (
            <option key={s} value={s}>{s === 'ALL' ? 'All Execution Statuses' : s}</option>
          ))}
        </select>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading execution stream...</span>
        </div>
      ) : executions.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Activity className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No automation executions recorded.</p>
          <p className="text-slate-400 mt-1">Executions will populate here as events trigger configured automation rules.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Exec ID</th>
                <th className="py-3 px-4">Event ID</th>
                <th className="py-3 px-4">Rule Ref</th>
                <th className="py-3 px-4">Action Type</th>
                <th className="py-3 px-4">Attempts</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4">Failure Reason</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {executions.map((e) => (
                <tr key={e.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">#{e.id}</td>
                  <td className="py-3.5 px-4 font-mono text-slate-500 max-w-xs truncate">{e.eventId || 'EVT-SYSTEM'}</td>
                  <td className="py-3.5 px-4 font-mono text-blue-600 font-semibold">{e.ruleId ? `Rule #${e.ruleId}` : 'Ad-Hoc'}</td>
                  <td className="py-3.5 px-4">
                    <span className="font-mono text-[11px] font-semibold text-slate-700 bg-slate-100 px-2 py-0.5 rounded-md">
                      {e.actionType}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 font-mono text-slate-700">{e.attemptCount} / 3</td>
                  <td className="py-3.5 px-4">
                    <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${
                      e.status === 'SUCCESS' || e.status === 'SUCCEEDED'
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : e.status === 'FAILED'
                        ? 'bg-rose-50 text-rose-700 border-rose-200'
                        : 'bg-amber-50 text-amber-700 border-amber-200'
                    }`}>
                      {e.status === 'SUCCESS' || e.status === 'SUCCEEDED' ? (
                        <CheckCircle2 className="w-3 h-3 text-emerald-600" />
                      ) : e.status === 'FAILED' ? (
                        <AlertCircle className="w-3 h-3 text-rose-600" />
                      ) : (
                        <Clock className="w-3 h-3 text-amber-600" />
                      )}
                      {e.status}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-slate-500 max-w-xs truncate font-mono text-[11px]">
                    {e.failureReason || '—'}
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    {e.status === 'FAILED' && (
                      <button
                        type="button"
                        disabled={retryingId === e.id}
                        onClick={() => onRetry(e.id)}
                        className="px-2.5 py-1 text-[11px] font-bold rounded-lg bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 inline-flex items-center gap-1 cursor-pointer transition-colors"
                      >
                        <RotateCcw className={`w-3 h-3 ${retryingId === e.id ? 'animate-spin' : ''}`} />
                        Retry
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
