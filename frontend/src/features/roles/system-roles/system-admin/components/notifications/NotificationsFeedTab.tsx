import React from 'react';
import {
  Search,
  Check,
  Trash2,
  AlertCircle,
  AlertTriangle,
  Info,
  CheckCircle2,
  Mail,
  Smartphone,
  Globe,
  Radio,
} from 'lucide-react';
import {
  SystemNotificationItem,
  NotificationSeverity,
  NotificationChannel,
} from '../../types/system-admin-notifications.types';

export interface NotificationsFeedTabProps {
  notifications: SystemNotificationItem[];
  filterSeverity: NotificationSeverity | 'ALL';
  onFilterChange: (severity: NotificationSeverity | 'ALL') => void;
  searchQuery: string;
  onSearchChange: (query: string) => void;
  onMarkRead: (id: string) => void;
  onDismiss: (id: string) => void;
}

export const NotificationsFeedTab: React.FC<NotificationsFeedTabProps> = ({
  notifications,
  filterSeverity,
  onFilterChange,
  searchQuery,
  onSearchChange,
  onMarkRead,
  onDismiss,
}) => {
  const getSeverityBadge = (sev: NotificationSeverity) => {
    switch (sev) {
      case 'CRITICAL':
        return { icon: AlertCircle, bg: 'bg-rose-50 text-rose-700 border-rose-200' };
      case 'WARNING':
        return { icon: AlertTriangle, bg: 'bg-amber-50 text-amber-700 border-amber-200' };
      case 'SUCCESS':
        return { icon: CheckCircle2, bg: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
      default:
        return { icon: Info, bg: 'bg-blue-50 text-blue-700 border-blue-200' };
    }
  };

  const getChannelIcon = (ch: NotificationChannel) => {
    switch (ch) {
      case 'EMAIL':
        return <Mail className="w-3.5 h-3.5 text-slate-400" />;
      case 'SMS':
        return <Smartphone className="w-3.5 h-3.5 text-slate-400" />;
      case 'WEBHOOK':
        return <Globe className="w-3.5 h-3.5 text-slate-400" />;
      default:
        return <Radio className="w-3.5 h-3.5 text-slate-400" />;
    }
  };

  return (
    <div className="space-y-4">
      {/* Controls Bar: Search & Severity Filters */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 p-4 bg-white rounded-2xl border border-slate-200/90 shadow-xs">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search notifications by title, content, or category..."
            className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-slate-50 focus:bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>

        <div className="flex items-center gap-1.5 overflow-x-auto pb-1 sm:pb-0">
          {(['ALL', 'CRITICAL', 'WARNING', 'INFO', 'SUCCESS'] as const).map((sev) => (
            <button
              key={sev}
              type="button"
              onClick={() => onFilterChange(sev)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer ${
                filterSeverity === sev
                  ? 'bg-slate-900 text-white font-bold shadow-2xs'
                  : 'bg-slate-100 hover:bg-slate-200/80 text-slate-600'
              }`}
            >
              {sev}
            </button>
          ))}
        </div>
      </div>

      {/* Notifications List */}
      {notifications.length === 0 ? (
        <div className="p-12 text-center bg-white rounded-3xl border border-slate-200/90 shadow-xs">
          <Info className="w-8 h-8 text-slate-300 mx-auto mb-2" />
          <p className="text-sm font-semibold text-slate-700">No notifications found</p>
          <p className="text-xs text-slate-400 mt-1">Try resetting search filters or check back later.</p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {notifications.map((n) => {
            const badge = getSeverityBadge(n.severity);
            const SevIcon = badge.icon;
            return (
              <div
                key={n.id}
                className={`group flex items-start justify-between gap-4 p-4 md:p-5 rounded-2xl border transition-all ${
                  n.read
                    ? 'bg-white border-slate-200/70 hover:border-slate-300'
                    : 'bg-blue-50/20 border-blue-200/80 shadow-2xs hover:border-blue-300'
                }`}
              >
                <div className="flex items-start gap-3.5 min-w-0">
                  <div className={`p-2 rounded-xl border shrink-0 mt-0.5 ${badge.bg}`}>
                    <SevIcon className="w-4 h-4" />
                  </div>

                  <div className="space-y-1 min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-xs font-bold text-slate-900 font-display">
                        {n.title}
                      </span>
                      <span className={`inline-flex items-center px-1.5 py-0.2 rounded text-[10px] font-mono font-bold border ${badge.bg}`}>
                        {n.severity}
                      </span>
                      <span className="inline-flex items-center gap-1 text-[10px] font-mono font-medium text-slate-500 bg-slate-100 px-2 py-0.5 rounded">
                        {getChannelIcon(n.channel)}
                        {n.channel}
                      </span>
                      <span className="text-[10px] font-mono font-semibold text-slate-400">
                        {n.category}
                      </span>
                    </div>

                    <p className="text-xs text-slate-600 leading-relaxed max-w-3xl">
                      {n.message}
                    </p>

                    <div className="flex items-center gap-3 pt-1 text-[11px] text-slate-400 font-mono">
                      <span>{n.timestamp}</span>
                      {n.recipientEmail && <span>• {n.recipientEmail}</span>}
                    </div>
                  </div>
                </div>

                {/* Quick Item Actions */}
                <div className="flex items-center gap-1.5 shrink-0">
                  {!n.read && (
                    <button
                      type="button"
                      onClick={() => onMarkRead(n.id)}
                      className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 hover:text-blue-600 text-xs shadow-2xs transition-colors cursor-pointer"
                      title="Mark as read"
                    >
                      <Check className="w-3.5 h-3.5" />
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => onDismiss(n.id)}
                    className="p-1.5 rounded-lg border border-slate-200 bg-white hover:bg-rose-50 text-slate-400 hover:text-rose-600 text-xs shadow-2xs transition-colors cursor-pointer"
                    title="Dismiss"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
