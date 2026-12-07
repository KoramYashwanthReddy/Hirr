import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { RefreshCw } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { SubscriptionOverviewPanel } from './SubscriptionOverviewPanel';
import { UpgradePlanModal } from './UpgradePlanModal';
import { UsageQuotasPanel } from './UsageQuotasPanel';
import { InvoicesPanel } from './InvoicesPanel';
import { TaxCompliancePanel } from './TaxCompliancePanel';
import { BillingView, useCompanyBilling } from '../../hooks/useCompanyBilling';
import { LedgerJournalEntry } from '../../types/company-billing.types';

export const CompanyBillingWorkspace: React.FC<{ view: BillingView }> = ({ view }) => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get('tab');
  const [upgradeOpen, setUpgradeOpen] = useState(tabParam === 'plans');
  const b = useCompanyBilling(view);

  useEffect(() => {
    if (tabParam === 'plans') setUpgradeOpen(true);
  }, [tabParam]);

  const closeUpgradeModal = () => {
    setUpgradeOpen(false);
    if (tabParam) setSearchParams({});
  };

  if (b.loading) return <CompanyStateBanner variant="loading" title="Loading Billing & Quotas" />;
  if (b.error) {
    return (
      <CompanyStateBanner
        variant={b.error.status === 403 ? 'forbidden' : 'error'}
        title={b.error.status === 403 ? 'Billing Access Restricted' : 'Unable to load billing data'}
        message={b.error.message}
        correlationId={b.error.correlationId}
        onRetry={b.reload}
      />
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex justify-end">
        <button type="button" onClick={b.reload} className={companyRoleStyles.secondaryBtn}>
          <RefreshCw className="w-4 h-4" /> Refresh
        </button>
      </div>

      {view === 'subscription-billing' && (
        <SubscriptionOverviewPanel
          subscription={b.subscription}
          history={b.history}
          transactions={b.transactions}
          onOpenUpgradeModal={() => setUpgradeOpen(true)}
          onPreviewCancel={b.previewCancel}
          onCancel={b.cancelSubscription}
          onReverseCancel={b.reverseCancel}
        />
      )}

      {view === 'usage-limits' && (
        <UsageQuotasPanel
          subscriptionInfo={b.usageSub}
          quotas={b.quotas}
          features={b.features}
          alerts={b.alerts}
          rollovers={b.rollovers}
          overages={b.overages}
          dataFreshness={b.dataFreshness}
          seatInventory={b.seatInventory}
          seatAllocations={b.seatAllocations}
          eligibleMembers={b.eligibleMembers}
          onOpenUpgradeModal={() => setUpgradeOpen(true)}
          onAllocateSeat={b.allocateSeat}
          onReleaseSeat={b.releaseSeat}
        />
      )}

      {view === 'invoices' && (
        <InvoicesPanel invoices={b.invoices} onDownloadPdf={b.downloadInvoicePdf} onResendEmail={b.resendInvoice} />
      )}

      {view === 'tax-compliance' && (
        <div className="space-y-6">
          <TaxCompliancePanel profile={b.taxProfile} onSave={b.saveTaxProfile} onVerify={b.verifyTaxProfile} />
          <InvoicesPanel invoices={b.invoices} onDownloadPdf={b.downloadInvoicePdf} onResendEmail={b.resendInvoice} />
        </div>
      )}

      {view === 'ledger' && (
        <CompanyDataTable<LedgerJournalEntry>
          rows={b.ledger}
          getRowKey={(r, i) => String(r.id ?? r.journalNumber ?? i)}
          emptyTitle="No ledger entries"
          emptyMessage="Financial ledger journal entries will appear here."
          columns={[
            { key: 'num', header: 'Journal #', render: (r) => <span className="font-mono text-xs">{String(r.journalNumber || r.id || '—')}</span> },
            { key: 'title', header: 'Description', render: (r) => String(r.description || r.sourceModule || r.type || '—') },
            {
              key: 'amount',
              header: 'Amount',
              render: (r) => {
                const amt = r.totalDebitAmount ?? r.amount;
                return amt !== undefined && amt !== null ? `${r.currency ? `${r.currency} ` : ''}${amt}` : '—';
              },
            },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.postingStatus || r.status || '—')}</span> },
          ]}
        />
      )}

      <UpgradePlanModal
        isOpen={upgradeOpen}
        onClose={closeUpgradeModal}
        subscription={b.subscription}
        plans={b.plans}
        onCompleted={b.reload}
      />
    </div>
  );
};
