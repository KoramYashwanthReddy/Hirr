import React, { useState } from 'react';
import { useBillingOperations } from '../hooks/useBillingOperations';
import {
  BillingOperationsHeader,
  BillingOperationsSubNav,
  UncollectedInvoicesTable,
  CollectionsRecoveryCard,
  AccountReconciliationPanel,
  BillingOperationsFooter,
} from '../components';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { billingOperationsStyles } from '../styles/billing-operations.styles';

export const BillingOperationsDashboardPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, refreshMetrics, capturePayment } =
    useBillingOperations();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout
      activeRole="BILLING_OPERATIONS_SPECIALIST"
      pageTitle="Billing Operations Specialist"
    >
      <div className={billingOperationsStyles.main}>
        <BillingOperationsHeader
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />

        <BillingOperationsSubNav activeTab={activeTab} onSelectTab={setActiveTab} />

        {(activeTab === 'all' || activeTab === 'invoices') && (
          <UncollectedInvoicesTable
            invoices={metrics.invoices}
            isExecuting={isExecuting}
            onCapturePayment={capturePayment}
          />
        )}

        {(activeTab === 'all' || activeTab === 'collections') && (
          <CollectionsRecoveryCard />
        )}

        {(activeTab === 'all' || activeTab === 'reconciliation') && (
          <AccountReconciliationPanel reconciliation={metrics.reconciliation} />
        )}

        <BillingOperationsFooter />
      </div>
    </AdminConsoleLayout>
  );
};
