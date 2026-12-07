import React, { useState } from 'react';
import { supportManagerApi } from '../api/support-manager.api';
import { ManagerAgentItem } from '../types/support-manager.types';

interface CapacityModalProps {
  agent: ManagerAgentItem | null;
  onClose: () => void;
  onSuccess: () => void;
}

export const ManagerCapacityModal: React.FC<CapacityModalProps> = ({ agent, onClose, onSuccess }) => {
  const [capacity, setCapacity] = useState(String(agent?.maxCapacity ?? 5));
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);

  if (!agent) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    const res = await supportManagerApi.updateCapacity(agent.agentId, Number(capacity), reason);
    setSaving(false);
    if (res.ok) {
      onSuccess();
      onClose();
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Adjust Agent Maximum Capacity">
      <div className="ticket-card" style={{ width: '100%', maxWidth: 440, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#c084fc' }}>Adjust Agent Maximum Capacity</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        <p style={{ fontSize: 12, color: '#94a3b8', marginBottom: 12 }}>
          Modify concurrency threshold for <strong style={{ color: '#f8fafc' }}>{agent.agentName || agent.name || `Agent #${agent.agentId}`}</strong>.
        </p>
        <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Max Concurrent Tickets (1 - 20) *
            <input type="number" min={1} max={20} className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={capacity} onChange={(e) => setCapacity(e.target.value)} required />
          </label>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Operational Rationale
            <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginTop: 4 }} value={reason} onChange={(e) => setReason(e.target.value)} />
          </label>
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 6 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={saving} style={{ background: '#9333ea' }}>
              {saving ? 'Updating...' : 'Update Capacity'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
