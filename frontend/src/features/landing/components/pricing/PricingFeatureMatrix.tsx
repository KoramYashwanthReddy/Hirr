import React from 'react';
import { Check, X } from 'lucide-react';
import { FEATURE_MATRIX } from '../../data/pricing.data';

export const PricingFeatureMatrix: React.FC = () => {
  return (
    <div className="max-w-6xl mx-auto mb-16">
      <div className="text-center mb-8">
        <h2 className="text-2xl sm:text-3xl font-bold font-display text-slate-900 tracking-tight">
          Comprehensive Feature Comparison
        </h2>
        <p className="mt-2 text-xs sm:text-sm text-slate-500">
          Compare plans side-by-side to choose the right level of hiring capability.
        </p>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
        <table className="w-full text-left border-collapse text-xs sm:text-sm">
          <thead>
            <tr className="border-b border-slate-200 bg-slate-50/70">
              <th className="py-4 px-4 sm:px-6 font-bold text-slate-900 w-2/5">
                Feature Capability
              </th>
              <th className="py-4 px-3 sm:px-4 font-bold text-slate-900 text-center w-1/5">
                Free Starter
              </th>
              <th className="py-4 px-3 sm:px-4 font-bold text-blue-700 text-center w-1/5 bg-blue-50/50">
                Pro Candidate
              </th>
              <th className="py-4 px-3 sm:px-4 font-bold text-slate-900 text-center w-1/5">
                Enterprise ATS
              </th>
            </tr>
          </thead>
          <tbody>
            {FEATURE_MATRIX.map((cat, cIdx) => (
              <React.Fragment key={cIdx}>
                <tr className="bg-slate-100/70 border-y border-slate-200">
                  <td colSpan={4} className="py-2.5 px-4 sm:px-6 font-bold text-xs uppercase tracking-wider text-slate-700">
                    {cat.category}
                  </td>
                </tr>
                {cat.rows.map((row, rIdx) => (
                  <tr key={rIdx} className="border-b border-slate-100 hover:bg-slate-50/60 transition-colors">
                    <td className="py-3 px-4 sm:px-6 font-medium text-slate-800">
                      {row.feature}
                    </td>
                    <td className="py-3 px-3 sm:px-4 text-center text-slate-600">
                      {typeof row.free === 'boolean' ? (
                        row.free ? <Check size={16} className="text-emerald-600 mx-auto" /> : <X size={15} className="text-slate-300 mx-auto" />
                      ) : (
                        <span>{row.free}</span>
                      )}
                    </td>
                    <td className="py-3 px-3 sm:px-4 text-center font-medium text-blue-900 bg-blue-50/30">
                      {typeof row.pro === 'boolean' ? (
                        row.pro ? <Check size={16} className="text-blue-600 mx-auto" /> : <X size={15} className="text-slate-300 mx-auto" />
                      ) : (
                        <span>{row.pro}</span>
                      )}
                    </td>
                    <td className="py-3 px-3 sm:px-4 text-center font-medium text-slate-900">
                      {typeof row.enterprise === 'boolean' ? (
                        row.enterprise ? <Check size={16} className="text-emerald-600 mx-auto" /> : <X size={15} className="text-slate-300 mx-auto" />
                      ) : (
                        <span>{row.enterprise}</span>
                      )}
                    </td>
                  </tr>
                ))}
              </React.Fragment>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
