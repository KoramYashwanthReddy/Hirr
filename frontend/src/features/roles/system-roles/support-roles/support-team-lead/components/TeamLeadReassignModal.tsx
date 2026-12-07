import React, { useEffect, useState } from 'react';
import { supportTeamLeadApi } from '../api/support-team-lead.api';
import { TeamAgentAvailability, TeamLeadTicket, TeamQueueItem } from '../types/support-team-lead.types';

interface ReassignModalProps {
  ticket: TeamLeadTicket | null;
  roster: TeamAgentAvailability[];
  queues: TeamQueueItem[];
  onClose: () => void;
  onSuccess: () => void;
}

export const TeamLeadReassignModal: React.FC<ReassignModalProps> = ({
  ticket,
  roster,
  queues,
  onClose,
  onSuccess,
}) => {
  const [agentUserId, setAgentUserId] = useState('');
  const [targetTeamId, setTargetTeamId] = useState('');
  const [reason, setReason] = useState('');
  const [recommendation, setRecommendation] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  useEffect(() => {
    if (!ticket) return;
    const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);
    setFeedback(null);
    supportTeamLeadApi.getAssignmentRecommendation(ref).then((res) => {
      if (res.ok && res.data && typeof res.data.recommendedAgentName === 'string') {
        setRecommendation(res.data.recommendedAgentName);
      } else {
        setRecommendation(null);
      }
    });
  }, [ticket]);

  if (!ticket) return null;
  const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!agentUserId || !reason.trim()) return;
    setSubmitting(true);
    setFeedback(null);
    const res = await supportTeamLeadApi.reassignTicket(ref, {
      agentUserId: Number(agentUserId),
      targetTeamId: targetTeamId || null,
      reason: reason.trim(),
    });
    setSubmitting(false);
    if (res.ok) {
      onSuccess();
      onClose();
    } else {
      setFeedback(res.error || 'Reassignment failed.');
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Reassign Support Ticket">
      <div className="ticket-card" style={{ width: '100%', maxWidth: 500, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#fbbf24' }}>Reassign Support Ticket</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose} aria-label="Close modal">&times;</button>
        </div>
        <div style={{ marginBottom: 10, fontSize: 12 }}>
          <span style={{ color: '#94a3b8' }}>Target Case: </span>
          <strong className="ref-code">{ref}</strong> &bull; <span style={{ color: '#f8fafc' }}>{ticket.subject}</span>
        </div>
        {recommendation && (
          <div style={{ background: 'rgba(56, 189, 248, 0.1)', borderLeft: '3px solid #38bdf8', padding: '8px 10px', marginBottom: 12, fontSize: 11, color: '#bae6fd' }}>
            Suggested Assignee: <strong>{recommendation}</strong>
          </div>
        )}
        <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Select Available Team Agent *
            <select className="ticket-select" style={{ width: '100%', marginTop: 4 }} value={agentUserId} onChange={(e) => setAgentUserId(e.target.value)} required>
              <option value="">-- Choose Agent --</option>
              {roster.map((a) => (
                <option key={String(a.agentId)} value={String(a.agentId)}>
                  {a.agentName || a.name || `Agent #${a.agentId}`} ({a.status})
                </option>
              ))}
            </select>
          </label>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Target Team / Queue (Optional)
            <select className="ticket-select" style={{ width: '100%', marginTop: 4 }} value={targetTeamId} onChange={(e) => setTargetTeamId(e.target.value)}>
              <option value="">-- Current Queue --</option>
              {queues.map((q) => (
                <option key={String(q.id)} value={String(q.id)}>{q.name}</option>
              ))}
            </select>
          </label>
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Reassignment Rationale *
            <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginTop: 4 }} value={reason} onChange={(e) => setReason(e.target.value)} required />
          </label>
          {feedback && <div style={{ color: '#f87171', fontSize: 12 }}>{feedback}</div>}
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 6 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={submitting} style={{ background: '#d97706' }}>
              {submitting ? 'Applying...' : 'Confirm Reassignment'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
