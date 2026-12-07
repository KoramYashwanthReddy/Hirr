import React, { useEffect, useState } from 'react';
import { trustSafetyApi } from '../api/trust-safety.api';
import { TrustSafetyInvestigation, TrustSafetyNote } from '../types/trust-safety.types';
import { SupportStatusBadge } from '../../common';

interface DetailDrawerProps {
  investigation: TrustSafetyInvestigation | null;
  onClose: () => void;
  onUpdated: () => void;
}

export const TrustSafetyDetailDrawer: React.FC<DetailDrawerProps> = ({
  investigation,
  onClose,
  onUpdated,
}) => {
  const [notes, setNotes] = useState<TrustSafetyNote[]>([]);
  const [noteText, setNoteText] = useState('');
  const [actionReason, setActionReason] = useState('');

  useEffect(() => {
    if (!investigation) return;
    trustSafetyApi.getNotes(investigation.id).then((res) => {
      if (res.ok && Array.isArray(res.data)) setNotes(res.data);
    });
  }, [investigation]);

  if (!investigation) return null;

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Investigation Detail">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 14 }}>
          <div>
            <span className="ref-code">{investigation.referenceCode || `TS-${investigation.id}`}</span>
            <h2 style={{ margin: '6px 0 4px 0', fontSize: 18, color: '#f8fafc' }}>{investigation.title || investigation.subject}</h2>
            <div style={{ display: 'flex', gap: 8 }}>
              <SupportStatusBadge value={investigation.status} />
              <SupportStatusBadge value={investigation.severity || 'HIGH'} />
            </div>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, marginBottom: 14 }}>
          <h4 style={{ margin: '0 0 8px 0', fontSize: 12, color: '#f87171' }}>CONFIDENTIAL INVESTIGATION NOTES</h4>
          <div style={{ maxHeight: 200, overflowY: 'auto', marginBottom: 8, fontSize: 12 }}>
            {notes.length === 0 ? <span style={{ color: '#64748b' }}>No confidential notes.</span> : notes.map((n, i) => (
              <div key={String(n.id ?? i)} style={{ padding: 6, background: '#0f172a', borderRadius: 4, marginBottom: 4 }}>
                <strong style={{ color: '#f87171' }}>{n.authorName || 'Investigator'}:</strong> {n.content}
              </div>
            ))}
          </div>
          <form onSubmit={async (e) => {
            e.preventDefault();
            await trustSafetyApi.addNote(investigation.id, noteText);
            setNoteText('');
            const res = await trustSafetyApi.getNotes(investigation.id);
            if (res.ok && Array.isArray(res.data)) setNotes(res.data);
          }}>
            <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginBottom: 6 }} value={noteText} onChange={(e) => setNoteText(e.target.value)} placeholder="Add confidential investigation note..." required />
            <button type="submit" className="ticket-btn ticket-btn-primary">Save Confidential Note</button>
          </form>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6 }}>
          <h4 style={{ margin: '0 0 8px 0', fontSize: 12, color: '#fb923c' }}>CASE ADJUDICATION &amp; LIFECYCLE</h4>
          <input type="text" className="ticket-input" style={{ width: '100%', marginBottom: 10 }} value={actionReason} onChange={(e) => setActionReason(e.target.value)} placeholder="Adjudication or escalation rationale..." />
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={async () => {
              await trustSafetyApi.escalate(investigation.id, actionReason || 'Escalated by specialist');
              onUpdated();
              onClose();
            }}>Escalate Case</button>
            <button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }} onClick={async () => {
              await trustSafetyApi.close(investigation.id, actionReason || 'Adjudicated and closed');
              onUpdated();
              onClose();
            }}>Adjudicate &amp; Close</button>
            <button type="button" className="ticket-btn ticket-btn-danger" onClick={async () => {
              await trustSafetyApi.reopen(investigation.id, actionReason || 'Reopened for review');
              onUpdated();
              onClose();
            }}>Reopen</button>
          </div>
        </div>
      </div>
    </div>
  );
};
