import React, { useState } from 'react';
import { Flag, Search, Filter, Plus, CheckCircle2, XCircle, Archive, ArrowUpDown } from 'lucide-react';
import { FeatureFlagItem } from '../../../types/system-admin-features.types';

interface Props {
  features: FeatureFlagItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  category: string;
  onCategoryChange: (v: string) => void;
  onToggle: (id: number) => Promise<boolean>;
  onArchive: (id: number) => Promise<boolean>;
  onOpenCreate: () => void;
  onRefresh: () => void;
}

export const FeatureFlagsTable: React.FC<Props> = ({
  features,
  loading,
  search,
  onSearchChange,
  category,
  onCategoryChange,
  onToggle,
  onArchive,
  onOpenCreate,
}) => {
  const [actingId, setActingId] = useState<number | null>(null);

  const handleToggle = async (id: number) => {
    setActingId(id);
    try {
      await onToggle(id);
    } finally {
      setActingId(null);
    }
  };

  const categories = ['ALL', 'CORE', 'BILLING', 'EXPERIMENT', 'BETA', 'OPS', 'SECURITY'];

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      {/* Table Toolbar */}
      <div className="p-5 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex flex-1 items-center gap-3">
          <div className="relative flex-1 max-w-sm">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search flags by key, name, owner..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20 text-slate-800"
            />
          </div>
          <div className="flex items-center gap-1.5">
            <Filter className="w-3.5 h-3.5 text-slate-400" />
            <select
              value={category}
              onChange={(e) => onCategoryChange(e.target.value)}
              className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 focus:outline-none"
            >
              {categories.map((c) => (
                <option key={c} value={c}>{c === 'ALL' ? 'All Categories' : c}</option>
              ))}
            </select>
          </div>
        </div>

        <button
          type="button"
          onClick={onOpenCreate}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 transition-colors shadow-xs shadow-blue-600/20 cursor-pointer self-start md:self-auto"
        >
          <Plus className="w-3.5 h-3.5" />
          <span>New Feature Flag</span>
        </button>
      </div>

      {/* Table */}
      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading feature flag directory...</span>
        </div>
      ) : features.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Flag className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No feature flags matched your filter criteria.</p>
          <p className="text-slate-400 mt-1">Create a new flag or adjust query parameters.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Flag Key &amp; Name</th>
                <th className="py-3 px-4">Category</th>
                <th className="py-3 px-4">Environment</th>
                <th className="py-3 px-4">Rollout</th>
                <th className="py-3 px-4">State</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {features.map((f) => (
                <tr key={f.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-2">
                      <span className="font-mono font-bold text-slate-900 bg-slate-100 px-2 py-0.5 rounded text-[11px]">
                        {f.flagKey}
                      </span>
                    </div>
                    <div className="font-medium text-slate-800 mt-1">{f.name}</div>
                    {(f.description || f.desc) && (
                      <div className="text-[11px] text-slate-400 mt-0.5 max-w-md truncate">
                        {f.description || f.desc}
                      </div>
                    )}
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
                      {f.category || 'GENERAL'}
                    </span>
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
                      {f.environment || f.env || 'ALL'}
                    </span>
                  </td>
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-2">
                      <div className="w-16 bg-slate-100 rounded-full h-1.5 overflow-hidden">
                        <div
                          className="bg-blue-600 h-1.5 rounded-full"
                          style={{ width: `${f.rolloutPercentage ?? (f.enabled ? 100 : 0)}%` }}
                        />
                      </div>
                      <span className="font-mono text-[11px] text-slate-600">
                        {f.rolloutPercentage ?? (f.enabled ? 100 : 0)}%
                      </span>
                    </div>
                  </td>
                  <td className="py-3.5 px-4">
                    <button
                      type="button"
                      disabled={actingId === f.id}
                      onClick={() => handleToggle(f.id)}
                      className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-xl text-xs font-bold transition-colors cursor-pointer border ${
                        f.enabled
                          ? 'bg-emerald-50 text-emerald-700 border-emerald-200 hover:bg-emerald-100'
                          : 'bg-slate-100 text-slate-600 border-slate-200 hover:bg-slate-200'
                      }`}
                    >
                      {f.enabled ? <CheckCircle2 className="w-3.5 h-3.5" /> : <XCircle className="w-3.5 h-3.5" />}
                      <span>{f.enabled ? 'Enabled' : 'Disabled'}</span>
                    </button>
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    <button
                      type="button"
                      onClick={() => onArchive(f.id)}
                      title="Archive flag"
                      className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 transition-colors"
                    >
                      <Archive className="w-4 h-4" />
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
