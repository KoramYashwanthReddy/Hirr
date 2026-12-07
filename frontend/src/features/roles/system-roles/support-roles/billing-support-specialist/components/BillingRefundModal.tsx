import React, { useState } from 'react';
import { billingSupportApi } from '../api/billing-support.api';

interface BillingRefundModalProps {
  open: boolean;
  onClose: () => void;
  onSuccess: () => void;
}

export const BillingRefundModal: React.FC<BillingRefundModalProps> = ({ open, onClose, onSuccess }) => {
  const [txRef, setTxRef] = useState('');
  const [amount, setAmount] = useState('');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!open) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    const res = await billingSupportApi.createRefundRequest({
      transactionReference: txRef.trim(),
      amount: Number(amount),
      reason: reason.trim(),
    });
    setSaving(false);
    if (res.ok) {
      setTxRef('');
      setAmount('');
      setReason('');
      onSuccess();
      onClose();
    } else {
      setError(res.error || 'Failed to submit refund request.');
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="New Support Refund Request">
      <div className="ticket-card" style={{ width: '100%', maxWidth: 460, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#10b981' }}>New Support Refund Request</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Transaction Reference *
            <input type="text" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={txRef} onChange={(e) => setTxRef(e.target.value)} required />
          </label>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Amount *
            <input type="number" step="0.01" min="0.01" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={amount} onChange={(e) => setAmount(e.target.value)} required />
          </label>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Justification *
            <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginTop: 4 }} value={reason} onChange={(e) => setReason(e.target.value)} required />
          </label>
          {error && <div style={{ color: '#f87171', fontSize: 12 }}>{error}</div>}
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={saving} style={{ background: '#059669' }}>
              {saving ? 'Submitting...' : 'Submit Refund Request'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
