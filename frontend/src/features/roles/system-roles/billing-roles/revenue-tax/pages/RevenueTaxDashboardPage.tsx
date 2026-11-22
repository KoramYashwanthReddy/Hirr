import React, { useState } from 'react';
import { useRevenueTax } from '../hooks/useRevenueTax';
import {
  RevenueTaxHeader,
  RevenueTaxSubNav,
  Asc606RevenueWaterfallCard,
  StatutoryTaxNexusTable,
  DeferredRevenueAmortizationPanel,
  RevenueTaxFooter,
} from '../components';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { revenueTaxStyles } from '../styles/revenue-tax.styles';

export const RevenueTaxDashboardPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, refreshMetrics, triggerRecalculation } =
    useRevenueTax();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout
      activeRole="REVENUE_TAX_SPECIALIST"
      pageTitle="Revenue Recognition & Tax Specialist"
    >
      <div className={revenueTaxStyles.main}>
        <RevenueTaxHeader
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />
        <RevenueTaxSubNav
          activeTab={activeTab}
          onSelectTab={setActiveTab}
        />

        {(activeTab === 'all' || activeTab === 'waterfall') && (
          <Asc606RevenueWaterfallCard waterfall={metrics.waterfall} />
        )}

        {(activeTab === 'all' || activeTab === 'nexus') && (
          <StatutoryTaxNexusTable nexusList={metrics.taxNexus} />
        )}

        {(activeTab === 'all' || activeTab === 'deferred') && (
          <DeferredRevenueAmortizationPanel
            isExecuting={isExecuting}
            onRecalculate={triggerRecalculation}
          />
        )}

        <RevenueTaxFooter
          recognizedRevenue={metrics.monthlyRecognizedRevenueFormatted}
          deferredBalance={metrics.deferredRevenueBalanceFormatted}
        />
      </div>
    </AdminConsoleLayout>
  );
};
