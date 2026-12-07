import React, { useEffect, useState } from 'react';
import { supportTeamLeadApi } from '../api/support-team-lead.api';
import {
  OwnershipHistoryItem,
  TeamLeadTicket,
  TicketInternalNoteItem,
  TicketMessageItem,
} from '../types/support-team-lead.types';

interface InspectDrawerProps {
  ticket: TeamLeadTicket | null;
  onClose: () => void;
}

export const TeamLeadInspectDrawer: React.FC<InspectDrawerProps> = ({ ticket, onClose }) => {
  const [messages, setMessages] = useState<TicketMessageItem[]>([]);
  const [notes, setNotes] = useState<TicketInternalNoteItem[]>([]);
  const [history, setHistory] = useState<OwnershipHistoryItem[]>([]);
  const [noteInput, setNoteInput] = useState('');
  const [posting, setPosting] = useState(false);

  useEffect(() => {
    if (!ticket) return;
    const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);
    Promise.all([
      supportTeamLeadApi.getMessages(ref),
      supportTeamLeadApi.getInternalNotes(ref),
      supportTeamLeadApi.getOwnershipHistory(ref),
    ]).then(([mRes, nRes, hRes]) => {
      if (mRes.ok) setMessages(mRes.data || []);
      if (nRes.ok && Array.isArray(nRes.data)) setNotes(nRes.data);
      if (hRes.ok && Array.isArray(hRes.data)) setHistory(hRes.data);
    });
  }, [ticket]);

  if (!ticket) return null;
  const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);

  const handlePostNote = async () => {
    if (!noteInput.trim()) return;
    setPosting(true);
    const res = await supportTeamLeadApi.postInternalNote(ref, noteInput);
    setPosting(false);
    if (res.ok) {
      setNoteInput('');
      const refreshed = await supportTeamLeadApi.getInternalNotes(ref);
      if (refreshed.ok && Array.isArray(refreshed.data)) setNotes(refreshed.data);
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Ticket Oversight Drawer">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 16 }}>
          <div>
            <span className="ref-code">{ref}</span>
            <h2 style={{ margin: '6px 0 2px 0', fontSize: 18, color: '#f8fafc' }}>{ticket.subject}</h2>
            <span style={{ fontSize: 12, color: '#94a3b8' }}>
              Status: {ticket.status} &bull; Priority: {ticket.priority || 'NORMAL'} &bull; Assignee: {ticket.assigneeName || 'Unassigned'}
            </span>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose} aria-label="Close drawer">&times;</button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: 14, marginBottom: 16 }}>
          <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155' }}>
            <h4 style={{ fontSize: 12, color: '#38bdf8', textTransform: 'uppercase', margin: '0 0 8px 0' }}>Customer Conversation Stream</h4>
            <div style={{ maxHeight: 220, overflowY: 'auto', fontSize: 12, display: 'flex', flexDirection: 'column', gap: 6 }}>
              {messages.length === 0 ? <span style={{ color: '#64748b' }}>No messages yet.</span> : messages.map((m, i) => (
                <div key={String(m.id ?? i)} style={{ padding: 6, background: '#0f172a', borderRadius: 4 }}>
                  <strong style={{ color: '#e2e8f0' }}>{m.senderName || m.senderRole || 'User'}:</strong> {m.content}
                </div>
              ))}
            </div>
          </div>

          <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155' }}>
            <h4 style={{ fontSize: 12, color: '#fbbf24', textTransform: 'uppercase', margin: '0 0 8px 0' }}>Staff Internal Notes &amp; Audit</h4>
            <div style={{ maxHeight: 220, overflowY: 'auto', fontSize: 12, display: 'flex', flexDirection: 'column', gap: 6 }}>
              {notes.length === 0 ? <span style={{ color: '#64748b' }}>No internal notes yet.</span> : notes.map((n, i) => (
                <div key={String(n.id ?? i)} style={{ padding: 6, background: '#0f172a', borderRadius: 4 }}>
                  <strong style={{ color: '#fbbf24' }}>{n.authorName || 'Staff'}:</strong> {n.content}
                </div>
              ))}
            </div>
          </div>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155', marginBottom: 16 }}>
          <label style={{ fontSize: 12, color: '#fbbf24', fontWeight: 600, display: 'block', marginBottom: 6 }}>
            Supervisor Oversight Note
            <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginTop: 6 }} value={noteInput} onChange={(e) => setNoteInput(e.target.value)} placeholder="Record supervisory guidance..." />
          </label>
          <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 6 }}>
            <button type="button" className="ticket-btn ticket-btn-primary" disabled={posting} onClick={() => void handlePostNote()}>
              {posting ? 'Posting...' : 'Post Supervisory Note'}
            </button>
          </div>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155' }}>
          <h4 style={{ fontSize: 12, color: '#94a3b8', textTransform: 'uppercase', margin: '0 0 6px 0' }}>Ownership &amp; Reassignment History</h4>
          <div style={{ fontSize: 11, color: '#cbd5e1', maxHeight: 120, overflowY: 'auto' }}>
            {history.length === 0 ? 'No ownership changes recorded.' : history.map((h, i) => (
              <div key={String(h.id ?? i)} style={{ padding: '4px 0', borderBottom: '1px solid #334155' }}>
                {h.fromAgentName || 'Unassigned'} &rarr; {h.toAgentName || 'Queue'} ({h.reason || 'Transfer'})
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
