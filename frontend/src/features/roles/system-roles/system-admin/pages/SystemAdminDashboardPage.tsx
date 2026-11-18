import React from 'react';
import { useSystemAdmin } from '../hooks/useSystemAdmin';
import { SystemAdminHeader } from '../components/SystemAdminHeader';
import { ClusterMetricsCard } from '../components/ClusterMetricsCard';
import { JobQueueManager } from '../components/JobQueueManager';
import { RunbookExecutionPanel } from '../components/RunbookExecutionPanel';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminDashboardPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, lastResult, refreshMetrics, triggerRunbook } =
    useSystemAdmin();

  return (
    <div className={systemAdminStyles.container}>
      <main className={systemAdminStyles.main}>
        <SystemAdminHeader
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />

        <ClusterMetricsCard metrics={metrics} />

        <div className="grid grid-cols-1 gap-8">
          <JobQueueManager
            queues={metrics.activeJobQueues}
            isExecuting={isExecuting}
            onReplayDlq={() => triggerRunbook('REPLAY_DLQ_MESSAGES')}
          />

          <RunbookExecutionPanel
            isExecuting={isExecuting}
            lastResult={lastResult}
            onExecute={triggerRunbook}
          />
        </div>
      </main>
    </div>
  );
};
