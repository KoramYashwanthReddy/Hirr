import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useSupportManager } from '../hooks/useSupportManager';
import { ManagerCapacityModal } from '../components/ManagerCapacityModal';
import { ManagerInspectDrawer } from '../components/ManagerInspectDrawer';
import { ManagerRosterSection } from '../components/ManagerRosterSection';
import { ManagerAgentItem, ManagerBacklogTicket } from '../types/support-manager.types';

export const SupportManagerDashboardPage: React.FC = () => {
  const vm = useSupportManager();
  const [capacityAgent, setCapacityAgent] = useState<ManagerAgentItem | null>(null);
  const [inspectTicket, setInspectTicket] = useState<ManagerBacklogTicket | null>(null);

  return (
    <SupportShell
      activeNav="manager"
      roleCode="SUPPORT_MANAGER"
      badgeText="SM"
      badgeBg="linear-gradient(135deg, #7e22ce, #c084fc)"
      title="Support Manager Operations & Workload"
      subtitle="Role: SUPPORT_MANAGER • Operations & Departmental Governance"
      subtitleColor="#c084fc"
      pillText="Executive Operations Hub"
      pillBg="rgba(192, 132, 252, 0.2)"
      pillColor="#c084fc"
      requiredRoles={['SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'total', label: 'Support Personnel', value: vm.summary.totalAgents ?? vm.agents.length, subtitle: 'Active agents in department', valueColor: '#38bdf8' },
          { id: 'avail', label: 'Available / Busy', value: `${vm.summary.availableAgents ?? 0} / ${vm.summary.busyAgents ?? 0}`, subtitle: 'Operational readiness', valueColor: '#10b981' },
          { id: 'active', label: 'Active Assigned Tickets', value: vm.summary.activeTickets ?? vm.filteredBacklog.length, subtitle: 'Across active lifecycle states', valueColor: '#f59e0b' },
          { id: 'util', label: 'Department Utilization', value: `${vm.summary.utilizationPercentage ?? 0}%`, subtitle: 'Total capacity utilization', valueColor: '#a855f7' },
          { id: 'unassigned', label: 'Unassigned Pool', value: vm.summary.unassignedPool ?? 0, subtitle: 'Tickets needing assignment', valueColor: '#ef4444' },
        ]}
      />
      <ManagerRosterSection agents={vm.agents} onRefresh={() => void vm.refresh()} onToggleStatus={(id, st) => void vm.toggleAgentStatus(id, st)} onSelectCapacity={setCapacityAgent} />
      <section className="ticket-card" aria-label="Departmental Ticket Backlog Oversight">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Departmental Ticket Backlog Oversight</h2>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}><option value="ALL">All Statuses</option><option value="NEW">New</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In Progress</option><option value="AWAITING_CUSTOMER">Awaiting Customer</option><option value="RESOLVED">Resolved</option><option value="CLOSED">Closed</option></select>
            <select className="ticket-select" value={vm.priorityFilter} onChange={(e) => vm.setPriorityFilter(e.target.value)}><option value="ALL">All Priorities</option><option value="CRITICAL">Critical</option><option value="HIGH">High</option><option value="MEDIUM">Medium</option><option value="LOW">Low</option></select>
            <input type="text" className="ticket-input" placeholder="Search reference, subject..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filteredBacklog.length === 0} emptyMessage="No backlog tickets found." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filteredBacklog.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Subject</th><th>Category</th><th>Status</th><th>Priority</th><th>Assignee</th><th>Actions</th></tr></thead>
              <tbody>
                {vm.filteredBacklog.map((t) => {
                  const ref = t.referenceCode || t.ticketNumber || String(t.id);
                  return (
                    <tr key={String(t.id)}>
                      <td><span className="ref-code">{ref}</span></td><td>{t.subject}</td><td>{t.category || 'General'}</td>
                      <td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td><td>{t.assigneeName || 'Unassigned'}</td>
                      <td style={{ display: 'flex', gap: 6 }}>
                        <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setInspectTicket(t)}>Inspect</button>
                        {t.status !== 'CLOSED' && <button type="button" className="ticket-btn ticket-btn-danger" onClick={() => void vm.closeTicket(ref)}>Close</button>}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <ManagerCapacityModal agent={capacityAgent} onClose={() => setCapacityAgent(null)} onSuccess={() => void vm.refresh()} />
      <ManagerInspectDrawer ticket={inspectTicket} onClose={() => setInspectTicket(null)} />
    </SupportShell>
  );
};
