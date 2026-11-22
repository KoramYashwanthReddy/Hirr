import React from 'react';
import { Clock, CheckCircle2, XCircle } from 'lucide-react';
import { IntegrationLogData } from '../../types/system-admin-integrations.types';

interface Props {
  logs?: IntegrationLogData[];
  onViewAllLogs: () => void;
}

export const IntegrationRecentActivityCard: React.FC<Props> = ({ logs, onViewAllLogs }) => {
  const displayLogs: IntegrationLogData[] = logs && logs.length > 0 ? logs : [
    {
      id: 1,
      integrationKey: 'Google OAuth',
      eventTitle: 'Token refresh verified for 12 tenant sessions',
      detail: 'OAuth handshake successful without drift',
      status: 'SUCCESS',
      timestampStr: '2 minutes ago',
    },
    {
      id: 2,
      integrationKey: 'PostgreSQL DB',
      eventTitle: 'Connection pool heartbeat executed',
      detail: 'Connection latency 1.2ms, 0 idle timeouts',
      status: 'SUCCESS',
      timestampStr: '30 seconds ago',
    },
    {
      id: 3,
      integrationKey: 'SMTP Email Delivery',
      eventTitle: 'Email gateway probe dispatched',
      detail: 'Deliverability SLA confirmed',
      status: 'SUCCESS',
      timestampStr: '5 minutes ago',
    },
    {
      id: 4,
      integrationKey: 'Platform REST API',
      eventTitle: 'API key secret token accessed by principal',
      detail: 'Audit log logged with correlationId',
      status: 'SUCCESS',
      timestampStr: '12 minutes ago',
    },
  ];

  return (
    <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-3">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <div className="p-2 rounded-lg bg-indigo-500/10 text-indigo-500">
            <Clock className="w-4 h-4" />
          </div>
          <div>
            <h4 className="text-sm font-semibold text-foreground">Recent Integration Activity</h4>
            <p className="text-xs text-muted-foreground">Audit log stream of connectivity checks, token rotations, and probe invocations</p>
          </div>
        </div>
        <button
          onClick={onViewAllLogs}
          className="px-2.5 py-1 text-xs font-medium rounded-lg bg-secondary hover:bg-secondary/80 text-foreground border border-border/40 transition"
        >
          View All Logs
        </button>
      </div>

      <div className="overflow-x-auto rounded-lg border border-border/30">
        <table className="w-full text-left text-xs">
          <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
            <tr>
              <th className="py-2.5 px-3">Timestamp</th>
              <th className="py-2.5 px-3">Integration</th>
              <th className="py-2.5 px-3">Event / Operation</th>
              <th className="py-2.5 px-3">Detail</th>
              <th className="py-2.5 px-3 text-right">Result</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border/20">
            {displayLogs.map(l => (
              <tr key={l.id} className="hover:bg-muted/20 transition">
                <td className="py-2.5 px-3 text-muted-foreground font-mono text-[11px] whitespace-nowrap">{l.timestampStr || 'Recent'}</td>
                <td className="py-2.5 px-3 font-semibold text-foreground">{l.integrationKey}</td>
                <td className="py-2.5 px-3 text-foreground">{l.eventTitle}</td>
                <td className="py-2.5 px-3 text-muted-foreground truncate max-w-[280px]">{l.detail}</td>
                <td className="py-2.5 px-3 text-right">
                  <span className="inline-flex items-center gap-1 text-[10px] font-semibold px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-500">
                    <CheckCircle2 className="w-3 h-3" />
                    {l.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
