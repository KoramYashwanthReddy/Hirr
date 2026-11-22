import React from 'react';
import { useSystemAdminBillingOverview } from '../../../hooks/useSystemAdminBillingOverview';
import { BillingOverviewMetricsSection } from '../../../components/billing/overview/BillingOverviewMetricsSection';
import { BillingQuickActionsSection } from '../../../components/billing/overview/BillingQuickActionsSection';
import { BillingRevenueStreamsSection } from '../../../components/billing/overview/BillingRevenueStreamsSection';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../sections';

export const SystemAdminBillingOverviewPage: React.FC = () => {
  const { overview, loading, error, sweeping, actionMessage, clearActionMessage, triggerSweep } =
    useSystemAdminBillingOverview();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Billing & Revenue Overview">
      <main className={systemAdminStyles.main}>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading financial telemetry & revenue analytics...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <>
            <BillingOverviewMetricsSection overview={overview} />
            <BillingQuickActionsSection
              onSweep={triggerSweep}
              isSweeping={sweeping}
              actionMessage={actionMessage}
              onClearMessage={clearActionMessage}
            />
            <BillingRevenueStreamsSection overview={overview} />
          </>
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
