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
      label: 'TOTAL INTEGRATIONS',
      value: loading ? '…' : String(totalIntegrations),
      sub: 'Platform connectors registered',
      icon: Layers,
      iconColor: 'text-blue-600',
      iconBg: 'bg-blue-50',
    },
    {
      label: 'OPERATIONAL SERVICES',
      value: loading ? '…' : String(operationalServices),
      sub: health?.uptimePercentage != null ? `${health.uptimePercentage}% SLA availability` : 'Live service health',
      icon: Zap,
      iconColor: 'text-emerald-600',
      iconBg: 'bg-emerald-50',
    },
    {
      label: 'AVG RESPONSE LATENCY',
      value: loading ? '…' : avgLatency,
      sub: 'Sub-second inter-service telemetry',
      icon: Clock,
      iconColor: 'text-amber-600',
      iconBg: 'bg-amber-50',
      valueLg: true,
    },
    {
      label: 'ACTIVE WEBHOOK STREAMS',
      value: loading ? '…' : String(activeWebhooks),
      sub: 'Real-time event subscriptions',
      icon: Webhook,
      iconColor: 'text-violet-600',
      iconBg: 'bg-violet-50',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        return (
          <div
            key={c.label}
            className="p-5 rounded-2xl border border-slate-200/90 bg-white shadow-xs flex flex-col gap-3"
          >
            <div className="flex items-center justify-between">
              <span className="text-[10px] font-bold text-slate-500 uppercase tracking-wider leading-tight">
                {c.label}
              </span>
              <div className={`p-2 rounded-lg ${c.iconBg} ${c.iconColor}`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div>
              <div className={`font-bold font-space-grotesk tracking-tight text-slate-900 ${c.valueLg ? 'text-3xl' : 'text-3xl'}`}>
                {c.value}
              </div>
              <div className="mt-1 text-xs text-slate-500">{c.sub}</div>
            </div>
          </div>
        );
      })}
    </div>
  );
};
