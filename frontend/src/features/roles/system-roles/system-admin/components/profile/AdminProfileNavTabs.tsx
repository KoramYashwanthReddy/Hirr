import React from 'react';
import {
  User,
  Shield,
  Laptop,
  FileText,
} from 'lucide-react';
import { ProfileTabId } from '../../types/system-admin-profile.types';

export interface AdminProfileNavTabsProps {
  activeTab: ProfileTabId;
  onTabChange: (tab: ProfileTabId) => void;
}

export const AdminProfileNavTabs: React.FC<AdminProfileNavTabsProps> = ({
  activeTab,
  onTabChange,
}) => {
  const tabs = [
    { id: 'overview' as ProfileTabId, label: 'Identity & Details', icon: User },
    { id: 'security' as ProfileTabId, label: 'Security & IAM Credentials', icon: Shield },
    { id: 'sessions' as ProfileTabId, label: 'Device Trust & Sessions', icon: Laptop },
    { id: 'audit' as ProfileTabId, label: 'Audit Activity Log', icon: FileText },
  ];

  return (
    <div className="flex border-b border-slate-200 gap-2 mb-6 overflow-x-auto scrollbar-none">
      {tabs.map((tab) => {
        const Icon = tab.icon;
        const isActive = activeTab === tab.id;
        return (
          <button
            key={tab.id}
            type="button"
            onClick={() => onTabChange(tab.id)}
            className={`flex items-center gap-2 px-4 py-3 border-b-2 text-xs font-semibold whitespace-nowrap transition-all cursor-pointer ${
              isActive
                ? 'border-blue-600 text-blue-600 font-bold bg-blue-50/40 rounded-t-xl'
                : 'border-transparent text-slate-500 hover:text-slate-800 hover:border-slate-300'
            }`}
          >
            <Icon className={`w-4 h-4 ${isActive ? 'text-blue-600' : 'text-slate-400'}`} />
            <span>{tab.label}</span>
          </button>
        );
      })}
    </div>
  );
};
