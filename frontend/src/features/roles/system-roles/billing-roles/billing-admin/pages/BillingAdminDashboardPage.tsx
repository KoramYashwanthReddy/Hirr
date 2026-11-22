import React, { useState } from 'react';
import { useBillingAdmin } from '../hooks/useBillingAdmin';
import {
  BillingAdminHeader,
  BillingAdminSubNav,
  PaymentGatewayHealthCard,
  SubscriptionTiersManager,
  DunningSchedulePanel,
  BillingAdminFooter,
} from '../components';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { billingAdminStyles } from '../styles/billing-admin.styles';

export const BillingAdminDashboardPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, refreshMetrics, syncGateway } = useBillingAdmin();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout activeRole="BILLING_ADMIN" pageTitle="Billing Administrator">
      <div className={billingAdminStyles.main}>
        <BillingAdminHeader
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />

        <BillingAdminSubNav activeTab={activeTab} onSelectTab={setActiveTab} />

        {(activeTab === 'all' || activeTab === 'gateways') && (
          <PaymentGatewayHealthCard
            gateways={metrics.gateways}
            isExecuting={isExecuting}
            onSyncGateway={syncGateway}
          />
        )}

        {(activeTab === 'all' || activeTab === 'plans') && (
          <SubscriptionTiersManager tiers={metrics.subscriptionTiers} />
        )}

        {(activeTab === 'all' || activeTab === 'dunning') && (
          <DunningSchedulePanel />
        )}

        <BillingAdminFooter />
      </div>
    </AdminConsoleLayout>
  );
};
