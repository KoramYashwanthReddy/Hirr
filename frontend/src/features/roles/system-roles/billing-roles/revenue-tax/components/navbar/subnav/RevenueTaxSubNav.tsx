import React from 'react';
import { LayoutGrid, BarChart3, Globe, Layers } from 'lucide-react';

export interface RevenueTaxSubNavProps {
  activeTab?: string;
  onSelectTab?: (tabId: string) => void;
}

export const RevenueTaxSubNav: React.FC<RevenueTaxSubNavProps> = ({
  activeTab = 'all',
  onSelectTab,
}) => {
  const tabs = [
    { id: 'all', label: 'Revenue Overview', icon: LayoutGrid },
    { id: 'waterfall', label: 'ASC 606 Waterfall', icon: BarChart3 },
    { id: 'nexus', label: 'Global Tax Nexus', icon: Globe },
    { id: 'deferred', label: 'Deferred Amortization', icon: Layers },
  ];

  return (
    <nav className="flex items-center gap-2 border-b border-slate-200 pb-3 overflow-x-auto scrollbar-none">
      {tabs.map((tab) => {
        const Icon = tab.icon;
        const isActive = activeTab === tab.id;
        return (
          <button
            key={tab.id}
            type="button"
            onClick={() => onSelectTab?.(tab.id)}
            className={`inline-flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-all cursor-pointer ${
              isActive
                ? 'bg-violet-600 text-white shadow-xs'
                : 'bg-white text-slate-600 hover:text-slate-900 hover:bg-slate-50 border border-slate-200'
            }`}
          >
            <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-white' : 'text-slate-400'}`} />
            <span>{tab.label}</span>
          </button>
        );
      })}
    </nav>
  );
};
