import React from 'react';
import { useSystemAdmin } from '../../../../system-admin/hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  JobQueuesSection,
  SystemAdminFooterSection,
} from '../../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';

export interface JobQueuesPageProps {
  activeRole?: string;
}

export const JobQueuesPage: React.FC<JobQueuesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { metrics, isLoading, isExecuting, refreshMetrics, triggerRunbook } =
    useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Asynchronous Job Queues">
      <main className={systemAdminStyles.main}>
        <SystemAdminHeaderSection
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />
        <SystemAdminSubNavSection activeTab="queues" />
        <JobQueuesSection
          queues={metrics.activeJobQueues}
          isExecuting={isExecuting}
          onReplayDlq={() => triggerRunbook('REPLAY_DLQ_MESSAGES')}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
