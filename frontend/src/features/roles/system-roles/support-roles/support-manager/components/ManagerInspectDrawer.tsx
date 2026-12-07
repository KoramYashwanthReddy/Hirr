import React, { useEffect, useState } from 'react';
import { supportManagerApi } from '../api/support-manager.api';
import { ManagerBacklogTicket, ManagerHistoryItem, ManagerNoteItem } from '../types/support-manager.types';

interface ManagerInspectDrawerProps {
  ticket: ManagerBacklogTicket | null;
  onClose: () => void;
}

export const ManagerInspectDrawer: React.FC<ManagerInspectDrawerProps> = ({ ticket, onClose }) => {
  const [notes, setNotes] = useState<ManagerNoteItem[]>([]);
  const [history, setHistory] = useState<ManagerHistoryItem[]>([]);
  const [noteInput, setNoteInput] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!ticket) return;
    const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);
    Promise.all([
      supportManagerApi.getInternalNotes(ref),
      supportManagerApi.getOwnershipHistory(ref),
    ]).then(([nRes, hRes]) => {
      if (nRes.ok && Array.isArray(nRes.data)) setNotes(nRes.data);
      if (hRes.ok && Array.isArray(hRes.data)) setHistory(hRes.data);
    });
  }, [ticket]);

  if (!ticket) return null;
  const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);

  const handleSaveNote = async () => {
    if (!noteInput.trim()) return;
    setSaving(true);
    const res = await supportManagerApi.postNote(ref, noteInput);
    setSaving(false);
    if (res.ok) {
      setNoteInput('');
      const refreshed = await supportManagerApi.getInternalNotes(ref);
      if (refreshed.ok && Array.isArray(refreshed.data)) setNotes(refreshed.data);
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Manager Inspection Drawer">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 16 }}>
          <div>
            <span className="ref-code">{ref}</span>
            <h2 style={{ margin: '6px 0 2px 0', fontSize: 18, color: '#f8fafc' }}>{ticket.subject}</h2>
            <span style={{ fontSize: 12, color: '#94a3b8' }}>Status: {ticket.status} &bull; Priority: {ticket.priority || 'NORMAL'}</span>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155', marginBottom: 16 }}>
          <h4 style={{ fontSize: 12, color: '#fbbf24', textTransform: 'uppercase', margin: '0 0 8px 0' }}>Internal Notes Thread</h4>
          <div style={{ maxHeight: 200, overflowY: 'auto', fontSize: 12, display: 'flex', flexDirection: 'column', gap: 6, marginBottom: 10 }}>
            {notes.length === 0 ? <span style={{ color: '#64748b' }}>No internal notes.</span> : notes.map((n, i) => (
              <div key={String(n.id ?? i)} style={{ padding: 6, background: '#0f172a', borderRadius: 4 }}>
                <strong style={{ color: '#fbbf24' }}>{n.authorName || 'Manager'}:</strong> {n.content}
              </div>
            ))}
          </div>
          <textarea className="ticket-textarea" rows={2} style={{ width: '100%' }} value={noteInput} onChange={(e) => setNoteInput(e.target.value)} placeholder="Record managerial directive or resolution note..." />
          <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 6 }}>
            <button type="button" className="ticket-btn ticket-btn-primary" disabled={saving} onClick={() => void handleSaveNote()}>
              {saving ? 'Saving...' : 'Save Managerial Note'}
            </button>
          </div>
        </div>

        <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, border: '1px solid #334155' }}>
          <h4 style={{ fontSize: 12, color: '#94a3b8', textTransform: 'uppercase', margin: '0 0 6px 0' }}>Auditable Ownership &amp; State Timeline</h4>
          <div style={{ fontSize: 11, color: '#cbd5e1', maxHeight: 120, overflowY: 'auto' }}>
            {history.length === 0 ? 'No ownership changes recorded.' : history.map((h, i) => (
              <div key={String(h.id ?? i)} style={{ padding: '4px 0', borderBottom: '1px solid #334155' }}>
                {h.fromAgentName || 'Unassigned'} &rarr; {h.toAgentName || 'Queue'} ({h.reason || 'Update'})
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
