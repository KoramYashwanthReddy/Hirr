import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useTechnicalSupport } from '../hooks/useTechnicalSupport';
import { TechnicalInspectDrawer } from '../components/TechnicalInspectDrawer';
import { TechnicalSupportTicket } from '../types/technical-support.types';

export const TechnicalSupportDashboardPage: React.FC = () => {
  const vm = useTechnicalSupport();
  const [selected, setSelected] = useState<TechnicalSupportTicket | null>(null);

  return (
    <SupportShell
      activeNav="technical"
      roleCode="TECHNICAL_SUPPORT_SPECIALIST"
      badgeText="TS"
      title="Technical Support Specialist Workspace"
      subtitle="Role: TECHNICAL_SUPPORT_SPECIALIST (Tier 2 Technical Track)"
      pillText="Technical Diagnostics Hub"
      requiredRoles={['TECHNICAL_SUPPORT_SPECIALIST', 'SUPPORT_SPECIALIST', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'total', label: 'Active Technical Cases', value: vm.metrics.total, subtitle: 'Platform, API & integration defects', valueColor: '#38bdf8' },
          { id: 'crit', label: 'Critical Incidents', value: vm.metrics.critical, subtitle: 'High impact / critical SLA items', valueColor: '#ef4444' },
          { id: 'await', label: 'Awaiting Customer', value: vm.metrics.awaiting, subtitle: 'Diagnostics info requested', valueColor: '#f59e0b' },
          { id: 'res', label: 'Resolved Cases', value: vm.metrics.resolved, subtitle: 'Successfully remediated', valueColor: '#10b981' },
        ]}
      />
      <section className="ticket-card" aria-label="Technical Investigation Queue">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
          <div><h2 style={{ margin: '0 0 2px 0', fontSize: 16, color: '#f8fafc' }}>Technical Investigation Queue</h2><p style={{ color: '#94a3b8', fontSize: 12, margin: 0 }}>Tier 2 engineering defect triage, root cause analysis, and case remediation.</p></div>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}>
              <option value="ALL">All Statuses</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In Progress</option><option value="AWAITING_CUSTOMER">Awaiting Customer</option><option value="RESOLVED">Resolved</option>
            </select>
            <input type="text" className="ticket-input" placeholder="Search reference, subject..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh Queue</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filteredTickets.length === 0} emptyMessage="No technical tickets match the current filter." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filteredTickets.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Subject</th><th>Status</th><th>Priority</th><th>Category</th><th>Assignee</th><th>Actions</th></tr></thead>
              <tbody>
                {vm.filteredTickets.map((t) => (
                  <tr key={String(t.id)}>
                    <td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td>
                    <td>{t.subject}</td><td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td>
                    <td>{t.category || 'TECH'}</td><td>{t.assigneeName || 'Unassigned'}</td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelected(t)}>Inspect</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <TechnicalInspectDrawer ticket={selected} onClose={() => setSelected(null)} onUpdated={() => void vm.refresh()} />
    </SupportShell>
  );
};
