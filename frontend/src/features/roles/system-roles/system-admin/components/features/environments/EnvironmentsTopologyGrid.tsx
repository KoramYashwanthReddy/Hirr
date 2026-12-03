import React from 'react';
import { Server, CheckCircle2, Globe } from 'lucide-react';
import { EnvironmentItem } from '../../../types/system-admin-features.types';

export const EnvironmentsTopologyGrid: React.FC<{ environments: EnvironmentItem[]; loading: boolean }> = ({
  environments,
  loading,
}) => {
  if (loading) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {[1, 2, 3, 4].map((i) => (
          <div key={i} className="p-6 bg-white rounded-2xl border border-slate-200 h-44 animate-pulse" />
        ))}
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
      {environments.map((env) => (
        <div key={env.id} className="p-5 bg-white rounded-2xl border border-slate-200/90 shadow-xs flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between">
              <span className="p-2 rounded-xl bg-blue-50 text-blue-600">
                <Server className="w-4 h-4" />
              </span>
              <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                env.status === 'ACTIVE'
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                  : 'bg-slate-100 text-slate-600 border-slate-200'
              }`}>
                {env.status}
              </span>
            </div>
            <div className="font-bold text-base text-slate-900 mt-3 font-space-grotesk">{env.name}</div>
            <div className="font-mono text-[11px] text-slate-500">{env.key}</div>
            {env.description && <p className="text-xs text-slate-500 mt-2 line-clamp-2">{env.description}</p>}
          </div>

          <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
            <span className="text-slate-500">Flags Active:</span>
            <span className="font-bold font-mono text-slate-900">
              {env.enabledFlagsCount} / {env.totalFlagsCount}
            </span>
          </div>
        </div>
      ))}
    </div>
  );
};
