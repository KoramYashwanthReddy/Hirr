import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useEscalationManager } from '../hooks/useEscalationManager';
import { EscalationActionDrawer } from '../components/EscalationActionDrawer';
import { EscalationCreateModal } from '../components/EscalationCreateModal';
import { EscalationRecord } from '../types/escalation-manager.types';

export const EscalationManagerDashboardPage: React.FC = () => {
  const vm = useEscalationManager();
  const [selected, setSelected] = useState<EscalationRecord | null>(null);
  const [createOpen, setCreateOpen] = useState(false);

  return (
    <SupportShell
      activeNav="escalation"
      roleCode="ESCALATION_MANAGER"
      badgeText="EM"
      badgeBg="linear-gradient(135deg, #d97706, #f59e0b)"
      title="Escalation Manager Command Desk"
      subtitle="Role: ESCALATION_MANAGER • Critical SLA Overrides, Transfers & Executive Complaints"
      subtitleColor="#fbbf24"
      pillText="Escalation Control Hub"
      pillBg="rgba(245, 158, 11, 0.2)"
      pillColor="#fbbf24"
      requiredRoles={['ESCALATION_MANAGER', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
      headerActions={<button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#d97706' }} onClick={() => setCreateOpen(true)}>+ Create Escalation</button>}
    >
      <SupportKpiGrid
        items={[
          { id: 'active', label: 'Active Escalations', value: vm.metrics.activeEscalations ?? vm.filtered.length, subtitle: 'Open & in-progress escalations', valueColor: '#ef4444' },
          { id: 'pending', label: 'Pending Acceptance', value: vm.metrics.pendingAcceptance ?? vm.filtered.filter((e) => e.status === 'PENDING').length, subtitle: 'Awaiting owner acceptance', valueColor: '#f59e0b' },
          { id: 'paused', label: 'SLA Paused', value: vm.metrics.slaPausedCount ?? vm.filtered.filter((e) => e.slaPaused).length, subtitle: 'Frozen SLA clocks', valueColor: '#38bdf8' },
          { id: 'resolved', label: 'Resolved Today', value: vm.metrics.resolvedToday ?? 0, subtitle: 'Completed escalations', valueColor: '#34d399' },
        ]}
      />
      <section className="ticket-card" aria-label="Escalations Queue">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Escalation Operations Queue</h2>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}>
              <option value="ALL">All Statuses</option><option value="PENDING">Pending</option><option value="ACCEPTED">Accepted</option><option value="IN_PROGRESS">In Progress</option><option value="RESOLVED">Resolved</option><option value="CLOSED">Closed</option>
            </select>
            <input type="text" className="ticket-input" placeholder="Search reference, title..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filtered.length === 0} emptyMessage="No escalations found." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filtered.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Title</th><th>Ticket Ref</th><th>Priority</th><th>Status</th><th>Owner</th><th>Action</th></tr></thead>
              <tbody>
                {vm.filtered.map((esc) => (
                  <tr key={String(esc.id)}>
                    <td><span className="ref-code">{esc.referenceCode || `ESC-${esc.id}`}</span></td>
                    <td>{esc.title || esc.subject}</td><td>{esc.ticketReference || '-'}</td>
                    <td><SupportStatusBadge value={esc.priority || esc.severity || 'HIGH'} /></td><td><SupportStatusBadge value={esc.status} /></td>
                    <td>{esc.ownerName || 'Unassigned'}</td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelected(esc)}>Manage</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <EscalationActionDrawer escalation={selected} onClose={() => setSelected(null)} onUpdated={() => void vm.refresh()} />
      <EscalationCreateModal open={createOpen} onClose={() => setCreateOpen(false)} onSuccess={() => void vm.refresh()} />
    </SupportShell>
  );
};
