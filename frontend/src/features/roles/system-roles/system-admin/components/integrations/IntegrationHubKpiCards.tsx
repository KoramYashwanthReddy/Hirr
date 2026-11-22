import React from 'react';
import { Layers, Zap, Clock, Webhook } from 'lucide-react';
import { SystemHealthData, ApiIntegrationsOverviewData } from '../../types/system-admin-integrations.types';

interface Props {
  health: SystemHealthData | null;
  overview: ApiIntegrationsOverviewData | null;
  loading: boolean;
}

export const IntegrationHubKpiCards: React.FC<Props> = ({ health, overview, loading }) => {
  const totalIntegrations = health?.totalIntegrationsCount ?? 0;
  const operationalServices = health?.operationalIntegrationsCount ?? 0;
  const avgLatency = health?.avgLatency ?? '—';
  const activeWebhooks = health?.activeWebhooksCount ?? (overview?.webhooks?.filter(w => w.active).length ?? 0);

  const cards = [
    {
      label: 'Total Integrations',
      value: loading ? '…' : String(totalIntegrations),
      sub: 'Platform connectors registered',
      icon: Layers,
      iconColor: 'text-blue-400',
      iconBg: 'bg-blue-500/15',
    },
    {
      label: 'Operational Services',
      value: loading ? '…' : String(operationalServices),
      sub: `${health?.uptimePercentage ?? '—'} SLA availability`,
      icon: Zap,
      iconColor: 'text-emerald-400',
      iconBg: 'bg-emerald-500/15',
    },
    {
      label: 'Avg Response Latency',
      value: loading ? '…' : avgLatency,
      sub: 'Sub-second inter-service telemetry',
      icon: Clock,
      iconColor: 'text-amber-400',
      iconBg: 'bg-amber-500/15',
      valueLg: true,
    },
    {
      label: 'Active Webhook Streams',
      value: loading ? '…' : String(activeWebhooks),
      sub: 'Real-time event subscriptions',
      icon: Webhook,
      iconColor: 'text-violet-400',
      iconBg: 'bg-violet-500/15',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        return (
          <div key={c.label} className="p-5 rounded-xl border border-border/40 bg-card/60 backdrop-blur-sm flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-muted-foreground uppercase tracking-wider">{c.label}</span>
              <div className={`p-2 rounded-lg ${c.iconBg} ${c.iconColor}`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div>
              <div className={`font-bold font-space-grotesk tracking-tight text-foreground ${c.valueLg ? 'text-3xl' : 'text-3xl'}`}>
                {c.value}
              </div>
              <div className="mt-1 text-xs text-muted-foreground">{c.sub}</div>
            </div>
          </div>
        );
      })}
    </div>
  );
};
