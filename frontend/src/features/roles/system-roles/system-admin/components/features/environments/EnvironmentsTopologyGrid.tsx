import React, { useState } from 'react';
import { Server, Search, Plus, Sliders, Archive } from 'lucide-react';
import type { EnvironmentItem, EnvironmentStats } from '../../../types/system-admin-features.types';
import type { CreateEnvironmentPayload } from '../../../types/system-admin-features-extra.types';
import { CreateEnvironmentModal } from './CreateEnvironmentModal';
import { EnvironmentFeatureMatrixModal } from './EnvironmentFeatureMatrixModal';

interface Props {
  environments: EnvironmentItem[];
  stats: EnvironmentStats | null;
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  onCreate: (payload: CreateEnvironmentPayload) => Promise<EnvironmentItem | null>;
  onArchive: (id: number) => Promise<boolean>;
  onRefresh: () => void;
}

export const EnvironmentsTopologyGrid: React.FC<Props> = ({
  environments, stats, loading, search, onSearchChange, status, onStatusChange,
  onCreate, onArchive, onRefresh,
}) => {
  const [createOpen, setCreateOpen] = useState(false);
  const [matrixEnv, setMatrixEnv] = useState<EnvironmentItem | null>(null);

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'TOTAL ENVIRONMENTS', val: String(stats?.totalEnvironments ?? 0) },
          { label: 'ACTIVE', val: String(stats?.activeEnvironments ?? 0) },
          { label: 'RUNTIME ENVIRONMENT', val: stats?.runtimeEnvironment || '—' },
          { label: 'DEFAULT FALLBACK', val: stats?.defaultEnvironmentKey || '—' },
        ].map((k) => (
          <div key={k.label} className="p-4 rounded-2xl border border-slate-200/90 bg-white shadow-xs">
            <div className="text-[10px] font-bold text-slate-400 uppercase tracking-wider">{k.label}</div>
            <div className="text-xl font-bold font-space-grotesk text-slate-900 mt-1 truncate">{loading ? '…' : k.val}</div>
          </div>
        ))}
      </div>

      <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-xs flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap flex-1 items-center gap-2.5">
          <div className="relative flex-1 min-w-[200px] max-w-xs">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={search} onChange={(e) => onSearchChange(e.target.value)} placeholder="Search environments..." className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
          </div>
          <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
            {['ALL', 'ACTIVE', 'INACTIVE', 'ARCHIVED'].map((s) => <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>)}
          </select>
        </div>
        <button type="button" onClick={() => setCreateOpen(true)} className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
          <Plus className="w-3.5 h-3.5" /> Create Environment
        </button>
      </div>

      {loading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {[1, 2, 3, 4].map((i) => <div key={i} className="p-6 bg-white rounded-2xl border border-slate-200 h-44 animate-pulse" />)}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {environments.map((env) => (
            <div key={env.id} className="p-5 bg-white rounded-2xl border border-slate-200/90 shadow-xs flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between">
                  <span className="p-2 rounded-xl bg-blue-50 text-blue-600"><Server className="w-4 h-4" /></span>
                  <div className="flex items-center gap-1.5">
                    {env.isDefault && <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">DEFAULT</span>}
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${env.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-slate-100 text-slate-600 border-slate-200'}`}>{env.status}</span>
                  </div>
                </div>
                <div className="font-bold text-base text-slate-900 mt-3 font-space-grotesk">{env.name}</div>
                <div className="font-mono text-[11px] text-slate-500">{env.key}</div>
                {env.description && <p className="text-xs text-slate-500 mt-2 line-clamp-2">{env.description}</p>}
              </div>

              <div className="mt-4 pt-3 border-t border-slate-100 space-y-2.5 text-xs">
                <div className="flex items-center justify-between">
                  <span className="text-slate-500">Flags Active:</span>
                  <span className="font-bold font-mono text-slate-900">{env.enabledFlagsCount} / {env.totalFlagsCount}</span>
                </div>
                <div className="flex items-center gap-2">
                  <button type="button" onClick={() => setMatrixEnv(env)} className="flex-1 inline-flex items-center justify-center gap-1 px-2.5 py-1.5 rounded-xl border border-slate-200 bg-slate-50 hover:bg-blue-50 hover:text-blue-700 font-semibold cursor-pointer">
                    <Sliders className="w-3.5 h-3.5" /> Configure Flags
                  </button>
                  {!env.isDefault && env.status !== 'ARCHIVED' && (
                    <button type="button" onClick={() => { if (window.confirm(`Archive environment "${env.name}"?`)) void onArchive(env.id); }} className="p-1.5 rounded-xl border border-slate-200 text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer" title="Archive Environment">
                      <Archive className="w-3.5 h-3.5" />
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <CreateEnvironmentModal isOpen={createOpen} onClose={() => setCreateOpen(false)} onCreate={onCreate} />
      <EnvironmentFeatureMatrixModal environment={matrixEnv} onClose={() => setMatrixEnv(null)} onUpdated={onRefresh} />
    </div>
  );
};
