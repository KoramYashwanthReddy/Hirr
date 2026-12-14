import React, { useState, useMemo } from 'react';
import { Target, Archive, ShieldCheck, ShieldAlert, Flag, Server, Plus, Pencil, FlaskConical, Power, Search } from 'lucide-react';
import type { TargetingRuleItem, FeatureFlagItem, EnvironmentItem } from '../../../types/system-admin-features.types';
import type { CreateTargetingRulePayload } from '../../../types/system-admin-features-extra.types';
import { TargetingRuleFormModal } from './TargetingRuleFormModal';
import { TargetingPreviewModal } from './TargetingPreviewModal';

interface Props {
  rules: TargetingRuleItem[];
  loading: boolean;
  onCreate: (payload: CreateTargetingRulePayload) => Promise<TargetingRuleItem | null>;
  onUpdate: (ruleId: number, payload: Partial<CreateTargetingRulePayload>) => Promise<TargetingRuleItem | null>;
  onToggleStatus: (ruleId: number, currentStatus: TargetingRuleItem['status']) => Promise<boolean>;
  onArchive: (ruleId: number) => Promise<boolean>;
  features?: FeatureFlagItem[];
  environments?: EnvironmentItem[];
  selectedFeatureId?: number | null;
  onSelectFeatureId?: (id: number) => void;
  selectedEnvironmentId?: number | null;
  onSelectEnvironmentId?: (id: number) => void;
}

export const TargetingRulesTable: React.FC<Props> = ({
  rules, loading, onCreate, onUpdate, onToggleStatus, onArchive,
  features = [], environments = [], selectedFeatureId = null, onSelectFeatureId,
  selectedEnvironmentId = null, onSelectEnvironmentId,
}) => {
  const [search, setSearch] = useState('');
  const [effectFilter, setEffectFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<TargetingRuleItem | null>(null);
  const [previewOpen, setPreviewOpen] = useState(false);

  const filtered = useMemo(() => rules.filter((r) => {
    const q = search.trim().toLowerCase();
    const matchSearch = !q || r.name.toLowerCase().includes(q) || (r.subjectReference || '').toLowerCase().includes(q);
    const matchEffect = effectFilter === 'ALL' || r.effect === effectFilter;
    const matchStatus = statusFilter === 'ALL' || r.status === statusFilter;
    return matchSearch && matchEffect && matchStatus;
  }), [rules, search, effectFilter, statusFilter]);

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2.5">
            {features.length > 0 && onSelectFeatureId && (
              <div className="flex items-center gap-1.5">
                <Flag className="w-3.5 h-3.5 text-blue-600" />
                <select value={selectedFeatureId ?? ''} onChange={(e) => onSelectFeatureId(Number(e.target.value))} className="py-1.5 px-3 text-xs font-semibold rounded-xl border border-slate-200 bg-slate-50 text-slate-800">
                  {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
                </select>
              </div>
            )}
            {environments.length > 0 && onSelectEnvironmentId && (
              <div className="flex items-center gap-1.5">
                <Server className="w-3.5 h-3.5 text-indigo-600" />
                <select value={selectedEnvironmentId ?? ''} onChange={(e) => onSelectEnvironmentId(Number(e.target.value))} className="py-1.5 px-3 text-xs font-semibold rounded-xl border border-slate-200 bg-slate-50 text-slate-800">
                  {environments.map((env) => <option key={env.id} value={env.id}>{env.name}</option>)}
                </select>
              </div>
            )}
          </div>
          <div className="flex items-center gap-2">
            <button type="button" onClick={() => setPreviewOpen(true)} disabled={!selectedFeatureId || !selectedEnvironmentId} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 cursor-pointer">
              <FlaskConical className="w-3.5 h-3.5 text-indigo-600" /> Preview Targeting
            </button>
            <button type="button" onClick={() => { setEditing(null); setFormOpen(true); }} disabled={!selectedFeatureId || !selectedEnvironmentId} className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
              <Plus className="w-3.5 h-3.5" /> Create Rule
            </button>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <div className="relative flex-1 min-w-[200px] max-w-xs">
            <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Filter rules by name or subject..." className="w-full pl-8 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
          </div>
          <select value={effectFilter} onChange={(e) => setEffectFilter(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
            <option value="ALL">All Effects</option><option value="INCLUDE">INCLUDE</option><option value="EXCLUDE">EXCLUDE</option>
          </select>
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
            <option value="ALL">All Statuses</option><option value="ACTIVE">ACTIVE</option><option value="INACTIVE">INACTIVE</option><option value="ARCHIVED">ARCHIVED</option>
          </select>
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading targeting rule matrix...</span>
        </div>
      ) : filtered.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Target className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No targeting rules matched for this flag &amp; environment.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Priority</th>
                <th className="py-3 px-4">Rule Name</th>
                <th className="py-3 px-4">Subject &amp; Scope</th>
                <th className="py-3 px-4">Conditions</th>
                <th className="py-3 px-4">Effect &amp; Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filtered.map((r) => {
                const isInclude = r.effect === 'INCLUDE' || r.effect === 'ALLOW';
                return (
                  <tr key={r.id} className="hover:bg-slate-50/70 transition-colors">
                    <td className="py-3.5 px-4 font-mono font-bold text-slate-900">#{r.priority}</td>
                    <td className="py-3.5 px-4">
                      <div className="font-semibold text-slate-800">{r.name}</div>
                      {r.description && <div className="text-[11px] text-slate-400 mt-0.5">{r.description}</div>}
                    </td>
                    <td className="py-3.5 px-4">
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{r.subjectType}</span>
                      {(r.subjectDisplayName || r.subjectReference) && <span className="ml-1.5 text-slate-600 font-medium">{r.subjectDisplayName || r.subjectReference}</span>}
                    </td>
                    <td className="py-3.5 px-4 font-mono text-[11px] text-slate-500 max-w-xs truncate">{r.conditionsJson || 'Direct match'}</td>
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-1.5">
                        <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold border ${isInclude ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-rose-50 text-rose-700 border-rose-200'}`}>
                          {isInclude ? <ShieldCheck className="w-3 h-3" /> : <ShieldAlert className="w-3 h-3" />}
                          {r.effect}
                        </span>
                        <span className="text-[10px] font-bold text-slate-500">{r.status}</span>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      {r.status !== 'ARCHIVED' && (
                        <>
                          <button type="button" onClick={() => onToggleStatus(r.id, r.status)} className="p-1.5 rounded-lg text-slate-400 hover:text-emerald-600 hover:bg-emerald-50 cursor-pointer" title="Toggle Active/Inactive"><Power className="w-4 h-4" /></button>
                          <button type="button" onClick={() => { setEditing(r); setFormOpen(true); }} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="Edit Rule"><Pencil className="w-4 h-4" /></button>
                          <button type="button" onClick={() => onArchive(r.id)} className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer" title="Archive Rule"><Archive className="w-4 h-4" /></button>
                        </>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <TargetingRuleFormModal isOpen={formOpen} editing={editing} onClose={() => setFormOpen(false)} onCreate={onCreate} onUpdate={onUpdate} />
      <TargetingPreviewModal isOpen={previewOpen} featureId={selectedFeatureId} environmentId={selectedEnvironmentId} onClose={() => setPreviewOpen(false)} />
    </div>
  );
};
