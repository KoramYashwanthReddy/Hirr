import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useSupportTeamLead } from '../hooks/useSupportTeamLead';
import { TeamLeadInspectDrawer } from '../components/TeamLeadInspectDrawer';
import { TeamLeadReassignModal } from '../components/TeamLeadReassignModal';
import { TeamLeadRosterSection } from '../components/TeamLeadRosterSection';
import { TeamLeadTicket } from '../types/support-team-lead.types';

export const SupportTeamLeadDashboardPage: React.FC = () => {
  const vm = useSupportTeamLead();
  const [inspectTicket, setInspectTicket] = useState<TeamLeadTicket | null>(null);
  const [reassignTicket, setReassignTicket] = useState<TeamLeadTicket | null>(null);

  return (
    <SupportShell
      activeNav="lead"
      roleCode="SUPPORT_TEAM_LEAD"
      badgeText="TL"
      badgeBg="linear-gradient(135deg, #d97706, #fbbf24)"
      title="Support Team Lead Dashboard"
      subtitle="Role: SUPPORT_TEAM_LEAD • Operational Queue & Team Oversight"
      subtitleColor="#fbbf24"
      pillText="Team Supervision Hub"
      pillBg="rgba(251, 191, 36, 0.2)"
      pillColor="#fbbf24"
      requiredRoles={['SUPPORT_TEAM_LEAD', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'queues', label: 'Active Team Queues', value: vm.metrics.queueCount, subtitle: 'Managed triage streams', valueColor: '#38bdf8' },
          { id: 'reassign', label: 'Pending Reassignment', value: vm.metrics.pendingReassignment, subtitle: 'Unassigned or escalated pool', valueColor: '#f59e0b' },
          { id: 'critical', label: 'Critical SLA Cases', value: vm.metrics.criticalSla, subtitle: 'Immediate attention required', valueColor: '#ef4444' },
          { id: 'online', label: 'Team Agents Online', value: vm.metrics.onlineAgents, subtitle: 'Active available staff', valueColor: '#34d399' },
        ]}
      />
      <TeamLeadRosterSection roster={vm.roster} />
      <section className="ticket-card" aria-label="Queue and Triage Stream">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
            <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc', marginRight: 8 }}>Queue &amp; Triage Stream</h2>
            <select className="ticket-select" value={vm.queueFilter} onChange={(e) => vm.setQueueFilter(e.target.value)}><option value="ALL">All Managed Queues</option>{vm.queues.map((q) => <option key={String(q.id)} value={q.name}>{q.name}</option>)}</select>
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}><option value="ALL">All Statuses</option><option value="NEW">New</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In Progress</option><option value="AWAITING_CUSTOMER">Awaiting Customer</option><option value="ESCALATED">Escalated</option></select>
            <select className="ticket-select" value={vm.priorityFilter} onChange={(e) => vm.setPriorityFilter(e.target.value)}><option value="ALL">All Priorities</option><option value="CRITICAL">Critical</option><option value="HIGH">High</option><option value="MEDIUM">Medium</option><option value="LOW">Low</option></select>
          </div>
          <div style={{ display: 'flex', gap: 8 }}>
            <input type="text" className="ticket-input" placeholder="Search reference, subject..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh Queue</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filteredTickets.length === 0} emptyMessage="No tickets match the selected filters." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filteredTickets.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Subject</th><th>Status</th><th>Priority</th><th>Queue / Category</th><th>Current Assignee</th><th>Action</th></tr></thead>
              <tbody>
                {vm.filteredTickets.map((t) => (
                  <tr key={String(t.id)}>
                    <td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td><td>{t.subject}</td>
                    <td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td>
                    <td>{t.queueName || t.category || 'General'}</td><td>{t.assigneeName || 'Unassigned'}</td>
                    <td style={{ display: 'flex', gap: 6 }}><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setInspectTicket(t)}>Inspect</button><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setReassignTicket(t)}>Reassign</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <TeamLeadReassignModal ticket={reassignTicket} roster={vm.roster} queues={vm.queues} onClose={() => setReassignTicket(null)} onSuccess={() => void vm.refresh()} />
      <TeamLeadInspectDrawer ticket={inspectTicket} onClose={() => setInspectTicket(null)} />
    </SupportShell>
  );
};
