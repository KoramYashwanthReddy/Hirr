import React from 'react';
import {
  Inbox,
  AlertTriangle,
  Send,
  Radio,
  FileText,
  Sliders,
  BarChart3,
} from 'lucide-react';
import { NotificationTabId } from '../../types/system-admin-notifications.types';

export interface NotificationsNavTabsProps {
  activeTab: NotificationTabId;
  onTabChange: (tab: NotificationTabId) => void;
  unreadCount?: number;
}

export const NotificationsNavTabs: React.FC<NotificationsNavTabsProps> = ({
  activeTab,
  onTabChange,
  unreadCount = 0,
}) => {
  const tabs = [
    { id: 'feed' as NotificationTabId, label: 'Live Alert Feed', icon: Inbox, count: unreadCount },
    { id: 'alerts' as NotificationTabId, label: 'Platform Incidents', icon: AlertTriangle },
    { id: 'deliveries' as NotificationTabId, label: 'Delivery Audit Log', icon: Send },
    { id: 'broadcast' as NotificationTabId, label: 'Broadcast Studio', icon: Radio },
    { id: 'templates' as NotificationTabId, label: 'Templates & Layouts', icon: FileText },
    { id: 'channels' as NotificationTabId, label: 'Channel Routing & Rules', icon: Sliders },
    { id: 'analytics' as NotificationTabId, label: 'Telemetry & SLA', icon: BarChart3 },
  ];

  return (
    <div className="flex items-center gap-1.5 overflow-x-auto pb-2 mb-6 border-b border-slate-200 [scrollbar-width:none]">
      {tabs.map((tab) => {
        const Icon = tab.icon;
        const isActive = activeTab === tab.id;
        return (
          <button
            key={tab.id}
            type="button"
            onClick={() => onTabChange(tab.id)}
            className={`flex items-center gap-2 px-4 py-2.5 rounded-xl text-xs font-semibold whitespace-nowrap transition-all duration-150 cursor-pointer ${
              isActive
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20 font-bold'
                : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100/80 font-medium'
            }`}
          >
            <Icon className={`w-4 h-4 shrink-0 ${isActive ? 'text-white' : 'text-slate-400'}`} />
            <span>{tab.label}</span>
            {tab.count !== undefined && tab.count > 0 && (
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono font-bold ${
                  isActive ? 'bg-white/20 text-white' : 'bg-rose-50 text-rose-700 border border-rose-200'
                }`}
              >
                {tab.count}
              </span>
            )}
          </button>
        );
      })}
    </div>
  );
};
