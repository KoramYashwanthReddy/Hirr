import React, { useState } from 'react';
import { escalationManagerApi } from '../api/escalation-manager.api';

interface CreateModalProps {
  open: boolean;
  onClose: () => void;
  onSuccess: () => void;
}

export const EscalationCreateModal: React.FC<CreateModalProps> = ({ open, onClose, onSuccess }) => {
  const [ticketReference, setTicketReference] = useState('');
  const [title, setTitle] = useState('');
  const [priority, setPriority] = useState('HIGH');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);

  if (!open) return null;

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Create Support Escalation">
      <div className="ticket-card" style={{ width: '100%', maxWidth: 480, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#fbbf24' }}>Create Support Escalation</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        <form onSubmit={async (e) => {
          e.preventDefault();
          setSaving(true);
          const res = await escalationManagerApi.createEscalation({ ticketReference, title, priority, reason });
          setSaving(false);
          if (res.ok) {
            setTicketReference('');
            setTitle('');
            setReason('');
            onSuccess();
            onClose();
          }
        }} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <input type="text" className="ticket-input" placeholder="Ticket Reference (e.g. TCK-1024) *" value={ticketReference} onChange={(e) => setTicketReference(e.target.value)} required />
          <input type="text" className="ticket-input" placeholder="Escalation Title *" value={title} onChange={(e) => setTitle(e.target.value)} required />
          <select className="ticket-select" value={priority} onChange={(e) => setPriority(e.target.value)}>
            <option value="CRITICAL">CRITICAL</option><option value="HIGH">HIGH</option><option value="MEDIUM">MEDIUM</option>
          </select>
          <textarea className="ticket-textarea" rows={3} placeholder="Escalation justification *" value={reason} onChange={(e) => setReason(e.target.value)} required />
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={saving} style={{ background: '#d97706' }}>
              {saving ? 'Creating...' : 'Create Escalation'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
