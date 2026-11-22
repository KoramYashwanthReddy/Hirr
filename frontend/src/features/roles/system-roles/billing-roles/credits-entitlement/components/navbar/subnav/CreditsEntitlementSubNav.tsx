import React from 'react';

interface CreditsEntitlementSubNavProps {
  activeTab: 'pools' | 'escrow' | 'adjustments';
  onTabChange: (tab: 'pools' | 'escrow' | 'adjustments') => void;
}

export const CreditsEntitlementSubNav: React.FC<CreditsEntitlementSubNavProps> = ({
  activeTab,
  onTabChange,
}) => {
  const tabs = [
    { id: 'pools', label: 'Enterprise Credit Pools' },
    { id: 'escrow', label: 'Referral Escrow Monitor' },
    { id: 'adjustments', label: 'Credit Grant Adjustments' },
  ] as const;

  return (
    <div className="flex border-b border-slate-200 dark:border-slate-800 space-x-4">
      {tabs.map((tab) => {
        const isActive = activeTab === tab.id;
        return (
          <button
            key={tab.id}
            onClick={() => onTabChange(tab.id)}
            className={`pb-3 px-1 text-sm font-medium transition-colors border-b-2 ${
              isActive
                ? 'border-indigo-600 text-indigo-600 dark:border-indigo-400 dark:text-indigo-400'
                : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400 dark:hover:text-slate-200'
            }`}
          >
            {tab.label}
          </button>
        );
      })}
    </div>
  );
};
