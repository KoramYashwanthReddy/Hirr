import React, { useState } from 'react';
import { History } from 'lucide-react';
import type { CreateDualControlPayload } from '../../../api/sod-governance.api';
import type { DualControlRequest, DualControlStatus, SensitiveAction, SodScopeType } from '../../../types/sod-governance.types';

interface Props {
  actions: SensitiveAction[];
  requests: DualControlRequest[];
  loading: boolean;
  busy: boolean;
  readOnly: boolean;
  statusFilter: DualControlStatus | '';
  onStatusFilter: (s: DualControlStatus | '') => void;
  onCreateRequest: (p: CreateDualControlPayload) => void;
  onApprove: (id: number, decision: 'APPROVE' | 'REJECT', reason: string, digest: string, version: number) => void;
  onExecute: (id: number, digest: string, version: number) => void;
  onHistory: (id: number) => void;
}

const BADGE: Record<DualControlStatus, string> = {
  PENDING_APPROVAL: 'bg-indigo-100 text-indigo-800',
  APPROVED_READY: 'bg-sky-100 text-sky-800',
  EXECUTION_BLOCKED: 'bg-red-100 text-red-800',
  EXECUTED: 'bg-emerald-100 text-emerald-800',
  REJECTED: 'bg-rose-100 text-rose-800',
  CANCELLED: 'bg-slate-100 text-slate-600',
  EXPIRED: 'bg-slate-200 text-slate-700',
};

export const SodActionRequestsPanel: React.FC<Props> = ({
  actions, requests, loading, busy, readOnly, statusFilter,
  onStatusFilter, onCreateRequest, onApprove, onExecute, onHistory,
}) => {
  const [actionCode, setActionCode] = useState('ROLE_CHANGE');
  const [scopeType, setScopeType] = useState<SodScopeType>('COMPANY');
  const [tenantId, setTenantId] = useState('');
  const [targetPrincipalId, setTargetPrincipalId] = useState('');
  const [parametersJson, setParametersJson] = useState('{"role":"COMPANY:COMPANY_ADMIN"}');
  const [reason, setReason] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onCreateRequest({
      actionCode,
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : Number(tenantId),
      targetPrincipalId: targetPrincipalId ? Number(targetPrincipalId) : undefined,
      parametersJson,
      policyVersion: 'V1.0.0',
    });
  };

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-semibold text-slate-900">Maker-Checker Dual-Control Requests &amp; Execution Gate</h2>
        <select aria-label="Filter requests by status" value={statusFilter} onChange={(e) => onStatusFilter(e.target.value as DualControlStatus | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
          <option value="">All Statuses</option>
          <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
          <option value="APPROVED_READY">APPROVED_READY (Not Executed)</option>
          <option value="EXECUTION_BLOCKED">EXECUTION_BLOCKED</option>
          <option value="EXECUTED">EXECUTED</option>
          <option value="REJECTED">REJECTED</option>
          <option value="EXPIRED">EXPIRED</option>
        </select>
      </div>

      {!readOnly && (
        <form onSubmit={handleSubmit} className="grid gap-2.5 sm:grid-cols-5 border-b border-slate-100 pb-4">
          <select value={actionCode} onChange={(e) => setActionCode(e.target.value)} aria-label="Sensitive Action" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            {actions.map((a) => (
              <option key={a.actionCode} value={a.actionCode}>{a.actionCode} ({a.classification}, q={a.requiredApprovers})</option>
            ))}
          </select>
          <select value={scopeType} onChange={(e) => setScopeType(e.target.value as SodScopeType)} aria-label="Request Scope" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="COMPANY">COMPANY</option>
            <option value="PLATFORM">PLATFORM</option>
          </select>
          <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="Request Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
          <input type="number" min={1} value={targetPrincipalId} onChange={(e) => setTargetPrincipalId(e.target.value)} placeholder="Target User ID" aria-label="Target Principal ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <button type="submit" disabled={busy} className="rounded-xl bg-blue-600 px-3 py-1.5 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">Create Maker Request</button>
          <input type="text" required value={parametersJson} onChange={(e) => setParametersJson(e.target.value)} placeholder="Parameters JSON" aria-label="Parameters JSON" className="sm:col-span-3 rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          <input type="text" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Approval / rejection justification" aria-label="Approval justification" className="sm:col-span-2 rounded-xl border border-slate-200 px-3 py-1.5" />
        </form>
      )}

      {loading ? (
        <p className="py-6 text-center text-slate-500">Loading dual-control requests...</p>
      ) : requests.length === 0 ? (
        <p className="py-6 text-center text-slate-500">No dual-control requests match the current filter.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead><tr className="border-b text-slate-500"><th className="py-2 pr-3">Action / Maker</th><th className="py-2 pr-3">Approval Progress</th><th className="py-2 pr-3">Execution Status</th><th className="py-2">Actions</th></tr></thead>
            <tbody>
              {requests.map((r) => (
                <tr key={r.id} className="border-b border-slate-100 align-top">
                  <td className="py-2.5 pr-3">
                    <div className="font-mono font-semibold text-slate-900">#{r.id} {r.actionCode}</div>
                    <div className="text-[11px] text-slate-500">{r.classification} · Maker #{r.makerId}{r.targetPrincipalId ? ` -> Target #${r.targetPrincipalId}` : ''}</div>
                  </td>
                  <td className="py-2.5 pr-3 text-[11px]">
                    <div>Quorum: {r.receivedApprovals}/{r.requiredApprovals} · SecGov: {r.securityGovernanceApproved ? 'YES' : 'NO'}</div>
                    <div className="font-mono text-slate-400">Digest: {r.intentDigest.slice(0, 12)}...</div>
                  </td>
                  <td className="py-2.5 pr-3 space-y-1">
                    <span className={`inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${BADGE[r.status]}`}>{r.status}</span>
                    {r.executionResult && <div className="text-[11px] text-slate-600">{r.executionResult}</div>}
                  </td>
                  <td className="py-2.5 flex flex-wrap gap-2">
                    <button type="button" disabled={busy} onClick={() => onHistory(r.id)} className="inline-flex items-center gap-1 text-blue-700 font-semibold hover:underline"><History size={12} />Audit</button>
                    {!readOnly && r.status === 'PENDING_APPROVAL' && (
                      <>
                        <button type="button" disabled={busy} onClick={() => onApprove(r.id, 'APPROVE', reason.trim() || 'Independent approval', r.intentDigest, r.version)} className="text-emerald-700 font-semibold hover:underline">Approve</button>
                        <button type="button" disabled={busy} onClick={() => onApprove(r.id, 'REJECT', reason.trim() || 'Rejected by reviewer', r.intentDigest, r.version)} className="text-rose-700 font-semibold hover:underline">Reject</button>
                      </>
                    )}
                    {!readOnly && r.status === 'APPROVED_READY' && (
                      <button type="button" disabled={busy} onClick={() => onExecute(r.id, r.intentDigest, r.version)} className="text-indigo-700 font-semibold hover:underline">Execute Action</button>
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
