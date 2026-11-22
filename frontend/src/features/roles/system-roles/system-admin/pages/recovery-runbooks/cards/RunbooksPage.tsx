import React from 'react';
import { useSystemAdmin } from '../../../hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  RunbooksSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const RunbooksPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, lastResult, refreshMetrics, triggerRunbook } =
    useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Automated Operational Runbooks">
      <main className={systemAdminStyles.main}>
        <SystemAdminHeaderSection
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />
        <SystemAdminSubNavSection activeTab="runbooks" />
        <RunbooksSection
          isExecuting={isExecuting}
          lastResult={lastResult}
          onExecute={triggerRunbook}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
