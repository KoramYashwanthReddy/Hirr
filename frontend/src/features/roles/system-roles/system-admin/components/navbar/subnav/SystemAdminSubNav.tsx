import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { LayoutGrid, Building2, Users } from 'lucide-react';

export interface SystemAdminSubNavProps {
  activeTab?: string;
  onSelectTab?: (tabId: string) => void;
}

export const SystemAdminSubNav: React.FC<SystemAdminSubNavProps> = ({
  activeTab,
  onSelectTab,
}) => {
  const location = useLocation();

  const tabs = [
    { id: 'all', label: 'Platform Overview', path: '/system-admin', icon: LayoutGrid },
    { id: 'companies', label: 'Recent Companies', path: '/system-admin', icon: Building2 },
    { id: 'users', label: 'Users Directory', path: '/system-admin/users', icon: Users },
  ];

  const currentTab =
    activeTab ||
    (location.pathname.includes('/users')
      ? 'users'
      : 'all');

  return (
    <div className="flex items-center justify-between border-b border-slate-200 pb-4">
      <nav
        className="bg-white p-1 rounded-xl border border-slate-200 shadow-xs inline-flex items-center gap-1.5 overflow-x-auto scrollbar-none"
        aria-label="Platform Views Navigation"
      >
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = currentTab === tab.id;
          const baseClasses = `inline-flex items-center gap-2 px-4 py-2 rounded-lg text-xs font-bold transition-all cursor-pointer ${
            isActive
              ? 'bg-sky-600 text-white shadow-xs border border-sky-600'
              : 'bg-white text-slate-700 hover:text-slate-900 hover:bg-slate-50 border border-transparent hover:border-slate-200'
          }`;

          if (tab.id === 'users' && !location.pathname.includes('/users')) {
            return (
              <Link key={tab.id} to={tab.path} className={baseClasses}>
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-white' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </Link>
            );
          }

          if (tab.id === 'all' && location.pathname.includes('/users')) {
            return (
              <Link key={tab.id} to={tab.path} className={baseClasses}>
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-white' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </Link>
            );
          }

          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => onSelectTab?.(tab.id)}
              className={baseClasses}
            >
              <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-white' : 'text-slate-500'}`} />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </nav>
    </div>
  );
};
