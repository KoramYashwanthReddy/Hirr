import React, { useState } from 'react';
import { History } from 'lucide-react';
import type { CampaignStatus, CertCampaign, CertItem, ReviewDecision } from '../../../types/certification.types';

interface Props {
  campaigns: CertCampaign[];
  selectedCampaignId: number | null;
  items: CertItem[];
  loading: boolean;
  busy: boolean;
  readOnly: boolean;
  statusFilter: CampaignStatus | '';
  decisionFilter: ReviewDecision | '';
  onStatusFilter: (s: CampaignStatus | '') => void;
  onDecisionFilter: (d: ReviewDecision | '') => void;
  onSelectCampaign: (id: number) => void;
  onLaunch: (id: number, reviewerId: number, version: number) => void;
  onComplete: (id: number) => void;
  onDecide: (itemId: number, decision: ReviewDecision, reason: string, version: number, escalateTo?: number) => void;
  onBulkDecide: (entries: { itemId: number; expectedVersion: number }[], decision: ReviewDecision, reason: string) => void;
  onHistory: (campaignId: number) => void;
}

export const CertificationCampaignsAndItemsPanel: React.FC<Props> = ({
  campaigns, selectedCampaignId, items, loading, busy, readOnly, statusFilter, decisionFilter,
  onStatusFilter, onDecisionFilter, onSelectCampaign, onLaunch, onComplete, onDecide, onBulkDecide, onHistory,
}) => {
  const [reviewerId, setReviewerId] = useState('');
  const [justification, setJustification] = useState('');
  const [escalateToId, setEscalateToId] = useState('');

  const unreviewed = items.filter((i) => i.decision === 'UNREVIEWED');

  return (
    <div className="space-y-4">
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold text-slate-900">Certification Campaigns</h2>
          <select aria-label="Filter campaigns by status" value={statusFilter} onChange={(e) => onStatusFilter(e.target.value as CampaignStatus | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
            <option value="">All Statuses</option>
            <option value="DRAFT">DRAFT</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="OVERDUE">OVERDUE</option>
            <option value="COMPLETED_PENDING_REMEDIATION">COMPLETED_PENDING_REMEDIATION</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
        </div>

        {!readOnly && (
          <input type="number" min={1} value={reviewerId} onChange={(e) => setReviewerId(e.target.value)} placeholder="Default Reviewer User ID (required to launch DRAFT campaign)" aria-label="Default Reviewer User ID" className="w-full rounded-xl border border-slate-200 px-3 py-1.5" />
        )}

        {loading ? (
          <p className="py-4 text-center text-slate-500">Loading campaigns...</p>
        ) : campaigns.length === 0 ? (
          <p className="py-4 text-center text-slate-500">No certification campaigns found.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left">
              <thead><tr className="border-b text-slate-500"><th className="py-2 pr-3">Campaign</th><th className="py-2 pr-3">Progress</th><th className="py-2 pr-3">Status</th><th className="py-2">Actions</th></tr></thead>
              <tbody>
                {campaigns.map((c) => (
                  <tr key={c.id} className={`border-b border-slate-100 ${selectedCampaignId === c.id ? 'bg-blue-50/40' : ''}`}>
                    <td className="py-2 pr-3">
                      <button type="button" onClick={() => onSelectCampaign(c.id)} className="font-semibold text-blue-700 hover:underline">#{c.id} {c.campaignCode} — {c.title}</button>
                      <div className="text-[11px] text-slate-500">{c.campaignType} · {c.scopeType} · Due {new Date(c.dueAt).toLocaleString()}</div>
                    </td>
                    <td className="py-2 pr-3 text-[11px]">{c.totalItems - c.unreviewedItems}/{c.totalItems} reviewed · {c.pendingRemediationItems} rem pending</td>
                    <td className="py-2 pr-3 font-semibold">{c.status}</td>
                    <td className="py-2 flex flex-wrap gap-2">
                      <button type="button" disabled={busy} onClick={() => onHistory(c.id)} className="inline-flex items-center gap-1 text-slate-700 font-semibold hover:underline"><History size={12} />Audit</button>
                      {!readOnly && c.status === 'DRAFT' && (
                        <button type="button" disabled={busy || !reviewerId} onClick={() => onLaunch(c.id, Number(reviewerId), c.version)} className="text-emerald-700 font-semibold hover:underline">Launch</button>
                      )}
                      {!readOnly && ['ACTIVE', 'OVERDUE'].includes(c.status) && c.unreviewedItems === 0 && (
                        <button type="button" disabled={busy} onClick={() => onComplete(c.id)} className="text-indigo-700 font-semibold hover:underline">Complete</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {selectedCampaignId !== null && (
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-slate-900">Campaign #{selectedCampaignId} Access Review Items</h3>
            <div className="flex gap-2">
              <select aria-label="Filter items by decision" value={decisionFilter} onChange={(e) => onDecisionFilter(e.target.value as ReviewDecision | '')} className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5">
                <option value="">All Decisions</option>
                <option value="UNREVIEWED">UNREVIEWED</option>
                <option value="RETAIN">RETAIN</option>
                <option value="REVOKE">REVOKE</option>
                <option value="ESCALATE">ESCALATE</option>
              </select>
              {!readOnly && unreviewed.length > 0 && (
                <button type="button" disabled={busy || !justification.trim()} onClick={() => onBulkDecide(unreviewed.map((i) => ({ itemId: i.id, expectedVersion: i.version })), 'RETAIN', justification.trim())} className="rounded-xl bg-slate-900 px-3 py-1.5 font-semibold text-white disabled:opacity-50">
                  Bulk Retain ({unreviewed.length})
                </button>
              )}
            </div>
          </div>

          {!readOnly && (
            <div className="grid gap-2 sm:grid-cols-3">
              <input type="text" value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Mandatory review justification *" aria-label="Review justification" className="sm:col-span-2 rounded-xl border border-slate-200 px-3 py-1.5" />
              <input type="number" min={1} value={escalateToId} onChange={(e) => setEscalateToId(e.target.value)} placeholder="Escalate To User ID (optional)" aria-label="Escalate To User ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
            </div>
          )}

          <div className="overflow-x-auto">
            <table className="w-full text-left">
              <thead><tr className="border-b text-slate-500"><th className="py-1.5 pr-3">Principal &amp; Target</th><th className="py-1.5 pr-3">Classification</th><th className="py-1.5 pr-3">Review Decision</th><th className="py-1.5 pr-3">Remediation State</th><th className="py-1.5">Actions</th></tr></thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} className="border-b border-slate-100">
                    <td className="py-2 pr-3 font-mono">User #{item.principalId} · {item.canonicalIdentifier}</td>
                    <td className="py-2 pr-3 text-[11px]">{item.itemType} {item.inherited ? '(Inherited)' : '(Direct)'} {item.privileged ? '· PRIVILEGED' : ''} {item.protectedPermission ? '· PROTECTED' : ''}</td>
                    <td className="py-2 pr-3 font-semibold">{item.decision}</td>
                    <td className="py-2 pr-3 font-semibold">{item.remediationStatus}</td>
                    <td className="py-2 space-x-2">
                      {!readOnly && item.decision === 'UNREVIEWED' && (
                        <>
                          <button type="button" disabled={busy || !justification.trim()} onClick={() => onDecide(item.id, 'RETAIN', justification.trim(), item.version)} className="text-emerald-700 font-semibold hover:underline disabled:opacity-40">Retain</button>
                          <button type="button" disabled={busy || !justification.trim()} onClick={() => onDecide(item.id, 'REVOKE', justification.trim(), item.version)} className="text-red-700 font-semibold hover:underline disabled:opacity-40">Revoke</button>
                          <button type="button" disabled={busy || !justification.trim() || !escalateToId} onClick={() => onDecide(item.id, 'ESCALATE', justification.trim(), item.version, Number(escalateToId))} className="text-amber-700 font-semibold hover:underline disabled:opacity-40">Escalate</button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  );
};
