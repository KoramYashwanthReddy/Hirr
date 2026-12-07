import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useTrustSafety } from '../hooks/useTrustSafety';
import { TrustSafetyDetailDrawer } from '../components/TrustSafetyDetailDrawer';
import { TrustSafetyCreateModal } from '../components/TrustSafetyCreateModal';
import { TrustSafetyInvestigation } from '../types/trust-safety.types';

export const TrustSafetyDashboardPage: React.FC = () => {
  const vm = useTrustSafety();
  const [selected, setSelected] = useState<TrustSafetyInvestigation | null>(null);
  const [createOpen, setCreateOpen] = useState(false);

  return (
    <SupportShell
      activeNav="trust-safety"
      roleCode="TRUST_SAFETY_SPECIALIST"
      badgeText="T&S"
      badgeBg="linear-gradient(135deg, #dc2626, #f87171)"
      title="Trust & Safety Specialist Workspace"
      subtitle="Role: TRUST_SAFETY_SPECIALIST • Fraud Defense, Abuse Triage & Recruitment Integrity"
      subtitleColor="#f87171"
      pillText="Restricted Security Hub"
      pillBg="rgba(239, 68, 68, 0.2)"
      pillColor="#f87171"
      requiredRoles={['TRUST_SAFETY_SPECIALIST', 'SUPPORT_SPECIALIST', 'SUPPORT_ADMIN']}
      headerActions={<button type="button" className="ticket-btn ticket-btn-danger" onClick={() => setCreateOpen(true)}>+ Register Investigation</button>}
    >
      <SupportKpiGrid
        items={[
          { id: 'open', label: 'Open Investigations', value: vm.metrics.openInvestigations ?? vm.filtered.filter((i) => i.status !== 'CLOSED').length, subtitle: 'Active restricted cases', valueColor: '#38bdf8' },
          { id: 'risk', label: 'High / Critical Risk', value: vm.metrics.highRiskCount ?? vm.filtered.filter((i) => i.severity === 'CRITICAL' || i.severity === 'HIGH').length, subtitle: 'Immediate protective review', valueColor: '#ef4444' },
          { id: 'esc', label: 'Escalated Cases', value: vm.metrics.escalatedCount ?? 0, subtitle: 'Executive or legal review', valueColor: '#f59e0b' },
          { id: 'closed', label: 'Adjudicated & Closed', value: vm.metrics.closedCount ?? 0, subtitle: 'Completed investigations', valueColor: '#34d399' },
        ]}
      />
      <section className="ticket-card" aria-label="Trust and Safety Investigations">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Restricted Investigations Queue</h2>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <select className="ticket-select" value={vm.statusFilter} onChange={(e) => vm.setStatusFilter(e.target.value)}>
              <option value="ALL">All Statuses</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In Progress</option><option value="ESCALATED">Escalated</option><option value="CLOSED">Closed</option>
            </select>
            <input type="text" className="ticket-input" placeholder="Search reference, title..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filtered.length === 0} emptyMessage="No investigations found." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filtered.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Title</th><th>Category</th><th>Severity</th><th>Status</th><th>Action</th></tr></thead>
              <tbody>
                {vm.filtered.map((inv) => (
                  <tr key={String(inv.id)}>
                    <td><span className="ref-code">{inv.referenceCode || `TS-${inv.id}`}</span></td>
                    <td>{inv.title || inv.subject}</td><td>{inv.category || 'SAFETY'}</td>
                    <td><SupportStatusBadge value={inv.severity || 'HIGH'} /></td><td><SupportStatusBadge value={inv.status} /></td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelected(inv)}>Inspect Case</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <TrustSafetyDetailDrawer investigation={selected} onClose={() => setSelected(null)} onUpdated={() => void vm.refresh()} />
      <TrustSafetyCreateModal open={createOpen} onClose={() => setCreateOpen(false)} onSuccess={() => void vm.refresh()} />
    </SupportShell>
  );
};
