import React from 'react';
import { GitFork, Link2 } from 'lucide-react';
import { FeatureDependencyItem } from '../../../types/system-admin-features.types';

export const FeatureDependenciesTable: React.FC<{ dependencies: FeatureDependencyItem[]; loading: boolean }> = ({
  dependencies,
  loading,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex items-center justify-between">
        <div>
          <h3 className="font-bold text-sm text-slate-800">Prerequisite Dependency Graph</h3>
          <p className="text-xs text-slate-500 mt-0.5">Dependent flags evaluate to disabled unless required prerequisite flags are enabled</p>
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading flag dependency graph...</span>
        </div>
      ) : dependencies.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <GitFork className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No flag dependencies configured.</p>
          <p className="text-slate-400 mt-1">All flags currently evaluate independently without upstream blockers.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Dependent Target Flag</th>
                <th className="py-3 px-4 text-center">Relationship</th>
                <th className="py-3 px-4">Required Upstream Flag</th>
                <th className="py-3 px-4">Enforcement Status</th>
                <th className="py-3 px-4">Description</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {dependencies.map((d) => (
                <tr key={d.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">{d.dependentFlagKey}</td>
                  <td className="py-3.5 px-4 text-center">
                    <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-blue-600 bg-blue-50 px-2 py-0.5 rounded-full border border-blue-200">
                      <Link2 className="w-3 h-3" /> REQUIRES
                    </span>
                  </td>
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">{d.requiredFlagKey}</td>
                  <td className="py-3.5 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                      {d.status}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-slate-500">{d.description || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
