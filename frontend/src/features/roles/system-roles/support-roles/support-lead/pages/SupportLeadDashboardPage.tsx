import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { SupportShell, SupportStateView, SupportStatusBadge, supportRequest } from '../../common';

interface LeadQueueRow {
  id: number | string;
  name: string;
  activeTicketCount?: number;
  priorityTier?: string;
}

export const SupportLeadDashboardPage: React.FC = () => {
  const [queues, setQueues] = useState<LeadQueueRow[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const res = await supportRequest<LeadQueueRow[]>('/api/v1/support/queues');
    if (!res.ok) {
      setError(res.error || 'Failed to load team queues.');
      setCorrelationId(res.correlationId);
    } else {
      setQueues(Array.isArray(res.data) ? res.data : []);
    }
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  return (
    <SupportShell
      activeNav="lead"
      roleCode="SUPPORT_LEAD"
      badgeText="SL"
      badgeBg="linear-gradient(135deg, #d97706, #fbbf24)"
      title="Support Lead Dashboard"
      subtitle="Role: SUPPORT_LEAD (Team & Queue Oversight)"
      subtitleColor="#fbbf24"
      pillText="Lead Oversight Hub"
      pillBg="rgba(251, 191, 36, 0.2)"
      pillColor="#fbbf24"
      requiredRoles={['SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
    >
      <section className="ticket-card" aria-label="Team Queues and Escalation Triage">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Team Queues &amp; Escalation Triage</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void refresh()}>Refresh</button>
        </div>
        <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} isEmpty={!isLoading && !error && queues.length === 0} emptyMessage="No team queues found." onRetry={() => void refresh()} />
        {!isLoading && !error && queues.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Queue Name</th><th>Active Tickets</th><th>Priority Tier</th><th>Action</th></tr></thead>
              <tbody>
                {queues.map((q) => (
                  <tr key={String(q.id)}>
                    <td>{q.name}</td><td>{q.activeTicketCount ?? 0}</td>
                    <td><SupportStatusBadge value={q.priorityTier || 'STANDARD'} /></td>
                    <td><Link to="/support-team-lead" className="ticket-btn ticket-btn-primary">Open Triage</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </SupportShell>
  );
};
