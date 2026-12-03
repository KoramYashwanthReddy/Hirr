import React from 'react';
import { useSystemAdmin } from '../../../../system-admin/hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  ClusterMetricsSection,
  SystemAdminFooterSection,
} from '../../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';

export interface ClusterMetricsPageProps {
  activeRole?: string;
}

export const ClusterMetricsPage: React.FC<ClusterMetricsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { metrics, isLoading, refreshMetrics } = useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Cluster Nodes & Infrastructure">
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
