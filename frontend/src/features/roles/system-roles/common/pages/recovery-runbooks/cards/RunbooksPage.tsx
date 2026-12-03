import React from 'react';
import { useSystemAdmin } from '../../../../system-admin/hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  RunbooksSection,
  SystemAdminFooterSection,
} from '../../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';

export interface RunbooksPageProps {
  activeRole?: string;
}

export const RunbooksPage: React.FC<RunbooksPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { metrics, isLoading, isExecuting, lastResult, refreshMetrics, triggerRunbook } =
    useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Automated Operational Runbooks">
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
