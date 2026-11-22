import React from 'react';
import { CatalogFeatureItem } from '../../types/system-admin-billing.types';
import { Layers, Sparkles, Filter } from 'lucide-react';

interface PlanCatalogMatrixProps {
  features: CatalogFeatureItem[];
  allFeatures: CatalogFeatureItem[];
  categoryFilter: string;
  onCategoryChange: (cat: string) => void;
}

export const PlanCatalogMatrix: React.FC<PlanCatalogMatrixProps> = ({
  features,
  allFeatures,
  categoryFilter,
  onCategoryChange,
}) => {
  const categories = Array.from(new Set(allFeatures.map((f) => f.category))).filter(Boolean);

  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <Layers className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Platform Feature Entitlement Catalog</h3>
            <p className="text-xs text-slate-500">Global registry of capabilities configurable across plans</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Filter className="w-4 h-4 text-slate-400" />
          <select
            value={categoryFilter}
            onChange={(e) => onCategoryChange(e.target.value)}
            className="px-3 py-1.5 rounded-xl border border-slate-200 text-xs bg-white text-slate-700"
          >
            <option value="">All Categories ({allFeatures.length})</option>
            {categories.map((c) => (
              <option key={c} value={c}>
                {c.replace(/_/g, ' ')}
              </option>
            ))}
          </select>
        </div>
      </div>

      {features.length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <Sparkles className="w-8 h-8 text-slate-300 mx-auto mb-2" />
          No feature catalog entries found for this filter.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
          {features.map((f) => (
            <div key={f.key} className="p-4 rounded-xl bg-slate-50 border border-slate-200/70 hover:border-slate-300 transition-colors space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold font-mono text-slate-500 uppercase">{f.category}</span>
                <span className="px-2 py-0.5 rounded-full text-[9px] font-bold bg-blue-50 text-blue-700 border border-blue-200/60">
                  {f.entitlementType}
                </span>
              </div>
              <h4 className="text-xs font-bold text-slate-900">{f.displayName || f.key}</h4>
              <p className="text-[11px] text-slate-500 line-clamp-2">{f.description || 'No description provided.'}</p>
              <div className="pt-2 border-t border-slate-200/60 text-[10px] text-slate-400 font-mono">
                Key: {f.key}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
