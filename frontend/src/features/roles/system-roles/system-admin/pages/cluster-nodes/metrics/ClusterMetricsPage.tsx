import React from 'react';
import { useSystemAdmin } from '../../../hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  ClusterMetricsSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const ClusterMetricsPage: React.FC = () => {
  const { metrics, isLoading, refreshMetrics } = useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Cluster Nodes & Infrastructure">
      <main className={systemAdminStyles.main}>
        <SystemAdminHeaderSection
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />
        <SystemAdminSubNavSection activeTab="cluster" />
        <ClusterMetricsSection metrics={metrics} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
