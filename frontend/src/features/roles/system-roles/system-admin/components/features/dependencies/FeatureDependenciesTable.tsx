import React, { useState } from 'react';
import { GitBranch, ArrowRight, Plus, Search, Eye, PowerOff, Trash2 } from 'lucide-react';
import type { FeatureDependencyItem } from '../../../types/system-admin-features.types';
import type { FeatureDependencyStats } from '../../../types/system-admin-features-extra.types';
import { DependencyFormModal } from './DependencyFormModal';
import { DependencyPreviewModal } from './DependencyPreviewModal';

interface Props {
  dependencies: FeatureDependencyItem[];
  stats: FeatureDependencyStats | null;
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  onCreate: (payload: { dependentFlagId: number; requiredFlagId: number; description?: string }) => Promise<FeatureDependencyItem | null>;
  onDeactivate: (id: number) => Promise<boolean>;
  onDelete: (id: number, permanent?: boolean) => Promise<boolean>;
}

export const FeatureDependenciesTable: React.FC<Props> = ({
  dependencies, stats, loading, search, onSearchChange, status, onStatusChange,
  onCreate, onDeactivate, onDelete,
}) => {
  const [formOpen, setFormOpen] = useState(false);
  const [previewFeatureId, setPreviewFeatureId] = useState<number | null>(null);

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'TOTAL DEPENDENCIES', val: stats?.totalDependencies ?? 0, tone: 'text-slate-900' },
          { label: 'ACTIVE LINKS', val: stats?.activeDependencies ?? 0, tone: 'text-emerald-700' },
          { label: 'INACTIVE', val: stats?.inactiveDependencies ?? 0, tone: 'text-slate-600' },
          { label: 'DEPENDENT FLAGS', val: stats?.dependentFeaturesCount ?? 0, tone: 'text-blue-700' },
        ].map((k) => (
          <div key={k.label} className="p-4 rounded-2xl border border-slate-200/90 bg-white shadow-xs">
            <div className="text-[10px] font-bold text-slate-400 uppercase tracking-wider">{k.label}</div>
            <div className={`text-2xl font-bold font-space-grotesk mt-1 ${k.tone}`}>{loading ? '…' : k.val}</div>
          </div>
        ))}
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap flex-1 items-center gap-2.5">
            <div className="relative flex-1 min-w-[200px] max-w-xs">
              <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
              <input value={search} onChange={(e) => onSearchChange(e.target.value)} placeholder="Search dependent or required flag..." className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
            </div>
            <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'ACTIVE', 'INACTIVE', 'ARCHIVED'].map((s) => <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>)}
            </select>
          </div>
          <button type="button" onClick={() => setFormOpen(true)} className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
            <Plus className="w-3.5 h-3.5" /> Add Dependency
          </button>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 text-xs">Loading dependency graph...</div>
        ) : dependencies.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            <GitBranch className="w-10 h-10 text-slate-300 mx-auto mb-3" />
            <p className="font-semibold text-slate-700">No feature flag dependencies configured.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                  <th className="py-3 px-4">Dependent Flag</th>
                  <th className="py-3 px-4">Relationship</th>
                  <th className="py-3 px-4">Required Upstream Flag</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Description</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {dependencies.map((d) => (
                  <tr key={d.id} className="hover:bg-slate-50/70">
                    <td className="py-3.5 px-4">
                      <div className="font-bold text-slate-900">{d.dependentFlagName}</div>
                      <div className="font-mono text-[11px] text-blue-600">{d.dependentFlagKey}</div>
                    </td>
                    <td className="py-3.5 px-4">
                      <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-slate-100 text-slate-600 font-semibold text-[11px]">
                        REQUIRES <ArrowRight className="w-3 h-3 text-slate-400" />
                      </span>
                    </td>
                    <td className="py-3.5 px-4">
                      <div className="font-bold text-slate-900">{d.requiredFlagName}</div>
                      <div className="font-mono text-[11px] text-indigo-600">{d.requiredFlagKey}</div>
                    </td>
                    <td className="py-3.5 px-4"><span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${d.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-slate-100 text-slate-600 border-slate-200'}`}>{d.status}</span></td>
                    <td className="py-3.5 px-4 text-slate-500 max-w-xs truncate">{d.description || 'Parent must evaluate true'}</td>
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <button type="button" onClick={() => setPreviewFeatureId(d.dependentFlagId)} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="Preview Prerequisite Chain"><Eye className="w-4 h-4" /></button>
                      {d.status === 'ACTIVE' && (
                        <button type="button" onClick={() => onDeactivate(d.id)} className="p-1.5 rounded-lg text-slate-400 hover:text-amber-600 hover:bg-amber-50 cursor-pointer" title="Deactivate"><PowerOff className="w-4 h-4" /></button>
                      )}
                      <button type="button" onClick={() => { if (window.confirm('Remove this dependency?')) void onDelete(d.id, false); }} className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer" title="Remove"><Trash2 className="w-4 h-4" /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <DependencyFormModal isOpen={formOpen} onClose={() => setFormOpen(false)} onCreate={onCreate} />
      <DependencyPreviewModal featureId={previewFeatureId} onClose={() => setPreviewFeatureId(null)} />
    </div>
  );
};
