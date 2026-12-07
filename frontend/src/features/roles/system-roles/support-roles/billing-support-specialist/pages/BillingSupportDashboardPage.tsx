import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useBillingSupport } from '../hooks/useBillingSupport';
import { BillingRefundModal } from '../components/BillingRefundModal';
import { BillingSupportTab } from '../types/billing-support.types';

export const BillingSupportDashboardPage: React.FC = () => {
  const vm = useBillingSupport();
  const [refundModalOpen, setRefundModalOpen] = useState(false);

  return (
    <SupportShell
      activeNav="billing"
      roleCode="BILLING_SUPPORT_SPECIALIST"
      badgeText="BS"
      badgeBg="linear-gradient(135deg, #059669, #34d399)"
      title="Billing Support Specialist Workspace"
      subtitle="Role: BILLING_SUPPORT_SPECIALIST • Refunds, Disputes & Subscription Reconciliation"
      subtitleColor="#34d399"
      pillText="Financial Support Hub"
      pillBg="rgba(16, 185, 129, 0.2)"
      pillColor="#34d399"
      requiredRoles={['BILLING_SUPPORT_SPECIALIST', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
      headerActions={<button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }} onClick={() => setRefundModalOpen(true)}>+ New Refund Request</button>}
    >
      <SupportKpiGrid
        items={[
          { id: 'q', label: 'Billing Tickets', value: vm.tickets.length, subtitle: 'Invoices & billing inquiries', valueColor: '#38bdf8' },
          { id: 'pend', label: 'Pending Refunds', value: vm.stats.pendingCount ?? vm.refunds.filter((r) => r.status === 'PENDING').length, subtitle: 'Awaiting authorization', valueColor: '#f59e0b' },
          { id: 'exec', label: 'Executed Refunds', value: vm.stats.executedCount ?? 0, subtitle: 'Completed payouts', valueColor: '#34d399' },
          { id: 'disp', label: 'Payment Disputes', value: vm.stats.disputedCount ?? vm.disputes.length, subtitle: 'Active chargebacks', valueColor: '#ef4444' },
        ]}
      />
      <div className="ticket-tabs" role="tablist">
        {(['tickets', 'refunds', 'disputes'] as BillingSupportTab[]).map((tab) => (
          <button key={tab} type="button" role="tab" aria-selected={vm.activeTab === tab} className={`ticket-tab-btn${vm.activeTab === tab ? ' active' : ''}`} onClick={() => vm.setActiveTab(tab)}>
            {tab === 'tickets' ? 'Billing Support Queue' : tab === 'refunds' ? 'Refund Requests Queue' : 'Payment Disputes Queue'}
          </button>
        ))}
      </div>
      <section className="ticket-card" aria-label="Billing Support Operations">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{vm.activeTab.toUpperCase()} Queue</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.activeTab === 'tickets' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Reference</th><th>Subject</th><th>Status</th><th>Priority</th><th>Requester</th></tr></thead><tbody>
            {vm.tickets.length === 0 ? <tr><td colSpan={5} className="ticket-empty">No billing tickets found.</td></tr> : vm.tickets.map((t) => (
              <tr key={String(t.id)}><td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td><td>{t.subject}</td><td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td><td>{t.requesterName || 'Customer'}</td></tr>
            ))}
          </tbody></table></div>
        )}
        {!vm.isLoading && !vm.error && vm.activeTab === 'refunds' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Reference</th><th>Transaction</th><th>Amount</th><th>Status</th><th>Actions</th></tr></thead><tbody>
            {vm.refunds.length === 0 ? <tr><td colSpan={5} className="ticket-empty">No refund requests found.</td></tr> : vm.refunds.map((r) => (
              <tr key={String(r.id)}>
                <td><span className="ref-code">{r.referenceCode || r.id}</span></td><td>{r.transactionReference || '-'}</td>
                <td>{r.amount ?? ((r.amountCents || 0) / 100)} {r.currency || 'USD'}</td><td><SupportStatusBadge value={r.status} /></td>
                <td style={{ display: 'flex', gap: 6 }}>
                  {r.status === 'PENDING' && <button type="button" className="ticket-btn ticket-btn-primary" onClick={() => void vm.handleRefundAction(r.id, 'APPROVE')}>Approve</button>}
                  {r.status === 'APPROVED' && <button type="button" className="ticket-btn ticket-btn-primary" onClick={() => void vm.handleRefundAction(r.id, 'EXECUTE')}>Execute</button>}
                </td>
              </tr>
            ))}
          </tbody></table></div>
        )}
        {!vm.isLoading && !vm.error && vm.activeTab === 'disputes' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Reference</th><th>Type</th><th>Amount</th><th>Status</th></tr></thead><tbody>
            {vm.disputes.length === 0 ? <tr><td colSpan={4} className="ticket-empty">No payment disputes found.</td></tr> : vm.disputes.map((d) => (
              <tr key={String(d.id)}><td><span className="ref-code">{d.referenceCode || d.id}</span></td><td>{d.disputeType || 'CHARGEBACK'}</td><td>{d.amount ?? 0}</td><td><SupportStatusBadge value={d.status} /></td></tr>
            ))}
          </tbody></table></div>
        )}
      </section>
      <BillingRefundModal open={refundModalOpen} onClose={() => setRefundModalOpen(false)} onSuccess={() => void vm.refresh()} />
    </SupportShell>
  );
};
