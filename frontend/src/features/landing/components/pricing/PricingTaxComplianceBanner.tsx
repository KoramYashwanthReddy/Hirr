import React from 'react';
import { FileText, ShieldCheck, RefreshCw, Database } from 'lucide-react';
import { INDIA_COMPLIANCE_ITEMS } from '../../data/pricing.data';

export const PricingTaxComplianceBanner: React.FC = () => {
  const icons = [FileText, ShieldCheck, RefreshCw, Database];

  return (
    <div className="max-w-6xl mx-auto mb-16 p-6 sm:p-8 rounded-2xl bg-gradient-to-br from-slate-50 via-white to-blue-50/40 border border-slate-200/90 shadow-xs">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6 pb-6 border-b border-slate-200">
        <div>
          <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-100/80 text-[10px] font-bold text-blue-800 uppercase tracking-wider mb-2">
            Government of India Regulatory Framework
          </div>
          <h2 className="text-xl sm:text-2xl font-bold font-display text-slate-900">
            India SaaS Tax &amp; Payment Compliance Safeguards
          </h2>
        </div>
        <p className="text-xs sm:text-sm text-slate-500 max-w-md leading-relaxed">
          Full adherence to Ministry of Finance, GST Council, RBI, and Digital Personal Data Protection standards.
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {INDIA_COMPLIANCE_ITEMS.map((item, idx) => {
          const Icon = icons[idx] || ShieldCheck;
          return (
            <div
              key={idx}
              className="p-4 rounded-xl bg-white border border-slate-200/80 shadow-2xs flex flex-col justify-between"
            >
              <div>
                <div className="flex items-center justify-between mb-2.5">
                  <div className="w-8 h-8 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center">
                    <Icon size={16} />
                  </div>
                  <span className="text-[9px] font-mono font-bold text-slate-400 bg-slate-100 px-1.5 py-0.5 rounded">
                    {item.badge}
                  </span>
                </div>
                <h3 className="text-sm font-bold text-slate-900 mb-1.5">
                  {item.title}
                </h3>
                <p className="text-xs text-slate-600 leading-relaxed">
                  {item.description}
                </p>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
