import React from 'react';
import { useSystemAdminBillingOverview } from '../../../../system-admin/hooks/useSystemAdminBillingOverview';
import { BillingOverviewMetricsSection } from '../../../../system-admin/components/billing/overview/BillingOverviewMetricsSection';
import { BillingQuickActionsSection } from '../../../../system-admin/components/billing/overview/BillingQuickActionsSection';
import { BillingRevenueStreamsSection } from '../../../../system-admin/components/billing/overview/BillingRevenueStreamsSection';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';

export interface SystemAdminBillingOverviewPageProps {
  activeRole?: string;
}

export const SystemAdminBillingOverviewPage: React.FC<SystemAdminBillingOverviewPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { overview, loading, error, sweeping, actionMessage, clearActionMessage, triggerSweep } =
    useSystemAdminBillingOverview();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Billing & Revenue Overview">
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

export const SystemBillingOverviewPage = SystemAdminBillingOverviewPage;
