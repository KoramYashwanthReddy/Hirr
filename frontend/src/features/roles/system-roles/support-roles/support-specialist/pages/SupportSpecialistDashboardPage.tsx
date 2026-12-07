import React from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useSupportSpecialist } from '../hooks/useSupportSpecialist';

export const SupportSpecialistDashboardPage: React.FC = () => {
  const vm = useSupportSpecialist();

  return (
    <SupportShell
      activeNav="specialist"
      roleCode="SUPPORT_SPECIALIST"
      badgeText="SS"
      badgeBg="linear-gradient(135deg, #7c3aed, #a78bfa)"
      title="Support Specialist Dashboard"
      subtitle="Role: SUPPORT_SPECIALIST (Tier 2 Operations)"
      subtitleColor="#a78bfa"
      pillText="Tier 2 Specialty Hub"
      pillBg="rgba(167, 139, 250, 0.2)"
      pillColor="#a78bfa"
      requiredRoles={['SUPPORT_SPECIALIST', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'tech', label: 'Technical Support', value: vm.counts.tech, subtitle: 'Integration & telemetry errors', valueColor: '#38bdf8' },
          { id: 'bill', label: 'Billing & Invoices', value: vm.counts.billing, subtitle: 'Disputes & subscription reconciliation', valueColor: '#34d399' },
          { id: 'trust', label: 'Trust & Safety', value: vm.counts.trust, subtitle: 'Fraud defense & user compliance', valueColor: '#f87171' },
          { id: 'esc', label: 'Escalated Priority', value: vm.counts.esc, subtitle: 'Urgent specialist routing', valueColor: '#fbbf24' },
        ]}
      />
      <section className="ticket-card" aria-label="Specialized Cases">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Specialized Cases</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh Queue</button>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.tickets.length === 0} emptyMessage="No specialized cases found." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.tickets.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Reference</th><th>Subject</th><th>Specialization</th><th>Status</th><th>Priority</th><th>Created</th></tr></thead>
              <tbody>
                {vm.tickets.map((t) => (
                  <tr key={String(t.id)}>
                    <td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td>
                    <td>{t.subject}</td><td>{t.category || 'SPECIALIZED'}</td>
                    <td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td>
                    <td>{t.createdAt ? t.createdAt.split('T')[0] : '-'}</td>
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
