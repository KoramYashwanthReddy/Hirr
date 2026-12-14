import React from 'react';
import { Play, Trash2, ServerCog } from 'lucide-react';
import { BackgroundJobItem, BillingOperationsOverview } from '../../api/system-admin-billing-ops.api';

export interface BillingOperationsPanelProps {
  overview: BillingOperationsOverview;
  jobs: BackgroundJobItem[];
  onRunAction: (action: string) => void;
  onFlushCache: () => void;
}

export const BillingOperationsPanel: React.FC<BillingOperationsPanelProps> = ({
  overview,
  jobs,
  onRunAction,
  onFlushCache,
}) => (
  <div className="space-y-4">
    <div className="grid grid-cols-2 lg:grid-cols-6 gap-3">
      {[
        { label: 'Active Subs', value: overview.activeSubscriptions },
        { label: 'Failed Payments', value: overview.failedPayments },
        { label: 'Recovery Cases', value: overview.openRecoveryCases },
        { label: 'Pending Refunds', value: overview.pendingRefunds },
        { label: 'Discrepancies', value: overview.openDiscrepancies },
        { label: 'Failed Webhooks', value: overview.failedWebhooks },
      ].map((kpi) => (
        <div key={kpi.label} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <p className="text-[10px] font-semibold text-slate-500 uppercase">{kpi.label}</p>
          <p className="text-xl font-bold text-slate-900 mt-1 font-mono">{kpi.value}</p>
        </div>
      ))}
    </div>

    <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <ServerCog className="w-4 h-4 text-blue-600" />
          <h2 className="text-sm font-bold text-slate-900">Engine Controls &amp; Cache Governance</h2>
        </div>
        <div className="flex flex-wrap gap-2">
          {[
            { label: 'Run Renewals Sweep', action: 'TRIGGER_RENEWALS' },
            { label: 'Run Dunning Sweep', action: 'TRIGGER_DUNNING' },
            { label: 'Expire Due Trials', action: 'PROCESS_TRIALS' },
            { label: 'Reclaim Stale Leases', action: 'RECLAIM_LEASES' },
          ].map((btn) => (
            <button key={btn.action} type="button" onClick={() => onRunAction(btn.action)} className="px-3 py-1.5 rounded-xl bg-slate-100 text-slate-700 text-xs font-bold hover:bg-slate-200 cursor-pointer flex items-center gap-1.5">
              <Play className="w-3 h-3 text-blue-600" /> {btn.label}
            </button>
          ))}
          <button type="button" onClick={onFlushCache} className="px-3 py-1.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200 text-xs font-bold hover:bg-rose-100 cursor-pointer flex items-center gap-1.5">
            <Trash2 className="w-3 h-3" /> Flush Billing Cache
          </button>
        </div>
      </div>

      {jobs.length === 0 ? (
        <p className="text-xs text-slate-400 py-6 text-center">No background billing job runs reported.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2 pr-4">Job Name</th>
                <th className="py-2 pr-4">Status</th>
                <th className="py-2 pr-4">Processed</th>
                <th className="py-2 pr-4">Last Run</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {jobs.map((j) => (
                <tr key={j.id}>
                  <td className="py-2.5 pr-4 font-mono font-semibold text-slate-900">{j.jobName}</td>
                  <td className="py-2.5 pr-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700">{j.status}</span></td>
                  <td className="py-2.5 pr-4 font-mono">{j.processedCount}</td>
                  <td className="py-2.5 pr-4 font-mono text-slate-500">{j.lastRunAt}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  </div>
);
