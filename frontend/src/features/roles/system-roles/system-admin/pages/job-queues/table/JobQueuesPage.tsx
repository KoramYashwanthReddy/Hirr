import React from 'react';
import { useSystemAdmin } from '../../../hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  JobQueuesSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const JobQueuesPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, refreshMetrics, triggerRunbook } =
    useSystemAdmin();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Asynchronous Job Queues">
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
