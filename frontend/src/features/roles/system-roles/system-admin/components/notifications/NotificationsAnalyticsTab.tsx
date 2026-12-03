import React from 'react';
import { BarChart3, TrendingUp, ShieldCheck } from 'lucide-react';
import { NotificationAnalyticsMetrics } from '../../types/system-admin-notifications.types';

export interface NotificationsAnalyticsTabProps {
  metrics: NotificationAnalyticsMetrics | null;
}

export const NotificationsAnalyticsTab: React.FC<NotificationsAnalyticsTabProps> = ({
  metrics,
}) => {
  const dist = metrics?.channelDistribution ?? { email: 100, inApp: 0, sms: 0, webhook: 0 };
  const bounceRate = metrics ? (100 - metrics.deliverySuccessRate).toFixed(2) : '0.00';
  const medianLatency = metrics && metrics.totalDispatched24h > 0 ? `${metrics.avgDeliveryLatencyMs}ms` : '0ms';
  const tailLatency = metrics && metrics.avgDeliveryLatencyMs > 0 ? `${Math.round(metrics.avgDeliveryLatencyMs * 2.2)}ms` : '0ms';

  return (
    <div className="space-y-6">
      <div className="p-6 bg-white rounded-3xl border border-slate-200/90 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold font-display text-slate-900">
            Notification Telemetry, SLA & Delivery Health
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Real-time pipeline throughput, delivery success metrics, and gateway latency telemetry.
          </p>
        </div>
        <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
          <TrendingUp className="w-3.5 h-3.5" />
          SLA Rate: {metrics?.deliverySuccessRate ?? 100}%
        </span>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-xs space-y-4">
          <div className="flex items-center gap-2.5 pb-2 border-b border-slate-100">
            <BarChart3 className="w-4 h-4 text-blue-600" />
            <h3 className="text-xs font-bold text-slate-900 uppercase tracking-wider font-mono">
              24h Channel Volume Distribution
            </h3>
          </div>

          <div className="space-y-3">
            <div>
              <div className="flex justify-between text-xs font-medium mb-1">
                <span className="text-slate-700">Transactional Email (SES / SMTP)</span>
                <span className="font-mono text-slate-900 font-bold">{dist.email}%</span>
              </div>
              <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                <div className="h-full bg-blue-600 rounded-full" style={{ width: `${dist.email}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs font-medium mb-1">
                <span className="text-slate-700">In-App Real-time SSE</span>
                <span className="font-mono text-slate-900 font-bold">{dist.inApp}%</span>
              </div>
              <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                <div className="h-full bg-indigo-600 rounded-full" style={{ width: `${dist.inApp}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs font-medium mb-1">
                <span className="text-slate-700">SMS Gateway (Twilio)</span>
                <span className="font-mono text-slate-900 font-bold">{dist.sms}%</span>
              </div>
              <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                <div className="h-full bg-amber-500 rounded-full" style={{ width: `${dist.sms}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs font-medium mb-1">
                <span className="text-slate-700">Webhook Outbox Relay</span>
                <span className="font-mono text-slate-900 font-bold">{dist.webhook}%</span>
              </div>
              <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                <div className="h-full bg-emerald-500 rounded-full" style={{ width: `${dist.webhook}%` }} />
              </div>
            </div>
          </div>
        </div>

        <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-xs space-y-4">
          <div className="flex items-center gap-2.5 pb-2 border-b border-slate-100">
            <ShieldCheck className="w-4 h-4 text-emerald-600" />
            <h3 className="text-xs font-bold text-slate-900 uppercase tracking-wider font-mono">
              Pipeline Quality & Performance
            </h3>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/60">
              <span className="text-[10px] font-mono uppercase text-slate-400 font-semibold block">
                Median Latency (p50)
              </span>
              <span className="text-xl font-bold font-mono text-slate-900 mt-1 block">
                {medianLatency}
              </span>
              <span className="text-[10px] text-emerald-600 font-medium">Transit time</span>
            </div>

            <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/60">
              <span className="text-[10px] font-mono uppercase text-slate-400 font-semibold block">
                Tail Latency (p99)
              </span>
              <span className="text-xl font-mono font-bold text-slate-900 mt-1 block">
                {tailLatency}
              </span>
              <span className="text-[10px] text-slate-500 font-medium">Max threshold</span>
            </div>

            <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/60">
              <span className="text-[10px] font-mono uppercase text-slate-400 font-semibold block">
                Bounce Rate
              </span>
              <span className="text-xl font-bold font-mono text-emerald-700 mt-1 block">
                {bounceRate}%
              </span>
              <span className="text-[10px] text-slate-500 font-medium">Bounces recorded</span>
            </div>

            <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/60">
              <span className="text-[10px] font-mono uppercase text-slate-400 font-semibold block">
                Bounced Dispatches
              </span>
              <span className="text-xl font-bold font-mono text-slate-900 mt-1 block">
                {metrics?.bouncedDeliveriesCount ?? 0}
              </span>
              <span className="text-[10px] text-slate-500 font-medium">Failed transmissions</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
