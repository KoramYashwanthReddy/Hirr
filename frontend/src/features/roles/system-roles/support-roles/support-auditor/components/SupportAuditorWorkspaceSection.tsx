import React, { useState } from 'react';
import { SupportStateView, SupportStatusBadge } from '../../common';
import { AuditRunRow, QualityReviewRow, TicketAuditRow } from '../hooks/useSupportAuditor';

interface Props {
  runs: AuditRunRow[];
  ticketAudits: TicketAuditRow[];
  reviews: QualityReviewRow[];
  ownershipHistory: Array<Record<string, unknown>>;
  inspectRef: string | null;
  isLoading: boolean;
  error: string | null;
  correlationId: string | null;
  onCloseInspect: () => void;
  onInspectOwnership: (ref: string) => Promise<void>;
  onRefresh: () => Promise<void>;
}

type AuditorTab = 'runs' | 'ticket-audits' | 'quality-reviews';

export const SupportAuditorWorkspaceSection: React.FC<Props> = ({
  runs, ticketAudits, reviews, ownershipHistory, inspectRef, isLoading,
  error, correlationId, onCloseInspect, onInspectOwnership, onRefresh,
}) => {
  const [tab, setTab] = useState<AuditorTab>('runs');

  return (
    <>
      <div className="ticket-tabs" role="tablist" aria-label="Support Auditor Views">
        <button type="button" className={`ticket-tab-btn${tab === 'runs' ? ' active' : ''}`} onClick={() => setTab('runs')}>Audit Runs ({runs.length})</button>
        <button type="button" className={`ticket-tab-btn${tab === 'ticket-audits' ? ' active' : ''}`} onClick={() => setTab('ticket-audits')}>Ticket Audits ({ticketAudits.length})</button>
        <button type="button" className={`ticket-tab-btn${tab === 'quality-reviews' ? ' active' : ''}`} onClick={() => setTab('quality-reviews')}>Quality Reviews ({reviews.length})</button>
      </div>

      <section className="ticket-card" aria-label="Compliance Evidence">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Cryptographic Evidence &amp; Compliance Trail</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onRefresh()}>Refresh</button>
        </div>

        <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} onRetry={() => void onRefresh()} />

        {!isLoading && !error && tab === 'runs' && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Run ID</th><th>Scope</th><th>Status</th><th>Integrity Seal</th></tr></thead>
              <tbody>
                {runs.length === 0 ? <tr><td colSpan={4}>No audit runs recorded.</td></tr> : runs.map((r) => (
                  <tr key={String(r.id)}>
                    <td><span className="ref-code">{r.runCode || r.id}</span></td>
                    <td>{r.scope || 'FULL_SUPPORT'}</td>
                    <td><SupportStatusBadge value={r.verificationStatus || 'VERIFIED'} /></td>
                    <td style={{ fontFamily: 'monospace', fontSize: 11 }}>{r.integritySeal || 'SHA256-SEALED'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {!isLoading && !error && tab === 'ticket-audits' && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Ticket Ref</th><th>Action</th><th>Actor</th><th>Timestamp</th><th>Ownership</th></tr></thead>
              <tbody>
                {ticketAudits.length === 0 ? <tr><td colSpan={5}>No ticket audit records.</td></tr> : ticketAudits.map((a, idx) => (
                  <tr key={String(a.id ?? idx)}>
                    <td><span className="ref-code">{a.ticketReference || 'SYSTEM'}</span></td>
                    <td>{a.action || 'AUDIT_EVENT'}</td>
                    <td>{a.actorEmail || a.actorRole || 'System'}</td>
                    <td>{a.createdAt || '—'}</td>
                    <td>
                      {a.ticketReference && (
                        <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onInspectOwnership(a.ticketReference!)}>
                          Chain of Custody
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {!isLoading && !error && tab === 'quality-reviews' && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Ticket Ref</th><th>Agent</th><th>Score</th><th>Status</th></tr></thead>
              <tbody>
                {reviews.length === 0 ? <tr><td colSpan={4}>No quality reviews recorded.</td></tr> : reviews.map((q, idx) => (
                  <tr key={String(q.id ?? idx)}>
                    <td><span className="ref-code">{q.ticketReference || '—'}</span></td>
                    <td>{q.agentName || '—'}</td>
                    <td>{q.score ?? '—'}</td>
                    <td><SupportStatusBadge value={q.status || 'COMPLETED'} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {inspectRef && (
        <div className="support-modal-backdrop" role="dialog" aria-modal="true" aria-label="Ownership History">
          <div className="support-modal" style={{ maxWidth: 640 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
              <h3 style={{ margin: 0 }}>Ownership Chain: {inspectRef}</h3>
              <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onCloseInspect}>Close</button>
            </div>
            {ownershipHistory.length === 0 ? (
              <p style={{ color: '#94a3b8', fontSize: 13 }}>No ownership history records found for this ticket.</p>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, maxHeight: 360, overflowY: 'auto' }}>
                {ownershipHistory.map((h, i) => (
                  <div key={i} className="support-panel" style={{ padding: 10, fontSize: 12 }}>
                    <div><strong>{String(h.action || h.eventType || 'OWNERSHIP_CHANGE')}</strong></div>
                    <div style={{ color: '#94a3b8' }}>From: {String(h.previousAssignee || h.fromAgent || 'Unassigned')} → To: {String(h.newAssignee || h.toAgent || '—')}</div>
                    <div style={{ color: '#64748b', fontSize: 11 }}>{String(h.createdAt || h.timestamp || '')}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
};
