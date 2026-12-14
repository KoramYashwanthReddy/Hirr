import React from 'react';
import { Link } from 'react-router-dom';
import { Tag, Sparkles, Plus } from 'lucide-react';
import { PlanDefinition } from '../../types/system-admin-billing.types';

interface Props {
  plans: PlanDefinition[];
  audienceFilter: string;
  onAudienceChange: (audience: string) => void;
  onCreateNewPlan: () => void;
}

export const PlansHeaderSection: React.FC<Props> = ({
  plans,
  audienceFilter,
  onAudienceChange,
  onCreateNewPlan,
}) => {
  const activeCount = plans.filter((p) => p.status === 'ACTIVE').length;

  const tabs = [
    { id: 'ALL', label: 'All Plans', count: plans.length },
    { id: 'COMPANY', label: 'Company Workspaces', count: plans.filter((p) => p.audience === 'COMPANY').length },
    { id: 'INDIVIDUAL_USER', label: 'Candidate Passes', count: plans.filter((p) => p.audience === 'INDIVIDUAL_USER').length },
    { id: 'ADDON', label: 'Add-ons & Credits', count: plans.filter((p) => p.audience === 'ADDON').length },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Tag className="w-5 h-5 text-blue-600" />
            <h1 className="text-xl font-bold text-slate-900 tracking-tight font-display">
              Plan Catalog & Tier Architecture
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            Manage multi-tier subscriptions, audience entitlements, and commercial feature sets across the platform.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200/60 text-xs font-semibold">
            <Sparkles className="w-3.5 h-3.5" />
            <span>{activeCount} Active</span>
          </div>
          <Link
            to="/system-admin/subscriptions/plan-builder"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
          >
            Plan Builder Studio
          </Link>
          <button
            type="button"
            onClick={onCreateNewPlan}
            className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 transition-colors shadow-xs cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            Create Plan
          </button>
        </div>
      </div>

      <div className="flex items-center gap-1 border-b border-slate-200 overflow-x-auto pb-px">
        {tabs.map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => onAudienceChange(tab.id)}
            className={`px-3 py-2 text-xs font-semibold rounded-t-xl border-b-2 transition-colors flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              audienceFilter === tab.id
                ? 'border-blue-600 text-blue-600 bg-blue-50/50'
                : 'border-transparent text-slate-500 hover:text-slate-900 hover:bg-slate-50'
            }`}
          >
            <span>{tab.label}</span>
            <span
              className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono ${
                audienceFilter === tab.id ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600'
              }`}
            >
              {tab.count}
            </span>
          </button>
        ))}
      </div>
    </div>
  );
};
