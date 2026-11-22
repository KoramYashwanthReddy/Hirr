import React from 'react';
import { LayoutGrid, CreditCard, Layers, Clock } from 'lucide-react';

export interface BillingAdminSubNavProps {
  activeTab?: string;
  onSelectTab?: (tabId: string) => void;
}

export const BillingAdminSubNav: React.FC<BillingAdminSubNavProps> = ({
  activeTab = 'all',
  onSelectTab,
}) => {
  const tabs = [
    { id: 'all', label: 'Billing Overview', icon: LayoutGrid },
    { id: 'gateways', label: 'Payment Gateways', icon: CreditCard },
    { id: 'plans', label: 'Subscription Tiers', icon: Layers },
    { id: 'dunning', label: 'Dunning & Retries', icon: Clock },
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
                ? 'bg-emerald-600 text-white shadow-xs'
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
