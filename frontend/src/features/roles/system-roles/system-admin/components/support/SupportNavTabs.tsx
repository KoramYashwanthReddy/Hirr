import React from 'react';
import {
  LayoutDashboard,
  Ticket,
  GitBranch,
  Flame,
  Timer,
  Users,
  BookOpen,
  Sparkles,
  ShieldCheck,
} from 'lucide-react';
import { SupportTabId } from '../../types/system-admin-support.types';

export interface SupportNavTabsProps {
  activeTab: SupportTabId;
  onTabChange: (tab: SupportTabId) => void;
  openTicketsCount?: number;
  criticalIncidentsCount?: number;
}

export const SupportNavTabs: React.FC<SupportNavTabsProps> = ({
  activeTab,
  onTabChange,
  openTicketsCount = 0,
  criticalIncidentsCount = 0,
}) => {
  const tabs = [
    { id: 'command-center' as SupportTabId, label: 'Command Center', icon: LayoutDashboard },
    { id: 'tickets' as SupportTabId, label: 'Tickets & Queues', icon: Ticket, count: openTicketsCount },
    { id: 'triage' as SupportTabId, label: 'Triage & Routing', icon: GitBranch },
    { id: 'escalations' as SupportTabId, label: 'Escalations & Incidents', icon: Flame, badge: criticalIncidentsCount > 0 ? `${criticalIncidentsCount} P1` : undefined, badgeCritical: true },
    { id: 'sla' as SupportTabId, label: 'SLA Matrix', icon: Timer },
    { id: 'teams' as SupportTabId, label: 'Workforce & Teams', icon: Users },
    { id: 'knowledge' as SupportTabId, label: 'Knowledge & Macros', icon: BookOpen },
    { id: 'copilot' as SupportTabId, label: 'Omnichannel Copilot', icon: Sparkles },
    { id: 'audit' as SupportTabId, label: 'Audit & Compliance', icon: ShieldCheck },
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
            className={`flex items-center gap-2 px-3.5 py-2.5 rounded-xl text-xs font-semibold whitespace-nowrap transition-all duration-150 cursor-pointer ${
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
                  isActive ? 'bg-white/20 text-white' : 'bg-blue-50 text-blue-700 border border-blue-200'
                }`}
              >
                {tab.count}
              </span>
            )}
            {tab.badge && (
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono font-bold ${
                  isActive
                    ? 'bg-white text-rose-600'
                    : 'bg-rose-50 text-rose-700 border border-rose-200 animate-pulse'
                }`}
              >
                {tab.badge}
              </span>
            )}
          </button>
        );
      })}
    </div>
  );
};
