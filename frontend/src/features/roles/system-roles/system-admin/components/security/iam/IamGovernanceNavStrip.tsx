import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { IAM_GOVERNANCE_TABS } from '../../../../data/iam-governance.data';

export const IamGovernanceNavStrip: React.FC = () => {
  const { pathname } = useLocation();

  return (
    <nav
      aria-label="Roles and Permissions Governance"
      className="flex flex-wrap gap-1.5 rounded-2xl border border-slate-200 bg-white p-2 shadow-xs"
    >
      {IAM_GOVERNANCE_TABS.map((tab) => {
        const active = pathname === tab.path || pathname === `${tab.path}/`;
        return (
          <Link
            key={tab.path}
            to={tab.path}
            className={`rounded-xl px-3 py-1.5 text-xs font-semibold transition-colors ${
              active
                ? 'bg-slate-900 text-white'
                : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
            }`}
          >
            {tab.label}
          </Link>
        );
      })}
    </nav>
  );
};
