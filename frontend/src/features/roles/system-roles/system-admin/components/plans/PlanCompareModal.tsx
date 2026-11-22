import React from 'react';
import { PlanComparisonData } from '../../types/system-admin-billing.types';
import { X, Scale, Check, AlertCircle } from 'lucide-react';

interface PlanCompareModalProps {
  comparison: PlanComparisonData | null;
  onClose: () => void;
}

export const PlanCompareModal: React.FC<PlanCompareModalProps> = ({ comparison, onClose }) => {
  if (!comparison) return null;

  const planA = comparison.planA;
  const planB = comparison.planB;
  const items = comparison.comparisonItems || comparison.comparisonMatrix || [];

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-xl w-full max-w-4xl max-h-[85vh] flex flex-col overflow-hidden border border-slate-200">
        <div className="p-4 px-6 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Scale className="w-5 h-5 text-blue-600" />
            <div>
              <h2 className="text-sm font-bold text-slate-900">Side-by-Side Plan Comparison</h2>
              <p className="text-xs text-slate-500">Feature entitlement and quota diff analysis</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1 rounded-lg text-slate-400 hover:text-slate-600 hover:bg-slate-100 cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>
        <div className="p-6 overflow-y-auto space-y-4">
          <div className="grid grid-cols-2 gap-4 pb-4 border-b border-slate-100">
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
              <span className="text-[10px] font-bold text-slate-500 uppercase">{planA?.audience || 'TIER'}</span>
              <h3 className="text-base font-bold text-slate-900 mt-1">{planA?.name || 'Plan A'}</h3>
              <p className="text-lg font-extrabold text-blue-600 mt-2">₹{(planA?.price ?? 0).toLocaleString()}</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
              <span className="text-[10px] font-bold text-slate-500 uppercase">{planB?.audience || 'TIER'}</span>
              <h3 className="text-base font-bold text-slate-900 mt-1">{planB?.name || 'Plan B'}</h3>
              <p className="text-lg font-extrabold text-blue-600 mt-2">₹{(planB?.price ?? 0).toLocaleString()}</p>
            </div>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2.5 px-3">Feature Name</th>
                  <th className="py-2.5 px-3">Category</th>
                  <th className="py-2.5 px-3">{planA?.name || 'Plan A'}</th>
                  <th className="py-2.5 px-3">{planB?.name || 'Plan B'}</th>
                  <th className="py-2.5 px-3 text-right">Difference</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-8 text-center text-slate-400">
                      No entitlement differences found between these plans.
                    </td>
                  </tr>
                ) : (
                  items.map((item: any, idx) => {
                    const featName = item.displayName || item.featureName || item.featureKey;
                    const valA = item.planAUnlimited ? 'Unlimited' : item.planALimit != null ? item.planALimit : item.planAEnabled ? 'Yes' : (item.planAValue ?? 'No');
                    const valB = item.planBUnlimited ? 'Unlimited' : item.planBLimit != null ? item.planBLimit : item.planBEnabled ? 'Yes' : (item.planBValue ?? 'No');
                    const isIdentical = item.isIdentical ?? (item.differenceType === 'IDENTICAL');

                    return (
                      <tr key={idx} className="hover:bg-slate-50/60">
                        <td className="py-2.5 px-3 font-semibold text-slate-800">{featName}</td>
                        <td className="py-2.5 px-3 text-slate-500">{String(item.category || 'General')}</td>
                        <td className="py-2.5 px-3 font-mono">{String(valA)}</td>
                        <td className="py-2.5 px-3 font-mono">{String(valB)}</td>
                        <td className="py-2.5 px-3 text-right">
                          {isIdentical ? (
                            <span className="inline-flex items-center gap-1 text-[10px] text-slate-500"><Check className="w-3 h-3 text-slate-400" /> Identical</span>
                          ) : (
                            <span className="inline-flex items-center gap-1 text-[10px] font-bold text-amber-700 bg-amber-50 px-2 py-0.5 rounded-full"><AlertCircle className="w-3 h-3 text-amber-500" /> Diff</span>
                          )}
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};
