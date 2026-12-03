import React from 'react';
import { Bell, CheckCircle2, Clock, Send } from 'lucide-react';
import { NotificationAnalyticsMetrics } from '../../types/system-admin-notifications.types';

export interface NotificationsKpiCardsProps {
  metrics: NotificationAnalyticsMetrics | null;
  unreadCount: number;
}

export const NotificationsKpiCards: React.FC<NotificationsKpiCardsProps> = ({
  metrics,
  unreadCount,
}) => {
  const cards = [
    {
      title: 'Active Unread Alerts',
      value: String(unreadCount),
      subtext: unreadCount > 0 ? 'Requires operator review' : 'All alerts acknowledged',
      icon: Bell,
      color: unreadCount > 0 ? 'text-amber-600 bg-amber-50 border-amber-200' : 'text-emerald-600 bg-emerald-50 border-emerald-200',
    },
    {
      title: '24h Total Deliveries',
      value: metrics ? metrics.totalDispatched24h.toLocaleString() : '0',
      subtext: metrics && metrics.totalDispatched24h > 0 ? 'Across active transport channels' : 'No outgoing dispatches recorded',
      icon: Send,
      color: 'text-blue-600 bg-blue-50 border-blue-200',
    },
    {
      title: 'Delivery SLA Rate',
      value: metrics && metrics.totalDispatched24h > 0 ? `${metrics.deliverySuccessRate}%` : '100%',
      subtext: `${metrics?.bouncedDeliveriesCount ?? 0} bounces recorded`,
      icon: CheckCircle2,
      color: 'text-emerald-600 bg-emerald-50 border-emerald-200',
    },
    {
      title: 'Average Dispatch Latency',
      value: metrics && metrics.totalDispatched24h > 0 ? `${metrics.avgDeliveryLatencyMs}ms` : '0ms',
      subtext: 'Broker to gateway transit time',
      icon: Clock,
      color: 'text-indigo-600 bg-indigo-50 border-indigo-200',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
      {cards.map((c, i) => {
        const Icon = c.icon;
        return (
          <div
            key={i}
            className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs hover:border-blue-200 transition-colors"
          >
            <div className="flex items-center justify-between mb-3">
              <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
                {c.title}
              </span>
              <div className={`p-2 rounded-xl border ${c.color}`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div className="text-2xl font-bold font-display text-slate-900 tracking-tight">
              {c.value}
            </div>
            <div className="text-xs text-slate-500 mt-1">
              {c.subtext}
            </div>
          </div>
        );
      })}
    </div>
  );
};
