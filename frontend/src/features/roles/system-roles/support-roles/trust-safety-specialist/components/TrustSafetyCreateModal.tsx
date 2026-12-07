import React, { useState } from 'react';
import { trustSafetyApi } from '../api/trust-safety.api';

interface CreateModalProps {
  open: boolean;
  onClose: () => void;
  onSuccess: () => void;
}

export const TrustSafetyCreateModal: React.FC<CreateModalProps> = ({ open, onClose, onSuccess }) => {
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('FRAUD');
  const [severity, setSeverity] = useState('HIGH');
  const [description, setDescription] = useState('');
  const [saving, setSaving] = useState(false);

  if (!open) return null;

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Register Investigation">
      <div className="ticket-card" style={{ width: '100%', maxWidth: 480, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#ef4444' }}>Register New Restricted Investigation</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        <form onSubmit={async (e) => {
          e.preventDefault();
          setSaving(true);
          const res = await trustSafetyApi.createInvestigation({ title, category, severity, description });
          setSaving(false);
          if (res.ok) {
            setTitle('');
            setDescription('');
            onSuccess();
            onClose();
          }
        }} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <input type="text" className="ticket-input" placeholder="Investigation title *" value={title} onChange={(e) => setTitle(e.target.value)} required />
          <select className="ticket-select" value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="FRAUD">Fraud &amp; Identity Abuse</option><option value="HARASSMENT">Harassment &amp; Misconduct</option><option value="SPAM">Spam / Fake Jobs</option><option value="POLICY_VIOLATION">Policy Violation</option>
          </select>
          <select className="ticket-select" value={severity} onChange={(e) => setSeverity(e.target.value)}>
            <option value="CRITICAL">CRITICAL</option><option value="HIGH">HIGH</option><option value="MEDIUM">MEDIUM</option><option value="LOW">LOW</option>
          </select>
          <textarea className="ticket-textarea" rows={3} placeholder="Initial evidence summary *" value={description} onChange={(e) => setDescription(e.target.value)} required />
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={saving} style={{ background: '#dc2626' }}>
              {saving ? 'Registering...' : 'Register Investigation'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
