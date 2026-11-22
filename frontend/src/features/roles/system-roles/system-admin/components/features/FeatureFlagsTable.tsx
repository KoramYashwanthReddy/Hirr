import React from 'react';
import { FeatureFlagDefinition } from '../../types/system-admin-billing.types';
import { Flag, RefreshCw, CheckCircle2, XCircle } from 'lucide-react';

interface FeatureFlagsTableProps {
  features: FeatureFlagDefinition[];
  onToggle: (id: number, currentEnabled: boolean) => Promise<void>;
  onRefresh: () => void;
}

export const FeatureFlagsTable: React.FC<FeatureFlagsTableProps> = ({ features, onToggle, onRefresh }) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <Flag className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Platform Feature Flags &amp; Progressive Rollouts</h3>
            <p className="text-xs text-slate-500">Global kill-switches, percentage canaries, and targeted tenant feature grants</p>
          </div>
        </div>
        <button type="button" onClick={onRefresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
          <RefreshCw className="w-4 h-4" />
        </button>
      </div>

      {features.length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <Flag className="w-8 h-8 text-slate-300 mx-auto mb-2" />
          No feature flags configured on this environment.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Flag Key</th>
                <th className="py-2.5 px-3">Name &amp; Description</th>
                <th className="py-2.5 px-3">Strategy</th>
                <th className="py-2.5 px-3">Environment</th>
                <th className="py-2.5 px-3 text-right">State</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {features.map((f) => (
                <tr key={f.id} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{f.key}</td>
                  <td className="py-3 px-3">
                    <p className="font-semibold text-slate-800">{f.name}</p>
                    <p className="text-[11px] text-slate-500">{f.description}</p>
                  </td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700">
                      {f.strategy} {f.rolloutPercentage ? `(${f.rolloutPercentage}%)` : ''}
                    </span>
                  </td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700">
                      {f.environment}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-right">
                    <button
                      type="button"
                      onClick={() => onToggle(f.id, f.enabled)}
                      className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl font-bold text-xs cursor-pointer transition-colors ${
                        f.enabled ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100 border border-emerald-200' : 'bg-slate-100 text-slate-500 hover:bg-slate-200'
                      }`}
                    >
                      {f.enabled ? <CheckCircle2 className="w-3.5 h-3.5" /> : <XCircle className="w-3.5 h-3.5" />}
                      {f.enabled ? 'Enabled' : 'Disabled'}
                    </button>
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
