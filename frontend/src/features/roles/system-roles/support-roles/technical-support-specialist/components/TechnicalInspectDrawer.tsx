import React, { useEffect, useState } from 'react';
import { technicalSupportApi } from '../api/technical-support.api';
import {
  TechnicalEvidenceItem,
  TechnicalHistoryItem,
  TechnicalNoteItem,
  TechnicalSupportTicket,
} from '../types/technical-support.types';
import { SupportStatusBadge } from '../../common';

interface TechDrawerProps {
  ticket: TechnicalSupportTicket | null;
  onClose: () => void;
  onUpdated: () => void;
}

export const TechnicalInspectDrawer: React.FC<TechDrawerProps> = ({ ticket, onClose, onUpdated }) => {
  const [notes, setNotes] = useState<TechnicalNoteItem[]>([]);
  const [history, setHistory] = useState<TechnicalHistoryItem[]>([]);
  const [evidence, setEvidence] = useState<TechnicalEvidenceItem[]>([]);
  const [noteText, setNoteText] = useState('');
  const [targetStatus, setTargetStatus] = useState('IN_PROGRESS');
  const [reason, setReason] = useState('');

  useEffect(() => {
    if (!ticket) return;
    const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);
    Promise.all([
      technicalSupportApi.getNotes(ref),
      technicalSupportApi.getHistory(ref),
      technicalSupportApi.getEvidence(ref),
    ]).then(([nRes, hRes, eRes]) => {
      if (nRes.ok && Array.isArray(nRes.data)) setNotes(nRes.data);
      if (hRes.ok && Array.isArray(hRes.data)) setHistory(hRes.data);
      if (eRes.ok && Array.isArray(eRes.data)) setEvidence(eRes.data);
    });
  }, [ticket]);

  if (!ticket) return null;
  const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Technical Inspection Drawer">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 16 }}>
          <div>
            <span className="ref-code">{ref}</span>
            <h2 style={{ margin: '6px 0 4px 0', fontSize: 18, color: '#f8fafc' }}>{ticket.subject}</h2>
            <div style={{ display: 'flex', gap: 8 }}><SupportStatusBadge value={ticket.status} /><SupportStatusBadge value={ticket.priority || 'NORMAL'} /></div>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>

        <form onSubmit={async (e) => {
          e.preventDefault();
          await technicalSupportApi.postTechnicalNote(ref, noteText);
          setNoteText('');
          const nRes = await technicalSupportApi.getNotes(ref);
          if (nRes.ok && Array.isArray(nRes.data)) setNotes(nRes.data);
        }} style={{ background: '#1e293b', padding: 12, borderRadius: 6, marginBottom: 14 }}>
          <h4 style={{ margin: '0 0 8px 0', fontSize: 12, color: '#38bdf8' }}>INTERNAL TECHNICAL NOTES</h4>
          <div style={{ maxHeight: 160, overflowY: 'auto', marginBottom: 8, fontSize: 12 }}>
            {notes.length === 0 ? <span style={{ color: '#64748b' }}>No technical notes.</span> : notes.map((n, i) => (
              <div key={String(n.id ?? i)} style={{ padding: 6, background: '#0f172a', borderRadius: 4, marginBottom: 4 }}>
                <strong>{n.authorName || 'Tech'}:</strong> {n.content}
              </div>
            ))}
          </div>
          <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginBottom: 6 }} value={noteText} onChange={(e) => setNoteText(e.target.value)} placeholder="Detail stack trace, endpoints, reproduction steps..." required />
          <button type="submit" className="ticket-btn ticket-btn-primary">Save Technical Note</button>
        </form>

        <form onSubmit={async (e) => {
          e.preventDefault();
          await technicalSupportApi.transitionStatus(ref, targetStatus, reason);
          onUpdated();
          onClose();
        }} style={{ background: '#1e293b', padding: 12, borderRadius: 6, marginBottom: 14, display: 'flex', flexDirection: 'column', gap: 8 }}>
          <h4 style={{ margin: 0, fontSize: 12, color: '#34d399' }}>TRANSITION CASE STATUS</h4>
          <select className="ticket-select" value={targetStatus} onChange={(e) => setTargetStatus(e.target.value)}>
            <option value="IN_PROGRESS">IN_PROGRESS</option><option value="AWAITING_CUSTOMER">AWAITING_CUSTOMER</option><option value="RESOLVED">RESOLVED</option><option value="CLOSED">CLOSED</option>
          </select>
          <input type="text" className="ticket-input" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Technical rationale..." required />
          <button type="submit" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }}>Apply Transition</button>
        </form>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, marginBottom: 14, fontSize: 12 }}>
          <h4 style={{ margin: '0 0 6px 0', fontSize: 12, color: '#94a3b8' }}>CASE ACTIVITY &amp; EVIDENCE</h4>
          {evidence.map((e, i) => <div key={String(e.id ?? i)}>Evidence: {e.fileName} ({e.scanStatus || 'VERIFIED'})</div>)}
          {history.map((h, i) => <div key={String(h.id ?? i)} style={{ color: '#94a3b8' }}>{h.action || h.reason || 'Ownership event'}</div>)}
        </div>
      </div>
    </div>
  );
};
