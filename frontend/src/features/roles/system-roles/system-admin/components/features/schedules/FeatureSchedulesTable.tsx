import React, { useState } from 'react';
import { Calendar, Ban, Clock, Plus, Pencil, RotateCw, Eye, Search } from 'lucide-react';
import type { FeatureScheduleItem } from '../../../types/system-admin-features.types';
import type { FeatureScheduleStats, CreateFeatureSchedulePayload } from '../../../types/system-admin-features-extra.types';
import { ScheduleFormModal } from './ScheduleFormModal';
import { ScheduleDetailsModal } from './ScheduleDetailsModal';

interface Props {
  schedules: FeatureScheduleItem[];
  stats: FeatureScheduleStats | null;
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  operationType: string;
  onOperationTypeChange: (v: string) => void;
  page: number;
  total: number;
  onPageChange: (p: number) => void;
  onCreate: (payload: CreateFeatureSchedulePayload) => Promise<FeatureScheduleItem | null>;
  onUpdate: (id: number, payload: Partial<CreateFeatureSchedulePayload>) => Promise<FeatureScheduleItem | null>;
  onCancel: (id: number, reason?: string) => Promise<boolean>;
  onRetry: (id: number) => Promise<boolean>;
}

export const FeatureSchedulesTable: React.FC<Props> = ({
  schedules, stats, loading, search, onSearchChange, status, onStatusChange,
  operationType, onOperationTypeChange, page, total, onPageChange,
  onCreate, onUpdate, onCancel, onRetry,
}) => {
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<FeatureScheduleItem | null>(null);
  const [detailsItem, setDetailsItem] = useState<FeatureScheduleItem | null>(null);
  const totalPages = Math.max(1, Math.ceil(total / 10));

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'TOTAL SCHEDULES', val: stats?.totalSchedules ?? 0, tone: 'text-slate-900' },
          { label: 'UPCOMING / SCHEDULED', val: stats?.upcomingSchedules ?? stats?.scheduledCount ?? 0, tone: 'text-blue-700' },
          { label: 'COMPLETED', val: stats?.completedSchedules ?? 0, tone: 'text-emerald-700' },
          { label: 'FAILED', val: stats?.failedSchedules ?? 0, tone: 'text-rose-700' },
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
            <div className="relative flex-1 min-w-[190px] max-w-xs">
              <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
              <input value={search} onChange={(e) => onSearchChange(e.target.value)} placeholder="Search schedules..." className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
            </div>
            <select value={status} onChange={(e) => onStatusChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'SCHEDULED', 'DRAFT', 'EXECUTING', 'COMPLETED', 'FAILED', 'CANCELLED'].map((s) => (
                <option key={s} value={s}>{s === 'ALL' ? 'All Statuses' : s}</option>
              ))}
            </select>
            <select value={operationType} onChange={(e) => onOperationTypeChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'FEATURE_ACTIVATE', 'FEATURE_DEACTIVATE', 'ROLLOUT_PERCENTAGE_UPDATE', 'ENVIRONMENT_CONFIG_UPDATE', 'ROLLOUT_STATUS_CHANGE'].map((op) => (
                <option key={op} value={op}>{op === 'ALL' ? 'All Operations' : op}</option>
              ))}
            </select>
          </div>
          <button type="button" onClick={() => { setEditing(null); setFormOpen(true); }} className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer">
            <Plus className="w-3.5 h-3.5" /> Schedule Change
          </button>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 text-xs">Loading scheduled feature transitions...</div>
        ) : schedules.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            <Calendar className="w-10 h-10 text-slate-300 mx-auto mb-3" />
            <p className="font-semibold text-slate-700">No feature release schedules found.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                  <th className="py-3 px-4">Schedule Name</th>
                  <th className="py-3 px-4">Feature Flag</th>
                  <th className="py-3 px-4">Operation</th>
                  <th className="py-3 px-4">Execution Time</th>
                  <th className="py-3 px-4">Attempts</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {schedules.map((s) => (
                  <tr key={s.id} className="hover:bg-slate-50/70">
                    <td className="py-3.5 px-4">
                      <div className="font-bold text-slate-900">{s.name}</div>
                      {s.description && <div className="text-[11px] text-slate-400 mt-0.5">{s.description}</div>}
                    </td>
                    <td className="py-3.5 px-4 font-mono font-bold text-blue-600">{s.featureFlagKey}</td>
                    <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">{s.operationType}</span></td>
                    <td className="py-3.5 px-4 text-slate-600 font-mono text-[11px] inline-flex items-center gap-1.5 mt-2">
                      <Clock className="w-3.5 h-3.5 text-slate-400" />
                      {s.scheduledTimeFormatted || new Date(s.scheduledTime).toLocaleString()}
                    </td>
                    <td className="py-3.5 px-4 font-mono text-slate-600">{s.attemptCount} / {s.maxRetries}</td>
                    <td className="py-3.5 px-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{s.status}</span></td>
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <button type="button" onClick={() => setDetailsItem(s)} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="Details & History"><Eye className="w-4 h-4" /></button>
                      {(s.status === 'SCHEDULED' || s.status === 'DRAFT' || s.status === 'PENDING') && (
                        <>
                          <button type="button" onClick={() => { setEditing(s); setFormOpen(true); }} className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer" title="Edit"><Pencil className="w-4 h-4" /></button>
                          <button type="button" onClick={() => onCancel(s.id)} className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer" title="Cancel"><Ban className="w-4 h-4" /></button>
                        </>
                      )}
                      {s.status === 'FAILED' && (
                        <button type="button" onClick={() => onRetry(s.id)} className="p-1.5 rounded-lg text-slate-400 hover:text-emerald-600 hover:bg-emerald-50 cursor-pointer" title="Retry"><RotateCw className="w-4 h-4" /></button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="px-5 py-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
          <span>Showing {schedules.length} of {total} schedules</span>
          <div className="flex items-center gap-2">
            <button type="button" disabled={page <= 0} onClick={() => onPageChange(page - 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Prev</button>
            <span className="font-mono">{page + 1} / {totalPages}</span>
            <button type="button" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Next</button>
          </div>
        </div>
      </div>

      <ScheduleFormModal isOpen={formOpen} editing={editing} onClose={() => setFormOpen(false)} onCreate={onCreate} onUpdate={onUpdate} />
      <ScheduleDetailsModal schedule={detailsItem} onClose={() => setDetailsItem(null)} onRetry={onRetry} onCancel={onCancel} />
    </div>
  );
};
