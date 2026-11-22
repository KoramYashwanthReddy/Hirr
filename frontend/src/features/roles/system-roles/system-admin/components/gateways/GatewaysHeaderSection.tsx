import React from 'react';
import { CreditCard, ShieldCheck } from 'lucide-react';

export const GatewaysHeaderSection: React.FC = () => {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
      <div>
        <div className="flex items-center gap-2">
          <CreditCard className="w-5 h-5 text-blue-600" />
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Payment Gateways & Orchestration</h1>
        </div>
        <p className="text-xs text-slate-500 mt-0.5">
          Configure payment rails, multi-currency settlement providers, webhook delivery endpoints, and default routes.
        </p>
      </div>
      <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200/60 text-xs font-semibold">
        <ShieldCheck className="w-4 h-4" />
        <span>PCI-DSS Level 1 Compliant</span>
      </div>
    </div>
  );
};
