import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useCustomerSuccess } from '../hooks/useCustomerSuccess';
import { CustomerSuccessObjectivesDrawer } from '../components/CustomerSuccessObjectivesDrawer';
import { CustomerRelationshipItem } from '../types/customer-success.types';

export const CustomerSuccessDashboardPage: React.FC = () => {
  const vm = useCustomerSuccess();
  const [selected, setSelected] = useState<CustomerRelationshipItem | null>(null);

  return (
    <SupportShell
      activeNav="customer-success"
      roleCode="CUSTOMER_SUCCESS_MANAGER"
      badgeText="CS"
      badgeBg="linear-gradient(135deg, #0284c7, #06b6d4)"
      title="Customer Success Manager Workspace"
      subtitle="Role: CUSTOMER_SUCCESS_MANAGER • Account Health, QBRs & Retention Objectives"
      subtitleColor="#22d3ee"
      pillText="Customer Retention Hub"
      pillBg="rgba(6, 182, 212, 0.2)"
      pillColor="#22d3ee"
      requiredRoles={['CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'act', label: 'Active Accounts', value: vm.metrics.activeRelationships ?? vm.filtered.length, subtitle: 'Managed customer relationships', valueColor: '#38bdf8' },
          { id: 'healthy', label: 'Healthy Accounts', value: vm.metrics.healthyCount ?? vm.filtered.filter((r) => r.healthStatus === 'HEALTHY').length, subtitle: 'Green health posture', valueColor: '#34d399' },
          { id: 'risk', label: 'At-Risk Accounts', value: vm.metrics.atRiskCount ?? vm.filtered.filter((r) => r.healthStatus === 'AT_RISK').length, subtitle: 'Immediate retention attention', valueColor: '#ef4444' },
          { id: 'obj', label: 'Open Objectives', value: vm.metrics.openObjectives ?? 0, subtitle: 'Active success milestones', valueColor: '#fbbf24' },
        ]}
      />
      <section className="ticket-card" aria-label="Customer Relationships">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Customer Health &amp; Relationships</h2>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <select className="ticket-select" value={vm.healthFilter} onChange={(e) => vm.setHealthFilter(e.target.value)}>
              <option value="ALL">All Health States</option><option value="HEALTHY">Healthy</option><option value="WATCH">Watch</option><option value="AT_RISK">At Risk</option>
            </select>
            <input type="text" className="ticket-input" placeholder="Search company..." value={vm.searchQuery} onChange={(e) => vm.setSearchQuery(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.filtered.length === 0} emptyMessage="No customer relationships found." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.filtered.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Account</th><th>Tier</th><th>Health</th><th>Score</th><th>Owner</th><th>Action</th></tr></thead>
              <tbody>
                {vm.filtered.map((r) => (
                  <tr key={String(r.id)}>
                    <td>{r.companyName || r.accountName || `Account #${r.id}`}</td><td>{r.tier || 'ENTERPRISE'}</td>
                    <td><SupportStatusBadge value={r.healthStatus || 'HEALTHY'} /></td><td>{r.healthScore ?? '-'}</td><td>{r.ownerName || 'Unassigned'}</td>
                    <td><button type="button" className="ticket-btn ticket-btn-primary" onClick={() => setSelected(r)}>Objectives</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      <CustomerSuccessObjectivesDrawer relationship={selected} onClose={() => setSelected(null)} />
    </SupportShell>
  );
};
