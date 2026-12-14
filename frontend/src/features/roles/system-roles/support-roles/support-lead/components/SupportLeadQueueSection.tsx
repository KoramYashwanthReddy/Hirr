import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { SupportStateView, SupportStatusBadge } from '../../common';
import { SupportAgentTicket } from '../../support-agent/types/support-agent.types';
import { AgentTicketDrawer } from '../../support-agent/components/AgentTicketDrawer';
import { EligibleAgentRow, LeadQueueRow } from '../hooks/useSupportLead';

interface Props {
  queues: LeadQueueRow[];
  tickets: SupportAgentTicket[];
  selectedQueueId: string | null;
  eligibleAgents: EligibleAgentRow[];
  isLoading: boolean;
  error: string | null;
  correlationId: string | null;
  feedback: string | null;
  onSelectQueue: (id: string) => void;
  onRefresh: () => Promise<void>;
  onReassign: (ticketRef: string, agentId: string) => Promise<void>;
}

export const SupportLeadQueueSection: React.FC<Props> = ({
  queues, tickets, selectedQueueId, eligibleAgents, isLoading, error,
  correlationId, feedback, onSelectQueue, onRefresh, onReassign,
}) => {
  const [selectedTicket, setSelectedTicket] = useState<SupportAgentTicket | null>(null);
  const [assignTarget, setAssignTarget] = useState<Record<string, string>>({});

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      {feedback && <div className="ticket-card" style={{ padding: 12, color: '#38bdf8' }}>{feedback}</div>}
      <section className="ticket-card" aria-label="Team Queues">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Team Queues &amp; Eligible Specialists</h2>
          <div style={{ display: 'flex', gap: 8 }}>
            <Link to="/support-team-lead" className="ticket-btn ticket-btn-secondary">Team Lead Console</Link>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onRefresh()}>Refresh</button>
          </div>
        </div>
        <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} isEmpty={!isLoading && !error && queues.length === 0} emptyMessage="No team queues found." onRetry={() => void onRefresh()} />
        {!isLoading && !error && queues.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Queue Name</th><th>Active Tickets</th><th>Members</th><th>Priority Tier</th><th>Action</th></tr></thead>
              <tbody>
                {queues.map((q) => (
                  <tr key={String(q.id)} style={{ background: String(q.id) === selectedQueueId ? 'rgba(56,189,248,0.08)' : undefined }}>
                    <td>{q.name}</td><td>{q.activeTicketCount ?? 0}</td><td>{q.memberCount ?? 0}</td>
                    <td><SupportStatusBadge value={q.priorityTier || 'STANDARD'} /></td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => onSelectQueue(String(q.id))}>Inspect Queue</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="ticket-card" aria-label="Queue Tickets and Assignment">
        <h2 style={{ margin: '0 0 12px', fontSize: 15, color: '#f8fafc' }}>
          Active Queue Tickets ({tickets.length}) {eligibleAgents.length > 0 ? `• ${eligibleAgents.length} Eligible Agents` : ''}
        </h2>
        <div className="ticket-table-wrapper">
          <table className="ticket-table">
            <thead><tr><th>Ref</th><th>Subject</th><th>Status</th><th>Priority</th><th>Assign To</th><th>Inspect</th></tr></thead>
            <tbody>
              {tickets.slice(0, 20).map((t) => {
                const ref = String(t.referenceCode || t.ticketNumber || t.id);
                return (
                  <tr key={ref}>
                    <td><span className="ref-code">{ref}</span></td>
                    <td>{t.subject}</td>
                    <td><SupportStatusBadge value={t.status} /></td>
                    <td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td>
                    <td style={{ display: 'flex', gap: 6 }}>
                      <select
                        className="support-select"
                        value={assignTarget[ref] || ''}
                        onChange={(e) => setAssignTarget((p) => ({ ...p, [ref]: e.target.value }))}
                      >
                        <option value="">Select agent...</option>
                        {eligibleAgents.map((a) => {
                          const aid = String(a.agentId ?? a.userId ?? '');
                          return <option key={aid} value={aid}>{a.fullName || a.name || a.email || aid}</option>;
                        })}
                      </select>
                      <button
                        type="button"
                        className="ticket-btn ticket-btn-secondary"
                        disabled={!assignTarget[ref]}
                        onClick={() => void onReassign(ref, assignTarget[ref])}
                      >
                        Assign
                      </button>
                    </td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelectedTicket(t)}>Open</button></td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>
      <AgentTicketDrawer ticket={selectedTicket} onClose={() => setSelectedTicket(null)} onUpdated={() => void onRefresh()} />
    </div>
  );
};
