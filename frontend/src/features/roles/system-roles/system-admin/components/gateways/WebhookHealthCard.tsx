import React from 'react';
import { Activity, RefreshCw } from 'lucide-react';
import { WebhookStats } from '../../types/system-admin-billing.types';

interface Props {
  stats: WebhookStats | null;
  onRefresh?: () => void;
}

export const WebhookHealthCard: React.FC<Props> = ({ stats, onRefresh }) => {
  return (
    <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
      <div className="flex items-center justify-between pb-2 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <Activity className="w-4 h-4 text-emerald-600" />
          <h3 className="text-xs font-bold font-mono uppercase tracking-wider text-slate-800">
            Payment Webhook Telemetry & Delivery Health
          </h3>
        </div>
        {onRefresh && (
          <button
            type="button"
            onClick={onRefresh}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
            title="Refresh Webhook Telemetry"
          >
            <RefreshCw className="w-3.5 h-3.5" />
          </button>
        )}
      </div>

      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
          <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Total Inbound Events</p>
          <p className="text-lg font-black text-slate-900 mt-0.5 font-display">
            {(stats?.totalReceived ?? 0).toLocaleString()}
          </p>
          <p className="text-[10px] text-slate-500 mt-0.5">Captured from Gateway</p>
        </div>

        <div className="p-3 rounded-xl bg-emerald-50/60 border border-emerald-100">
          <p className="text-[10px] font-mono uppercase text-emerald-700 font-bold">Processed Successfully</p>
          <p className="text-lg font-black text-emerald-900 mt-0.5 font-display">
            {(stats?.processedSuccessfully ?? 0).toLocaleString()}
          </p>
          <p className="text-[10px] text-emerald-700 mt-0.5">Delivery verified</p>
        </div>

        <div className="p-3 rounded-xl bg-rose-50/60 border border-rose-100">
          <p className="text-[10px] font-mono uppercase text-rose-700 font-bold">Failed / Exhausted</p>
          <p className="text-lg font-black text-rose-900 mt-0.5 font-display">
            {stats?.failedRetries ?? 0}
          </p>
          <p className="text-[10px] text-rose-700 mt-0.5">Dead-letter quarantined</p>
        </div>

        <div className="p-3 rounded-xl bg-amber-50/60 border border-amber-100">
          <p className="text-[10px] font-mono uppercase text-amber-700 font-bold">Retry Queue Pending</p>
          <p className="text-lg font-black text-amber-900 mt-0.5 font-display">
            {stats?.pendingRetries ?? 0}
          </p>
          <p className="text-[10px] text-amber-700 mt-0.5">Scheduled retry queue</p>
        </div>
      </div>
    </div>
  );
};
