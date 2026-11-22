import React from 'react';
import { Layers, RotateCcw, CheckCircle2 } from 'lucide-react';
import { JobQueueItem } from '../../../types/system-admin.types';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface JobQueueManagerProps {
  queues: JobQueueItem[];
  isExecuting: boolean;
  onReplayDlq: () => void;
}

export const JobQueueManager: React.FC<JobQueueManagerProps> = ({
  queues,
  isExecuting,
  onReplayDlq,
}) => {
  return (
    <div className={systemAdminStyles.card}>
      <div className={systemAdminStyles.cardHeader}>
        <div>
          <h2 className={systemAdminStyles.cardTitle}>
            <Layers className="w-4 h-4 text-sky-600" />
            <span>Asynchronous Job Queues &amp; Worker Pools</span>
          </h2>
          <p className={systemAdminStyles.cardSubtitle}>
            Background event dispatchers, transactional outbox workers, and dead-letter channels
          </p>
        </div>
        <button
          type="button"
          onClick={onReplayDlq}
          disabled={isExecuting}
          className={systemAdminStyles.buttonSecondary}
        >
          <RotateCcw className={`w-3.5 h-3.5 text-sky-600 ${isExecuting ? 'animate-spin' : ''}`} />
          <span>Replay DLQ</span>
        </button>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={systemAdminStyles.tableHeader}>Queue Channel</th>
              <th className={systemAdminStyles.tableHeader}>In-Flight</th>
              <th className={systemAdminStyles.tableHeader}>Queued</th>
              <th className={systemAdminStyles.tableHeader}>Failed</th>
              <th className={systemAdminStyles.tableHeader}>Worker State</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {queues.map((q) => (
              <tr key={q.name} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${systemAdminStyles.tableCell} font-mono font-medium text-slate-800`}>
                  {q.name}
                </td>
                <td className={`${systemAdminStyles.tableCell} font-mono text-indigo-600 font-semibold`}>
                  {q.inFlight}
                </td>
                <td className={`${systemAdminStyles.tableCell} font-mono text-slate-600`}>
                  {q.queued}
                </td>
                <td className={`${systemAdminStyles.tableCell} font-mono`}>
                  {q.failed > 0 ? (
                    <span className="text-rose-600 font-bold">{q.failed}</span>
                  ) : (
                    <span className="text-slate-400">0</span>
                  )}
                </td>
                <td className={systemAdminStyles.tableCell}>
                  {q.status === 'ACTIVE' ? (
                    <span className={systemAdminStyles.badgeGreen}>
                      <CheckCircle2 className="w-3 h-3" />
                      <span>Processing</span>
                    </span>
                  ) : (
                    <span className={systemAdminStyles.badgeNeutral}>
                      <span>Idle</span>
                    </span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
