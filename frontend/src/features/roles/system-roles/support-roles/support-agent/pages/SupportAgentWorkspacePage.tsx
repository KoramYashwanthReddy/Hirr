import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useSupportAgent } from '../hooks/useSupportAgent';
import { AgentLiveChatSection } from '../components/AgentLiveChatSection';
import { AgentTicketDrawer } from '../components/AgentTicketDrawer';
import { AgentInboxView, SupportAgentTicket } from '../types/support-agent.types';

export const SupportAgentWorkspacePage: React.FC = () => {
  const vm = useSupportAgent();
  const [selectedTicket, setSelectedTicket] = useState<SupportAgentTicket | null>(null);

  return (
    <SupportShell
      activeNav="agent"
      roleCode="SUPPORT_AGENT"
      badgeText="SA"
      title="Support Agent Workspace"
      subtitle="Role: SUPPORT_AGENT • Tier 1 Inquiries & Triage"
      pillText={`Workload: ${vm.workload.active}/${vm.workload.max}`}
      headerActions={
        <select aria-label="Agent Availability" className="ticket-select" value={vm.agentStatus} onChange={(e) => void vm.changeAvailability(e.target.value as 'AVAILABLE' | 'BUSY' | 'AWAY' | 'OFFLINE')}>
          <option value="AVAILABLE">Available</option><option value="BUSY">Busy</option><option value="AWAY">Away</option><option value="OFFLINE">Offline</option>
        </select>
      }
    >
      <SupportKpiGrid
        items={[
          { id: 'mine', label: 'Assigned To Me', value: vm.counts.assignedToMe, subtitle: 'Active cases in your queue', valueColor: '#38bdf8' },
          { id: 'pool', label: 'Unassigned Pool', value: vm.counts.unassigned, subtitle: 'Available for triage pickup', valueColor: '#f59e0b' },
          { id: 'cust', label: 'Awaiting Customer', value: vm.counts.awaitingCust, subtitle: 'Pending customer reply', valueColor: '#a855f7' },
          { id: 'urgent', label: 'High / Critical Urgency', value: vm.counts.urgent, subtitle: 'Escalated SLA attention', valueColor: '#ef4444' },
        ]}
      />
      <section className="ticket-card" aria-label="Unified Inbox">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {(['ALL', 'ASSIGNED_TO_ME', 'UNASSIGNED', 'HIGH_PRIORITY'] as AgentInboxView[]).map((v) => (
              <button key={v} type="button" className={`ticket-tab-btn${vm.inboxView === v ? ' active' : ''}`} onClick={() => vm.setInboxView(v)}>
                {v === 'ALL' ? 'All Tickets' : v === 'ASSIGNED_TO_ME' ? 'My Tickets' : v === 'UNASSIGNED' ? 'Unassigned' : 'High Priority'}
              </button>
            ))}
          </div>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <input type="text" className="ticket-input" placeholder="Search reference, subject..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}>
              <option value="ALL">All Statuses</option><option value="NEW">New</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In Progress</option><option value="AWAITING_CUSTOMER">Awaiting Customer</option><option value="RESOLVED">Resolved</option><option value="CLOSED">Closed</option>
            </select>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh Inbox</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filteredTickets.length === 0} emptyMessage="No tickets found in this inbox view." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filteredTickets.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Subject</th><th>Category</th><th>Priority</th><th>Status</th><th>Requester</th><th>Action</th></tr></thead>
              <tbody>
                {vm.filteredTickets.map((t) => (
                  <tr key={String(t.id)}>
                    <td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td>
                    <td>{t.subject}</td><td>{t.category || 'General'}</td>
                    <td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td><td><SupportStatusBadge value={t.status} /></td>
                    <td>{t.requesterName || t.requesterEmail || 'Customer'}</td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelectedTicket(t)}>Open Case</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <AgentLiveChatSection chatQueue={vm.chatQueue} activeChats={vm.activeChats} onRefresh={() => void vm.refresh()} />
      <AgentTicketDrawer ticket={selectedTicket} onClose={() => setSelectedTicket(null)} onUpdated={() => void vm.refresh()} />
    </SupportShell>
  );
};
