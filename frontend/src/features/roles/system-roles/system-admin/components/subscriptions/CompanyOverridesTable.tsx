import React from 'react';
import { CompanyOverrideItem } from '../../types/system-admin-billing.types';
import { Building2, ShieldCheck, Trash2, Plus } from 'lucide-react';

interface CompanyOverridesTableProps {
  overrides: CompanyOverrideItem[];
  onRemove: (id: number) => void;
  onOpenAddModal: () => void;
}

export const CompanyOverridesTable: React.FC<CompanyOverridesTableProps> = ({
  overrides,
  onRemove,
  onOpenAddModal,
}) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <Building2 className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Active Tenant Plan Overrides</h3>
            <p className="text-xs text-slate-500">Custom feature grants, exemptions, and tenant-specific quotas</p>
          </div>
        </div>
        <button
          type="button"
          onClick={onOpenAddModal}
          className="px-3.5 py-2 rounded-xl bg-blue-600 text-white font-bold text-xs hover:bg-blue-700 transition-colors flex items-center gap-1.5 cursor-pointer shadow-xs"
        >
          <Plus className="w-4 h-4" /> Add Tenant Override
        </button>
      </div>

      {overrides.length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <ShieldCheck className="w-8 h-8 text-slate-300 mx-auto mb-2" />
          No tenant feature overrides recorded. All companies adhere strictly to standard plan definitions.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Company</th>
                <th className="py-2.5 px-3">Feature</th>
                <th className="py-2.5 px-3">Type</th>
                <th className="py-2.5 px-3">Value</th>
                <th className="py-2.5 px-3">Created By</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {overrides.map((o) => (
                <tr key={o.id} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-bold text-slate-800">{o.companyName}</td>
                  <td className="py-3 px-3 font-semibold text-slate-700">{o.featureName || o.featureKey}</td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700">
                      {o.overrideType}
                    </span>
                  </td>
                  <td className="py-3 px-3 font-mono text-slate-600">{String(o.overrideValue ?? 'Active')}</td>
                  <td className="py-3 px-3 text-slate-500">{o.createdBy}</td>
                  <td className="py-3 px-3 text-right">
                    <button
                      type="button"
                      onClick={() => onRemove(o.id)}
                      className="p-1.5 text-rose-600 hover:bg-rose-50 rounded-lg cursor-pointer transition-colors"
                      title="Revoke Override"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
