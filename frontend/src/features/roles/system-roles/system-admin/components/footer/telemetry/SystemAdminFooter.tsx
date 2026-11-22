import React from 'react';
import { ShieldCheck, Users, Building2, Lock } from 'lucide-react';

export const SystemAdminFooter: React.FC = () => {
  return (
    <footer className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs mt-8" aria-label="System Status Footer">
      <div className="flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-700 font-medium">
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-1.5 font-bold text-slate-900">
            <Users className="w-4 h-4 text-sky-600" />
            <span>Platform Directory: Synchronized</span>
          </div>
          <span className="text-slate-300 hidden sm:inline">&bull;</span>
          <div className="flex items-center gap-1.5">
            <Building2 className="w-4 h-4 text-indigo-600" />
            <span>Multi-Tenant Boundaries: Enforced</span>
          </div>
          <span className="text-slate-300 hidden sm:inline">&bull;</span>
          <div className="flex items-center gap-1.5">
            <Lock className="w-4 h-4 text-emerald-600" />
            <span>Security &amp; Audit Trail: Active</span>
          </div>
        </div>

        <div className="flex items-center gap-1.5 text-emerald-800 font-bold bg-emerald-50 px-3 py-1 rounded-full border border-emerald-200">
          <ShieldCheck className="w-4 h-4 text-emerald-700" />
          <span>Role-Based Access Control: Compliant</span>
        </div>
      </div>
    </footer>
  );
};
