import React from 'react';
import { Bell, RefreshCw, Send, CheckCheck } from 'lucide-react';

export interface NotificationsHeaderProps {
  unreadCount: number;
  isLoading: boolean;
  onRefresh: () => void;
  onMarkAllRead: () => void;
  onOpenBroadcast: () => void;
}

export const NotificationsHeader: React.FC<NotificationsHeaderProps> = ({
  unreadCount,
  isLoading,
  onRefresh,
  onMarkAllRead,
  onOpenBroadcast,
}) => {
  return (
    <div className="relative overflow-hidden rounded-3xl bg-white border border-slate-200/90 shadow-xs p-6 md:p-8 mb-6">
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-6">
        {/* Title and Unread Status */}
        <div className="flex items-start md:items-center gap-5">
          <div className="relative shrink-0">
            <div className="w-14 h-14 md:w-16 md:h-16 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white flex items-center justify-center shadow-lg shadow-blue-600/20 border-2 border-white">
              <Bell className="w-7 h-7" />
            </div>
            {unreadCount > 0 && (
              <span className="absolute -top-1 -right-1 w-5 h-5 rounded-full bg-rose-500 border-2 border-white flex items-center justify-center text-white text-[10px] font-mono font-bold animate-pulse">
                {unreadCount}
              </span>
            )}
          </div>

          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="text-xl md:text-2xl font-bold font-display text-slate-900 tracking-tight">
                Enterprise Notification Command Center
              </h1>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200/80">
                SYSTEM_ADMIN • Root Dispatch
              </span>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-mono font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
                Broker Active
              </span>
            </div>
            <p className="text-xs text-slate-500">
              Centralized platform delivery engine: In-App feed, incident alerts, transactional dispatch, and tenant broadcasts.
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex flex-wrap items-center gap-2.5 shrink-0 self-end md:self-center">
          <button
            type="button"
            onClick={onOpenBroadcast}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs shadow-blue-600/20 transition-colors cursor-pointer"
          >
            <Send className="w-3.5 h-3.5" />
            <span>Broadcast Alert</span>
          </button>

          <button
            type="button"
            onClick={onMarkAllRead}
            disabled={unreadCount === 0}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold shadow-2xs transition-colors cursor-pointer disabled:opacity-50"
          >
            <CheckCheck className="w-3.5 h-3.5 text-slate-500" />
            <span>Mark All Read</span>
          </button>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="p-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 text-xs shadow-2xs transition-colors cursor-pointer disabled:opacity-50"
            title="Refresh Feed"
          >
            <RefreshCw className={`w-4 h-4 ${isLoading ? 'animate-spin text-blue-600' : 'text-slate-400'}`} />
          </button>
        </div>
      </div>
    </div>
  );
};
