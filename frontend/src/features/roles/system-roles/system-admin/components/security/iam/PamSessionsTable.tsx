import React, { useState } from 'react';
import { History, ShieldCheck } from 'lucide-react';
import type { AccessMode, PamSession, PamSessionStatus, ReviewStatus } from '../../../types/privileged-access.types';

interface Props {
  sessions: PamSession[];
  loading: boolean;
  busy: boolean;
  readOnly: boolean;
  statusFilter: PamSessionStatus | '';
  modeFilter: AccessMode | '';
  issuedStepUp: { sessionId: number; token: string } | null;
  onStatusFilter: (s: PamSessionStatus | '') => void;
  onModeFilter: (m: AccessMode | '') => void;
  onDecide: (id: number, decision: 'APPROVE' | 'REJECT', reason: string, ver: number) => void;
  onVerifyStepUp: (session: PamSession, credential: string) => void;
  onActivate: (id: number, token: string, ver: number) => void;
  onRevoke: (id: number, reason: string, ver: number) => void;
  onReview: (id: number, status: ReviewStatus, findings: string, ver: number) => void;
  onEvaluate: (id: number) => void;
  onHistory: (id: number) => void;
}

const BADGE: Record<PamSessionStatus, string> = {
  PENDING_APPROVAL: 'bg-indigo-100 text-indigo-800',
  APPROVED_AWAITING_STEP_UP: 'bg-amber-100 text-amber-800',
  ACTIVATION_BLOCKED: 'bg-red-100 text-red-800',
  ACTIVE: 'bg-emerald-100 text-emerald-800',
  EXPIRED: 'bg-slate-200 text-slate-700',
  REVOKED: 'bg-rose-100 text-rose-800',
  REJECTED: 'bg-rose-100 text-rose-700',
  CANCELLED: 'bg-slate-100 text-slate-600',
};

export const PamSessionsTable: React.FC<Props> = ({
  sessions, loading, busy, readOnly, statusFilter, modeFilter, issuedStepUp,
  onStatusFilter, onModeFilter, onDecide, onVerifyStepUp, onActivate, onRevoke, onReview, onEvaluate, onHistory,
}) => {
  const [reason, setReason] = useState('');
  const [stepUpCredential, setStepUpCredential] = useState('');
  const [stepUpTokenInput, setStepUpTokenInput] = useState('');

  const textOrDefault = () => reason.trim() || 'Privileged governance action';

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-sm font-semibold text-slate-900">Privileged Approval Queue, Active Sessions &amp; Emergency Reviews</h2>
        <div className="flex flex-wrap gap-2">
          <select aria-label="Filter by status" value={statusFilter} onChange={(e) => onStatusFilter(e.target.value as PamSessionStatus | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Statuses</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="APPROVED_AWAITING_STEP_UP">APPROVED_AWAITING_STEP_UP</option>
            <option value="ACTIVATION_BLOCKED">ACTIVATION_BLOCKED</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="REVOKED">REVOKED</option>
            <option value="EXPIRED">EXPIRED</option>
          </select>
          <select aria-label="Filter by mode" value={modeFilter} onChange={(e) => onModeFilter(e.target.value as AccessMode | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Modes</option>
            <option value="JIT_ELEVATION">JIT_ELEVATION</option>
            <option value="BREAK_GLASS">BREAK_GLASS</option>
          </select>
        </div>
      </div>

      {!readOnly && (
        <div className="grid gap-2 sm:grid-cols-3">
          <input type="text" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Approval / Revocation / Review findings" aria-label="Action reason or review findings" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="password" value={stepUpCredential} onChange={(e) => setStepUpCredential(e.target.value)} placeholder="Issuer password for bound step-up" aria-label="Step-up password" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="text" value={stepUpTokenInput || (issuedStepUp?.token ?? '')} onChange={(e) => setStepUpTokenInput(e.target.value)} placeholder="Bound step-up token (STEPUP-VERIFIED-...)" aria-label="Bound step-up token" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
        </div>
      )}

      {loading ? (
        <p className="py-6 text-center text-slate-500">Loading privileged sessions...</p>
      ) : sessions.length === 0 ? (
        <p className="py-6 text-center text-slate-500">No privileged sessions match the selected filters.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead><tr className="border-b text-slate-500"><th className="py-2 pr-3">Session / Target</th><th className="py-2 pr-3">Separation &amp; Quorum</th><th className="py-2 pr-3">Status &amp; Validity</th><th className="py-2 pr-3">Emergency Review</th><th className="py-2">Actions</th></tr></thead>
            <tbody>
              {sessions.map((s) => (
                <tr key={s.id} className="border-b border-slate-100 align-top">
                  <td className="py-2.5 pr-3">
                    <div className="font-mono font-semibold text-slate-900">#{s.id} {s.canonicalIdentifier}</div>
                    <div className="text-[11px] text-slate-500">{s.accessMode} · {s.requestedDurationMinutes}m{s.incidentReference ? ` · ${s.incidentReference}` : ''}</div>
                  </td>
                  <td className="py-2.5 pr-3 text-[11px]">
                    <div>Target #{s.principalId} · Req #{s.requesterId}</div>
                    <div>Approvals: {s.receivedApprovals}/{s.requiredApprovals} · SecGov: {s.securityGovernanceApproved ? 'YES' : 'NO'}</div>
                  </td>
                  <td className="py-2.5 pr-3 space-y-1">
                    <span className={`inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${BADGE[s.status]}`}>{s.status}</span>
                    {s.status === 'ACTIVE' && <div className="text-[11px] font-mono text-emerald-700">{s.remainingSeconds}s remaining</div>}
                    {s.status === 'ACTIVATION_BLOCKED' && <div className="text-[11px] text-red-700 font-semibold">Fail-closed: authority unverified</div>}
                  </td>
                  <td className="py-2.5 pr-3 text-[11px]">{s.reviewStatus}</td>
                  <td className="py-2.5 flex flex-wrap gap-2">
                    <button type="button" disabled={busy} onClick={() => onEvaluate(s.id)} className="inline-flex items-center gap-1 text-slate-700 font-semibold hover:underline"><ShieldCheck size={12} />Evaluate</button>
                    <button type="button" disabled={busy} onClick={() => onHistory(s.id)} className="inline-flex items-center gap-1 text-blue-700 font-semibold hover:underline"><History size={12} />Timeline</button>
                    {!readOnly && s.status === 'PENDING_APPROVAL' && (
                      <>
                        <button type="button" disabled={busy} onClick={() => onDecide(s.id, 'APPROVE', textOrDefault(), s.version)} className="text-emerald-700 font-semibold hover:underline">Approve</button>
                        <button type="button" disabled={busy} onClick={() => onDecide(s.id, 'REJECT', textOrDefault(), s.version)} className="text-rose-700 font-semibold hover:underline">Reject</button>
                      </>
                    )}
                    {!readOnly && s.status === 'APPROVED_AWAITING_STEP_UP' && (
                      <>
                        <button type="button" disabled={busy || !stepUpCredential} onClick={() => onVerifyStepUp(s, stepUpCredential)} className="text-amber-700 font-semibold hover:underline">Verify Step-Up</button>
                        <button type="button" disabled={busy || !(stepUpTokenInput || (issuedStepUp?.sessionId === s.id ? issuedStepUp.token : ''))} onClick={() => onActivate(s.id, stepUpTokenInput || issuedStepUp!.token, s.version)} className="text-indigo-700 font-semibold hover:underline">Activate</button>
                      </>
                    )}
                    {!readOnly && ['PENDING_APPROVAL', 'APPROVED_AWAITING_STEP_UP', 'ACTIVATION_BLOCKED', 'ACTIVE'].includes(s.status) && (
                      <button type="button" disabled={busy} onClick={() => onRevoke(s.id, textOrDefault(), s.version)} className="text-red-700 font-semibold hover:underline">Revoke</button>
                    )}
                    {!readOnly && s.accessMode === 'BREAK_GLASS' && ['PENDING_REVIEW', 'UNDER_INVESTIGATION'].includes(s.reviewStatus) && (
                      <button type="button" disabled={busy} onClick={() => onReview(s.id, 'REVIEWED_APPROVED', textOrDefault(), s.version)} className="text-teal-700 font-semibold hover:underline">Complete Review</button>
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
