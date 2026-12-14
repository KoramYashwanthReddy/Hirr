import React, { useState } from 'react';
import { Flag, Search, Filter, Plus, CheckCircle2, XCircle, Archive, Pencil, History, Eye, Download, RotateCcw } from 'lucide-react';
import type { FeatureFlagItem, EnvironmentItem } from '../../../types/system-admin-features.types';
import type { UpdateFeatureFlagPayload } from '../../../types/system-admin-features-extra.types';
import { FeatureFlagDetailsModal } from './FeatureFlagDetailsModal';
import { EditFeatureFlagModal } from './EditFeatureFlagModal';
import { FeatureFlagHistoryModal } from './FeatureFlagHistoryModal';

interface Props {
  features: FeatureFlagItem[];
  environments: EnvironmentItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  category: string;
  onCategoryChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  page: number;
  size: number;
  total: number;
  onPageChange: (p: number) => void;
  onSizeChange: (s: number) => void;
  onResetFilters: () => void;
  onToggle: (id: number) => Promise<boolean>;
  onUpdate: (id: number, payload: UpdateFeatureFlagPayload) => Promise<FeatureFlagItem | null>;
  onArchive: (id: number, reason?: string) => Promise<boolean>;
  onOpenCreate: () => void;
}

export const FeatureFlagsTable: React.FC<Props> = ({
  features, environments, loading, search, onSearchChange, category, onCategoryChange,
  status, onStatusChange, page, size, total, onPageChange, onSizeChange, onResetFilters,
  onToggle, onUpdate, onArchive, onOpenCreate,
}) => {
  const [actingId, setActingId] = useState<number | null>(null);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [detailsFlag, setDetailsFlag] = useState<FeatureFlagItem | null>(null);
  const [editFlag, setEditFlag] = useState<FeatureFlagItem | null>(null);
  const [historyFlag, setHistoryFlag] = useState<FeatureFlagItem | null>(null);

  const totalPages = Math.max(1, Math.ceil(total / size));
  const categoryOptions = Array.from(
    new Set(
      [...features.map((f) => f.category).filter(Boolean), category !== 'ALL' ? category : '']
        .filter(Boolean)
    )
  ).sort();

  const handleToggle = async (id: number) => {
    setActingId(id);
    try { await onToggle(id); } finally { setActingId(null); }
  };

  const handleArchive = async (f: FeatureFlagItem) => {
    const reason = window.prompt(`Archive feature flag "${f.flagKey}"? Optional reason:`);
    if (reason === null) return;
    setActingId(f.id);
    try { await onArchive(f.id, reason || undefined); } finally { setActingId(null); }
  };

  const handleBulkToggle = async () => {
    for (const id of selectedIds) await onToggle(id);
    setSelectedIds([]);
  };

  const exportCsv = () => {
    const rows = ['flagKey,name,category,environment,status,rolloutPercentage,owner'].concat(
      features.map((f) => `"${f.flagKey}","${f.name}","${f.category}","${f.environment || f.env || ''}","${f.status}",${f.rolloutPercentage ?? 0},"${f.owner || ''}"`)
    );
    const blob = new Blob([rows.join('\n')], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `feature-flags-page-${page + 1}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap flex-1 items-center gap-2.5">
          <div className="relative flex-1 min-w-[200px] max-w-xs">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text" value={search} onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search flags by key, name, owner..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none text-slate-800"
            />
          </div>
          <div className="flex items-center gap-1.5">
            <Filter className="w-3.5 h-3.5 text-slate-400" />
            <select value={category} onChange={(e) => onCategoryChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
              <option value="ALL">All Categories</option>
              {categoryOptions.map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
            <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
              {['ALL', 'ENABLED', 'DISABLED', 'ARCHIVED'].map((s) => (
                <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>
              ))}
            </select>
            <button type="button" onClick={onResetFilters} className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 cursor-pointer">
              <RotateCcw className="w-3 h-3" /> Reset
            </button>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {selectedIds.length > 0 && (
            <button type="button" onClick={handleBulkToggle} className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-800 text-white hover:bg-slate-900 cursor-pointer">
              Toggle Selected ({selectedIds.length})
            </button>
          )}
          <button type="button" onClick={exportCsv} disabled={features.length === 0} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 disabled:opacity-40 cursor-pointer">
            <Download className="w-3.5 h-3.5" /> Export CSV
          </button>
          <button type="button" onClick={onOpenCreate} className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
            <Plus className="w-3.5 h-3.5" /> New Feature Flag
          </button>
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading feature flag directory...</span>
        </div>
      ) : features.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Flag className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No feature flags matched your filter criteria.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-3 w-8">
                  <input type="checkbox" checked={selectedIds.length === features.length && features.length > 0} onChange={(e) => setSelectedIds(e.target.checked ? features.map((f) => f.id) : [])} />
                </th>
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
                  <td className="py-3.5 px-3">
                    <input type="checkbox" checked={selectedIds.includes(f.id)} onChange={(e) => setSelectedIds((prev) => e.target.checked ? [...prev, f.id] : prev.filter((x) => x !== f.id))} />
                  </td>
                  <td className="py-3.5 px-4">
                    <button type="button" onClick={() => setDetailsFlag(f)} className="font-mono font-bold text-slate-900 bg-slate-100 hover:bg-blue-50 hover:text-blue-700 px-2 py-0.5 rounded text-[11px] cursor-pointer">
                      {f.flagKey}
                    </button>
                    <div className="font-medium text-slate-800 mt-1">{f.name}</div>
                    {(f.description || f.desc) && <div className="text-[11px] text-slate-400 mt-0.5 max-w-md truncate">{f.description || f.desc}</div>}
                  </td>
                  <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{f.category || '—'}</span></td>
                  <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">{f.environment || f.env || '—'}</span></td>
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-2">
                      <div className="w-16 bg-slate-100 rounded-full h-1.5 overflow-hidden">
                        <div className="bg-blue-600 h-1.5 rounded-full" style={{ width: `${f.rolloutPercentage ?? (f.enabled ? 100 : 0)}%` }} />
                      </div>
                      <span className="font-mono text-[11px] text-slate-600">{f.rolloutPercentage ?? (f.enabled ? 100 : 0)}%</span>
                    </div>
                  </td>
                  <td className="py-3.5 px-4">
                    <button type="button" disabled={actingId === f.id} onClick={() => handleToggle(f.id)} className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-xl text-xs font-bold border cursor-pointer ${f.enabled ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-slate-100 text-slate-600 border-slate-200'}`}>
                      {f.enabled ? <CheckCircle2 className="w-3.5 h-3.5" /> : <XCircle className="w-3.5 h-3.5" />}
                      {f.enabled ? 'Enabled' : f.status === 'ARCHIVED' ? 'Archived' : 'Disabled'}
                    </button>
                  </td>
                  <td className="py-3.5 px-4 text-right whitespace-nowrap">
                    <button type="button" onClick={() => setDetailsFlag(f)} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="Details"><Eye className="w-4 h-4" /></button>
                    <button type="button" onClick={() => setEditFlag(f)} className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer" title="Edit"><Pencil className="w-4 h-4" /></button>
                    <button type="button" onClick={() => setHistoryFlag(f)} className="p-1.5 rounded-lg text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 cursor-pointer" title="History"><History className="w-4 h-4" /></button>
                    <button type="button" disabled={actingId === f.id || f.status === 'ARCHIVED'} onClick={() => handleArchive(f)} className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 disabled:opacity-30 cursor-pointer" title="Archive"><Archive className="w-4 h-4" /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="px-5 py-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
        <span>Showing {features.length} of {total} flags</span>
        <div className="flex items-center gap-2">
          <select value={size} onChange={(e) => onSizeChange(Number(e.target.value))} className="px-2 py-1 rounded-lg border border-slate-200 bg-white">
            {[10, 25, 50].map((s) => <option key={s} value={s}>{s} / page</option>)}
          </select>
          <button type="button" disabled={page <= 0} onClick={() => onPageChange(page - 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Prev</button>
          <span className="font-mono">{page + 1} / {totalPages}</span>
          <button type="button" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Next</button>
        </div>
      </div>

      <FeatureFlagDetailsModal flag={detailsFlag} onClose={() => setDetailsFlag(null)} onToggle={onToggle} onEdit={setEditFlag} onHistory={setHistoryFlag} onArchive={onArchive} />
      <EditFeatureFlagModal flag={editFlag} environments={environments} onClose={() => setEditFlag(null)} onSave={onUpdate} />
      <FeatureFlagHistoryModal flag={historyFlag} onClose={() => setHistoryFlag(null)} />
    </div>
  );
};
