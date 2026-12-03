import React, { useState } from 'react';
import { History } from 'lucide-react';
import type { JmlCase, JmlCaseStatus, JmlCaseType } from '../../../types/jml-lifecycle.types';

interface Props {
  cases: JmlCase[];
  loading: boolean;
  busy: boolean;
  readOnly: boolean;
  typeFilter: JmlCaseType | '';
  statusFilter: JmlCaseStatus | '';
  onTypeFilter: (t: JmlCaseType | '') => void;
  onStatusFilter: (s: JmlCaseStatus | '') => void;
  onApprove: (id: number, ref: string, ver: number) => void;
  onReject: (id: number, reason: string, ver: number) => void;
  onExecute: (id: number) => void;
  onVerify: (id: number, notes: string, ver: number) => void;
  onHistory: (id: number) => void;
}

const BADGE: Record<JmlCaseStatus, string> = {
  DRAFT: 'bg-slate-100 text-slate-700',
  PENDING_APPROVAL: 'bg-indigo-100 text-indigo-800',
  APPROVED: 'bg-sky-100 text-sky-800',
  SCHEDULED: 'bg-blue-100 text-blue-800',
  PROVISIONING_BLOCKED: 'bg-red-100 text-red-800',
  IN_PROGRESS: 'bg-amber-100 text-amber-800',
  COMPLETED: 'bg-emerald-100 text-emerald-800',
  PARTIAL_FAILURE: 'bg-orange-100 text-orange-800',
  FAILED: 'bg-rose-100 text-rose-800',
  VERIFIED: 'bg-teal-100 text-teal-800',
  REJECTED: 'bg-rose-100 text-rose-700',
  CANCELLED: 'bg-slate-100 text-slate-600',
};

export const JmlCasesTable: React.FC<Props> = ({
  cases, loading, busy, readOnly, typeFilter, statusFilter,
  onTypeFilter, onStatusFilter, onApprove, onReject, onExecute, onVerify, onHistory,
}) => {
  const [approvalRef, setApprovalRef] = useState('CHG-JML-001');
  const [notes, setNotes] = useState('');

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-semibold text-slate-900">Lifecycle Cases, Access Diff &amp; Provisioning Tasks</h2>
        <div className="flex flex-wrap gap-2">
          <select aria-label="Filter by case type" value={typeFilter} onChange={(e) => onTypeFilter(e.target.value as JmlCaseType | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Types</option>
            <option value="JOINER">JOINER</option>
            <option value="MOVER">MOVER</option>
            <option value="LEAVER">LEAVER</option>
            <option value="REHIRE">REHIRE</option>
          </select>
          <select aria-label="Filter by status" value={statusFilter} onChange={(e) => onStatusFilter(e.target.value as JmlCaseStatus | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Statuses</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="APPROVED">APPROVED</option>
            <option value="SCHEDULED">SCHEDULED</option>
            <option value="PROVISIONING_BLOCKED">PROVISIONING_BLOCKED</option>
            <option value="PARTIAL_FAILURE">PARTIAL_FAILURE</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="VERIFIED">VERIFIED</option>
          </select>
        </div>
      </div>

      {!readOnly && (
        <div className="grid gap-2 sm:grid-cols-2">
          <input type="text" value={approvalRef} onChange={(e) => setApprovalRef(e.target.value)} placeholder="Approval reference" aria-label="Approval reference" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="text" value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Rejection reason or completion verification notes" aria-label="Verification or rejection notes" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </div>
      )}

      {loading ? (
        <p className="py-6 text-center text-slate-500">Loading JML lifecycle cases...</p>
      ) : cases.length === 0 ? (
        <p className="py-6 text-center text-slate-500">No JML lifecycle cases match the selected filters.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead><tr className="border-b text-slate-500"><th className="py-2 pr-3">Case / Principal</th><th className="py-2 pr-3">Current vs Proposed / Removed</th><th className="py-2 pr-3">State &amp; Tasks</th><th className="py-2">Actions</th></tr></thead>
            <tbody>
              {cases.map((c) => (
                <tr key={c.id} className="border-b border-slate-100 align-top">
                  <td className="py-2.5 pr-3">
                    <div className="font-semibold text-slate-900">#{c.id} {c.caseType} · User #{c.principalId}</div>
                    <div className="text-[11px] text-slate-500">{c.identityCategory} · seq {c.eventSequence} · rev {c.securityRevision}</div>
                  </td>
                  <td className="py-2.5 pr-3 text-[11px] font-mono space-y-0.5">
                    <div>Curr: {c.currentRoles.join(', ') || 'none'}</div>
                    <div>Prop: {c.proposedRoles.join(', ') || 'none'}</div>
                    {c.removedRoles.length > 0 && <div className="text-rose-700">Remove: {c.removedRoles.join(', ')}</div>}
                  </td>
                  <td className="py-2.5 pr-3 space-y-1">
                    <span className={`inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${BADGE[c.status]}`}>{c.status}</span>
                    <div className="text-[11px] text-slate-500">{c.tasks.filter((t) => t.status === 'COMPLETED').length}/{c.tasks.length} tasks done</div>
                  </td>
                  <td className="py-2.5 flex flex-wrap gap-2">
                    <button type="button" disabled={busy} onClick={() => onHistory(c.id)} className="inline-flex items-center gap-1 text-blue-700 font-semibold hover:underline"><History size={12} />Audit</button>
                    {!readOnly && c.status === 'PENDING_APPROVAL' && (
                      <>
                        <button type="button" disabled={busy} onClick={() => onApprove(c.id, approvalRef.trim() || 'CHG-JML', c.version)} className="text-emerald-700 font-semibold hover:underline">Approve</button>
                        <button type="button" disabled={busy} onClick={() => onReject(c.id, notes.trim() || 'Rejected', c.version)} className="text-rose-700 font-semibold hover:underline">Reject</button>
                      </>
                    )}
                    {!readOnly && ['APPROVED', 'SCHEDULED', 'PARTIAL_FAILURE', 'PROVISIONING_BLOCKED'].includes(c.status) && (
                      <button type="button" disabled={busy} onClick={() => onExecute(c.id)} className="text-indigo-700 font-semibold hover:underline">Execute / Retry</button>
                    )}
                    {!readOnly && c.status === 'COMPLETED' && (
                      <button type="button" disabled={busy} onClick={() => onVerify(c.id, notes.trim() || 'Verified completion', c.version)} className="text-teal-700 font-semibold hover:underline">Verify</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
};
