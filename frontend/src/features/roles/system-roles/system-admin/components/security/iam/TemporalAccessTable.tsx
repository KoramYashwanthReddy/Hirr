import React, { useState } from 'react';
import { History, ShieldCheck } from 'lucide-react';
import type { AccessTier, TemporalAccessItem, TemporalStatus } from '../../../types/temporal-access.types';

interface Props {
  items: TemporalAccessItem[];
  loading: boolean;
  busy: boolean;
  readOnly: boolean;
  statusFilter: TemporalStatus | '';
  tierFilter: AccessTier | '';
  onStatusFilter: (s: TemporalStatus | '') => void;
  onTierFilter: (t: AccessTier | '') => void;
  onApprove: (id: number, ref: string, ver: number, reason: string) => void;
  onReject: (id: number, reason: string, ver: number) => void;
  onRenew: (id: number, effectiveFrom: string, expiresAt: string, reason: string) => void;
  onRevoke: (id: number, reason: string, ver: number) => void;
  onCancel: (id: number, reason: string, ver: number) => void;
  onHistory: (id: number) => void;
  onEvaluate: (id: number) => void;
}

const STATUS_BADGE: Record<TemporalStatus, string> = {
  DRAFT: 'bg-slate-100 text-slate-700',
  PENDING_APPROVAL: 'bg-indigo-100 text-indigo-800',
  APPROVED: 'bg-blue-100 text-blue-800',
  ACTIVATION_BLOCKED: 'bg-red-100 text-red-800',
  SCHEDULED: 'bg-sky-100 text-sky-800',
  ACTIVE: 'bg-emerald-100 text-emerald-800',
  EXPIRING_SOON: 'bg-amber-100 text-amber-800',
  EXPIRED: 'bg-slate-200 text-slate-700',
  REVOKED: 'bg-rose-100 text-rose-800',
  CANCELLED: 'bg-slate-100 text-slate-600',
  REJECTED: 'bg-rose-100 text-rose-700',
};

export const TemporalAccessTable: React.FC<Props> = ({
  items, loading, busy, readOnly, statusFilter, tierFilter,
  onStatusFilter, onTierFilter, onApprove, onReject, onRenew, onRevoke, onCancel, onHistory, onEvaluate,
}) => {
  const [actionReason, setActionReason] = useState('');
  const [approvalRef, setApprovalRef] = useState('CHG-M43-APPROVAL');

  const reasonOrDefault = () => actionReason.trim() || 'Administrative governance action';

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-sm font-semibold text-slate-900">Temporary Access Assignments &amp; Requests</h2>
        <div className="flex flex-wrap gap-2">
          <select aria-label="Filter by status" value={statusFilter} onChange={(e) => onStatusFilter(e.target.value as TemporalStatus | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Statuses</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="SCHEDULED">SCHEDULED</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="EXPIRING_SOON">EXPIRING_SOON</option>
            <option value="ACTIVATION_BLOCKED">ACTIVATION_BLOCKED</option>
            <option value="EXPIRED">EXPIRED</option>
            <option value="REVOKED">REVOKED</option>
          </select>
          <select aria-label="Filter by tier" value={tierFilter} onChange={(e) => onTierFilter(e.target.value as AccessTier | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Tiers</option>
            <option value="STANDARD">STANDARD</option>
            <option value="SENSITIVE">SENSITIVE</option>
            <option value="JIT_PROTECTED">JIT_PROTECTED</option>
            <option value="BREAK_GLASS">BREAK_GLASS</option>
          </select>
        </div>
      </div>

      {!readOnly && (
        <div className="grid gap-2 sm:grid-cols-2">
          <input type="text" value={approvalRef} onChange={(e) => setApprovalRef(e.target.value)} placeholder="Approval reference (for approve)" aria-label="Approval reference" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="text" value={actionReason} onChange={(e) => setActionReason(e.target.value)} placeholder="Action reason / justification (required for reject, renew, revoke, cancel)" aria-label="Action reason" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </div>
      )}

      {loading ? (
        <p className="py-6 text-center text-slate-500">Loading temporal access records...</p>
      ) : items.length === 0 ? (
        <p className="py-6 text-center text-slate-500">No temporary access records match the selected filters.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead>
              <tr className="border-b text-slate-500">
                <th className="py-2 pr-3">ID / Target</th>
                <th className="py-2 pr-3">Principal &amp; Scope</th>
                <th className="py-2 pr-3">Tier &amp; Status</th>
                <th className="py-2 pr-3">UTC Window (Local)</th>
                <th className="py-2">Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id} className="border-b border-slate-100 align-top">
                  <td className="py-2.5 pr-3">
                    <div className="font-mono font-semibold text-slate-900">#{item.id} {item.canonicalIdentifier}</div>
                    <div className="text-[11px] text-slate-500">{item.targetType} ({item.grantEffect}) · {item.requestKind}</div>
                  </td>
                  <td className="py-2.5 pr-3">
                    <div>User #{item.principalId}</div>
                    <div className="text-[11px] text-slate-500">{item.scopeType}{item.tenantId ? ` #${item.tenantId}` : ''}</div>
                  </td>
                  <td className="py-2.5 pr-3 space-y-1">
                    <span className={`inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${STATUS_BADGE[item.status]}`}>{item.status}</span>
                    <div className="text-[11px] text-slate-600">{item.accessTier} · v{item.version} · rev {item.securityRevision}</div>
                  </td>
                  <td className="py-2.5 pr-3 font-mono text-[11px] text-slate-700">
                    <div>From: {item.effectiveFrom}</div>
                    <div>Until: {item.expiresAt}</div>
                    <div className="font-sans text-slate-500">Local end: {new Date(item.expiresAt).toLocaleString()}</div>
                  </td>
                  <td className="py-2.5 flex flex-wrap gap-2">
                    <button type="button" disabled={busy} onClick={() => onEvaluate(item.id)} className="inline-flex items-center gap-1 text-slate-700 font-semibold hover:underline"><ShieldCheck size={12} />Evaluate</button>
                    <button type="button" disabled={busy} onClick={() => onHistory(item.id)} className="inline-flex items-center gap-1 text-blue-700 font-semibold hover:underline"><History size={12} />Timeline</button>
                    {!readOnly && item.status === 'PENDING_APPROVAL' && (
                      <>
                        <button type="button" disabled={busy || !approvalRef.trim()} onClick={() => onApprove(item.id, approvalRef.trim(), item.version, reasonOrDefault())} className="text-emerald-700 font-semibold hover:underline">Approve</button>
                        <button type="button" disabled={busy} onClick={() => onReject(item.id, reasonOrDefault(), item.version)} className="text-rose-700 font-semibold hover:underline">Reject</button>
                      </>
                    )}
                    {!readOnly && ['ACTIVE', 'EXPIRING_SOON', 'SCHEDULED', 'EXPIRED'].includes(item.status) && (
                      <button type="button" disabled={busy} onClick={() => onRenew(item.id, new Date(Date.now() + 60_000).toISOString(), new Date(Date.now() + 3_600_000).toISOString(), reasonOrDefault())} className="text-indigo-700 font-semibold hover:underline">Renew (+1h)</button>
                    )}
                    {!readOnly && ['SCHEDULED', 'ACTIVE', 'EXPIRING_SOON', 'ACTIVATION_BLOCKED', 'PENDING_APPROVAL'].includes(item.status) && (
                      <button type="button" disabled={busy} onClick={() => onRevoke(item.id, reasonOrDefault(), item.version)} className="text-red-700 font-semibold hover:underline">Revoke</button>
                    )}
                    {!readOnly && ['DRAFT', 'PENDING_APPROVAL', 'SCHEDULED', 'ACTIVATION_BLOCKED'].includes(item.status) && (
                      <button type="button" disabled={busy} onClick={() => onCancel(item.id, reasonOrDefault(), item.version)} className="text-slate-600 font-semibold hover:underline">Cancel</button>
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
