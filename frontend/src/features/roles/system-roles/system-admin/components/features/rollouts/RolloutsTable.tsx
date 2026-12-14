import React, { useState } from 'react';
import { Sliders, Search, Play, Pause, Square, Plus, Pencil, FlaskConical, Archive } from 'lucide-react';
import type { RolloutItem, CreateRolloutPayload } from '../../../types/system-admin-features.types';
import type { UpdateRolloutPayload } from '../../../types/system-admin-features-extra.types';
import { RolloutFormModal } from './RolloutFormModal';
import { RolloutPreviewModal } from './RolloutPreviewModal';

interface Props {
  rollouts: RolloutItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  rolloutUnit: string;
  onRolloutUnitChange: (v: string) => void;
  page: number;
  total: number;
  onPageChange: (p: number) => void;
  onUpdateStatus: (id: number, action: 'activate' | 'pause' | 'resume' | 'stop' | 'archive') => Promise<boolean>;
  onCreate: (payload: CreateRolloutPayload) => Promise<RolloutItem | null>;
  onUpdate: (id: number, payload: UpdateRolloutPayload) => Promise<RolloutItem | null>;
}

export const RolloutsTable: React.FC<Props> = ({
  rollouts, loading, search, onSearchChange, status, onStatusChange,
  rolloutUnit, onRolloutUnitChange, page, total, onPageChange,
  onUpdateStatus, onCreate, onUpdate,
}) => {
  const [actingId, setActingId] = useState<number | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<RolloutItem | null>(null);
  const [previewing, setPreviewing] = useState<RolloutItem | null>(null);

  const totalPages = Math.max(1, Math.ceil(total / 10));

  const handleAction = async (id: number, action: 'activate' | 'pause' | 'resume' | 'stop' | 'archive') => {
    setActingId(id);
    try { await onUpdateStatus(id, action); } finally { setActingId(null); }
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap flex-1 items-center gap-2.5">
          <div className="relative flex-1 min-w-[200px] max-w-xs">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text" value={search} onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search rollouts by name, flag key..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
            {['ALL', 'ACTIVE', 'PAUSED', 'STOPPED', 'DRAFT', 'ARCHIVED'].map((s) => (
              <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>
            ))}
          </select>
          <select value={rolloutUnit} onChange={(e) => onRolloutUnitChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
            {['ALL', 'USER', 'COMPANY'].map((u) => (
              <option key={u} value={u}>{u === 'ALL' ? 'All Units' : u}</option>
            ))}
          </select>
        </div>
        <button type="button" onClick={() => { setEditing(null); setFormOpen(true); }} className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
          <Plus className="w-3.5 h-3.5" /> Create Rollout
        </button>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading rollout configurations...</span>
        </div>
      ) : rollouts.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Sliders className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No progressive rollouts matched.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Rollout Plan &amp; Flag</th>
                <th className="py-3 px-4">Environment</th>
                <th className="py-3 px-4">Traffic Allocation</th>
                <th className="py-3 px-4">Hashing Unit</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4 text-right">Controls</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {rollouts.map((r) => (
                <tr key={r.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4">
                    <div className="font-bold text-slate-900">{r.name}</div>
                    <div className="font-mono text-[11px] text-blue-600 mt-0.5">{r.featureFlagKey}</div>
                    {r.description && <div className="text-[11px] text-slate-400 mt-0.5">{r.description}</div>}
                  </td>
                  <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">{r.environmentKey || '—'}</span></td>
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-2">
                      <div className="w-20 bg-slate-100 rounded-full h-2 overflow-hidden">
                        <div className="bg-emerald-500 h-2 rounded-full" style={{ width: `${r.rolloutPercentage}%` }} />
                      </div>
                      <span className="font-bold font-mono text-slate-800">{r.rolloutPercentage}%</span>
                    </div>
                  </td>
                  <td className="py-3.5 px-4 font-mono text-slate-600 text-[11px]">{r.rolloutUnit}</td>
                  <td className="py-3.5 px-4">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                      r.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' :
                      r.status === 'PAUSED' ? 'bg-amber-50 text-amber-700 border-amber-200' :
                      r.status === 'DRAFT' ? 'bg-slate-100 text-slate-700 border-slate-200' :
                      'bg-rose-50 text-rose-700 border-rose-200'
                    }`}>{r.status}</span>
                  </td>
                  <td className="py-3.5 px-4 text-right whitespace-nowrap">
                    <div className="inline-flex items-center gap-1">
                      <button type="button" onClick={() => setPreviewing(r)} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-blue-50 text-slate-600 hover:text-blue-700 cursor-pointer" title="Test Bucket Hash"><FlaskConical className="w-3.5 h-3.5" /></button>
                      <button type="button" onClick={() => { setEditing(r); setFormOpen(true); }} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-100 text-slate-600 cursor-pointer" title="Edit Rollout"><Pencil className="w-3.5 h-3.5" /></button>
                      {r.status !== 'ACTIVE' && r.status !== 'ARCHIVED' && (
                        <button type="button" disabled={actingId === r.id} onClick={() => handleAction(r.id, r.status === 'PAUSED' ? 'resume' : 'activate')} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-emerald-50 text-slate-600 hover:text-emerald-700 cursor-pointer" title="Activate / Resume"><Play className="w-3.5 h-3.5" /></button>
                      )}
                      {r.status === 'ACTIVE' && (
                        <button type="button" disabled={actingId === r.id} onClick={() => handleAction(r.id, 'pause')} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-amber-50 text-slate-600 hover:text-amber-700 cursor-pointer" title="Pause"><Pause className="w-3.5 h-3.5" /></button>
                      )}
                      <button type="button" disabled={actingId === r.id || r.status === 'STOPPED' || r.status === 'ARCHIVED'} onClick={() => handleAction(r.id, 'stop')} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-rose-50 text-slate-600 hover:text-rose-700 disabled:opacity-40 cursor-pointer" title="Emergency Stop"><Square className="w-3.5 h-3.5" /></button>
                      {r.status !== 'ACTIVE' && r.status !== 'ARCHIVED' && (
                        <button type="button" disabled={actingId === r.id} onClick={() => handleAction(r.id, 'archive')} className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-100 text-slate-500 cursor-pointer" title="Archive"><Archive className="w-3.5 h-3.5" /></button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="px-5 py-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
        <span>Showing {rollouts.length} of {total} rollouts</span>
        <div className="flex items-center gap-2">
          <button type="button" disabled={page <= 0} onClick={() => onPageChange(page - 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Prev</button>
          <span className="font-mono">{page + 1} / {totalPages}</span>
          <button type="button" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Next</button>
        </div>
      </div>

      <RolloutFormModal isOpen={formOpen} editing={editing} onClose={() => setFormOpen(false)} onCreate={onCreate} onUpdate={onUpdate} />
      <RolloutPreviewModal rollout={previewing} onClose={() => setPreviewing(null)} />
    </div>
  );
};
