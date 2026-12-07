import React, { useState } from 'react';
import { escalationManagerApi } from '../api/escalation-manager.api';
import { EscalationRecord } from '../types/escalation-manager.types';
import { SupportStatusBadge } from '../../common';

interface ActionDrawerProps {
  escalation: EscalationRecord | null;
  onClose: () => void;
  onUpdated: () => void;
}

export const EscalationActionDrawer: React.FC<ActionDrawerProps> = ({
  escalation,
  onClose,
  onUpdated,
}) => {
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);

  if (!escalation) return null;

  const run = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    await fn();
    setBusy(false);
    onUpdated();
    onClose();
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Escalation Lifecycle Drawer">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 16 }}>
          <div>
            <span className="ref-code">{escalation.referenceCode || `ESC-${escalation.id}`}</span>
            <h2 style={{ margin: '6px 0 4px 0', fontSize: 18, color: '#f8fafc' }}>{escalation.title || escalation.subject}</h2>
            <div style={{ display: 'flex', gap: 8 }}>
              <SupportStatusBadge value={escalation.status} />
              <SupportStatusBadge value={escalation.priority || escalation.severity || 'HIGH'} />
            </div>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>

        <div style={{ background: '#1e293b', padding: 14, borderRadius: 8, border: '1px solid #334155' }}>
          <label style={{ fontSize: 12, color: '#94a3b8', display: 'block', marginBottom: 8 }}>
            Managerial Rationale / Resolution Summary
            <textarea className="ticket-textarea" rows={3} style={{ width: '100%', marginTop: 6 }} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Enter escalation decision, SLA pause reason, or resolution summary..." />
          </label>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 10 }}>
            <button type="button" className="ticket-btn ticket-btn-primary" disabled={busy} onClick={() => void run(() => escalationManagerApi.accept(escalation.id, true, reason || 'Accepted'))}>Accept</button>
            <button type="button" className="ticket-btn ticket-btn-secondary" disabled={busy} onClick={() => void run(() => escalationManagerApi.acknowledge(escalation.id))}>Acknowledge</button>
            <button type="button" className="ticket-btn ticket-btn-secondary" disabled={busy} onClick={() => void run(() => escalationManagerApi.toggleSlaPause(escalation.id, !escalation.slaPaused, reason || 'SLA adjustment'))}>
              {escalation.slaPaused ? 'Resume SLA' : 'Pause SLA'}
            </button>
            <button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }} disabled={busy} onClick={() => void run(() => escalationManagerApi.resolve(escalation.id, reason || 'Resolved'))}>Resolve</button>
            <button type="button" className="ticket-btn ticket-btn-danger" disabled={busy} onClick={() => void run(() => escalationManagerApi.close(escalation.id, reason || 'Closed'))}>Close</button>
          </div>
        </div>
      </div>
    </div>
  );
};
