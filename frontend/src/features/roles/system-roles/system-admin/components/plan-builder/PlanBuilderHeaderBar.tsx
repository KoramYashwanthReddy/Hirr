import React from 'react';
import { GitCompare, Plus, Layers } from 'lucide-react';
import { Link } from 'react-router-dom';

export interface PlanBuilderHeaderBarProps {
  audienceFilter: string;
  onAudienceChange: (aud: string) => void;
  onOpenCompare: () => void;
  onOpenCreate: () => void;
}

const AUDIENCE_TABS = [
  { id: '', label: 'All Plans' },
  { id: 'COMPANY', label: 'Company Plans' },
  { id: 'INDIVIDUAL_USER', label: 'Candidate Plans' },
];

export const PlanBuilderHeaderBar: React.FC<PlanBuilderHeaderBarProps> = ({
  audienceFilter,
  onAudienceChange,
  onOpenCompare,
  onOpenCreate,
}) => (
  <div className="space-y-4">
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
      <div className="flex items-center gap-2.5">
        <Layers className="w-5 h-5 text-blue-600 shrink-0" />
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">
            Dynamic Subscription Plan Builder &amp; Feature Configuration
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Centralized plan creation, entitlement toggles, numeric quotas, dependency guardrails, and version governance.
          </p>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <Link
          to="/system-admin/subscriptions/plans"
          className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          View Plan Catalog
        </Link>
        <button
          type="button"
          onClick={onOpenCompare}
          className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer flex items-center gap-1.5"
        >
          <GitCompare className="w-3.5 h-3.5 text-blue-600" />
          Compare Plans
        </button>
        <button
          type="button"
          onClick={onOpenCreate}
          className="px-3.5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 shadow-xs"
        >
          <Plus className="w-3.5 h-3.5" />
          Create New Plan
        </button>
      </div>
    </div>

    <div className="flex items-center gap-1.5 border-b border-slate-200 pb-px">
      {AUDIENCE_TABS.map((tab) => (
        <button
          key={tab.id || 'ALL'}
          type="button"
          onClick={() => onAudienceChange(tab.id)}
          className={`px-3.5 py-2 text-xs font-bold rounded-t-xl border-b-2 transition-colors cursor-pointer ${
            audienceFilter === tab.id
              ? 'border-blue-600 text-blue-600 bg-blue-50/50'
              : 'border-transparent text-slate-500 hover:text-slate-900 hover:bg-slate-50'
          }`}
        >
          {tab.label}
        </button>
      ))}
    </div>
  </div>
);
