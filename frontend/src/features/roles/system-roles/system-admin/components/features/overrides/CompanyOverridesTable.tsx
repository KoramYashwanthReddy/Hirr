import React, { useState } from 'react';
import { Building2, Search, ShieldOff, Plus, Pencil, History, Stethoscope } from 'lucide-react';
import type {
  CompanyOverrideItem, CompanyOverrideStats, CreateCompanyOverridePayload,
} from '../../../types/system-admin-features.types';
import { OverrideFormModal } from './OverrideFormModal';
import { OverrideHistoryModal } from './OverrideHistoryModal';
import { OverrideDiagnosticModal } from './OverrideDiagnosticModal';

interface Props {
  overrides: CompanyOverrideItem[];
  stats: CompanyOverrideStats | null;
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  overrideType: string;
  onOverrideTypeChange: (v: string) => void;
  page: number;
  total: number;
  onPageChange: (p: number) => void;
  onCreate: (payload: CreateCompanyOverridePayload) => Promise<CompanyOverrideItem | null>;
  onUpdate: (id: number, payload: Partial<CreateCompanyOverridePayload>) => Promise<CompanyOverrideItem | null>;
  onRevoke: (id: number, reason?: string) => Promise<boolean>;
}

export const CompanyOverridesTable: React.FC<Props> = ({
  overrides, stats, loading, search, onSearchChange, status, onStatusChange,
  overrideType, onOverrideTypeChange, page, total, onPageChange,
  onCreate, onUpdate, onRevoke,
}) => {
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<CompanyOverrideItem | null>(null);
  const [historyItem, setHistoryItem] = useState<CompanyOverrideItem | null>(null);
  const [diagOpen, setDiagOpen] = useState(false);

  const totalPages = Math.max(1, Math.ceil(total / 10));

  const handleRevoke = async (o: CompanyOverrideItem) => {
    const reason = window.prompt(`Revoke override for ${o.companyName}? Optional reason:`);
    if (reason === null) return;
    await onRevoke(o.id, reason || undefined);
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'TOTAL OVERRIDES', val: stats?.totalOverrides ?? 0, tone: 'text-slate-900' },
          { label: 'ACTIVE TENANT GATES', val: stats?.activeOverrides ?? 0, tone: 'text-emerald-700' },
          { label: 'SCHEDULED', val: stats?.scheduledOverrides ?? 0, tone: 'text-blue-700' },
          { label: 'EXPIRED / REVOKED', val: (stats?.expiredOverrides ?? 0) + (stats?.revokedOverrides ?? 0), tone: 'text-slate-600' },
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
              <input type="text" value={search} onChange={(e) => onSearchChange(e.target.value)} placeholder="Search company, flag key..." className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
            </div>
            <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'ACTIVE', 'SCHEDULED', 'DRAFT', 'EXPIRED', 'REVOKED'].map((s) => <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>)}
            </select>
            <select value={overrideType} onChange={(e) => onOverrideTypeChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'ENABLE', 'DISABLE', 'ROLLOUT_PERCENTAGE'].map((t) => <option key={t} value={t}>{t === 'ALL' ? 'All Types' : t}</option>)}
            </select>
          </div>
          <div className="flex items-center gap-2">
            <button type="button" onClick={() => setDiagOpen(true)} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 cursor-pointer">
              <Stethoscope className="w-3.5 h-3.5 text-blue-600" /> Diagnostic Check
            </button>
            <button type="button" onClick={() => { setEditing(null); setFormOpen(true); }} className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
              <Plus className="w-3.5 h-3.5" /> Create Override
            </button>
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 text-xs">Loading tenant overrides...</div>
        ) : overrides.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            <Building2 className="w-10 h-10 text-slate-300 mx-auto mb-3" />
            <p className="font-semibold text-slate-700">No tenant feature overrides active.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                  <th className="py-3 px-4">Company</th>
                  <th className="py-3 px-4">Target Flag</th>
                  <th className="py-3 px-4">Directive</th>
                  <th className="py-3 px-4">Validity Window</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {overrides.map((o) => (
                  <tr key={o.id} className="hover:bg-slate-50/70">
                    <td className="py-3.5 px-4">
                      <div className="font-bold text-slate-900">{o.companyName}</div>
                      <div className="font-mono text-[10px] text-slate-400">Company #{o.companyId}</div>
                    </td>
                    <td className="py-3.5 px-4">
                      <div className="font-mono font-bold text-blue-600">{o.featureFlagKey}</div>
                      <div className="text-[11px] text-slate-400">{o.environmentKey || 'Global'}</div>
                    </td>
                    <td className="py-3.5 px-4">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${o.overrideType === 'ENABLE' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : o.overrideType === 'DISABLE' ? 'bg-rose-50 text-rose-700 border-rose-200' : 'bg-blue-50 text-blue-700 border-blue-200'}`}>
                        {o.overrideType}{o.rolloutPercentage !== undefined ? ` (${o.rolloutPercentage}%)` : ''}
                      </span>
                      {o.reason && <div className="text-[11px] text-slate-500 mt-1 max-w-xs truncate">{o.reason}</div>}
                    </td>
                    <td className="py-3.5 px-4 text-[11px] text-slate-500">
                      <div>{o.startsAt ? `From ${new Date(o.startsAt).toLocaleDateString()}` : 'Immediate'}</div>
                      <div>{o.expiresAt ? `Until ${new Date(o.expiresAt).toLocaleDateString()}` : 'Indefinite'}</div>
                    </td>
                    <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{o.status}</span></td>
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <button type="button" onClick={() => setHistoryItem(o)} className="p-1.5 rounded-lg text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 cursor-pointer" title="History"><History className="w-4 h-4" /></button>
                      {o.status !== 'REVOKED' && o.status !== 'EXPIRED' && (
                        <>
                          <button type="button" onClick={() => { setEditing(o); setFormOpen(true); }} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="Edit"><Pencil className="w-4 h-4" /></button>
                          <button type="button" onClick={() => handleRevoke(o)} className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer" title="Revoke"><ShieldOff className="w-4 h-4" /></button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="px-5 py-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
          <span>Showing {overrides.length} of {total} overrides</span>
          <div className="flex items-center gap-2">
            <button type="button" disabled={page <= 0} onClick={() => onPageChange(page - 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Prev</button>
            <span className="font-mono">{page + 1} / {totalPages}</span>
            <button type="button" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Next</button>
          </div>
        </div>
      </div>

      <OverrideFormModal isOpen={formOpen} editing={editing} onClose={() => setFormOpen(false)} onCreate={onCreate} onUpdate={onUpdate} />
      <OverrideHistoryModal overrideItem={historyItem} onClose={() => setHistoryItem(null)} />
      <OverrideDiagnosticModal isOpen={diagOpen} onClose={() => setDiagOpen(false)} />
    </div>
  );
};
