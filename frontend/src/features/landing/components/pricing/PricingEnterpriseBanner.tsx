import React from 'react';
import { Link } from 'react-router-dom';
import { Building2, ArrowRight, ShieldCheck } from 'lucide-react';

export const PricingEnterpriseBanner: React.FC = () => {
  return (
    <div className="max-w-6xl mx-auto p-8 sm:p-10 rounded-2xl bg-gradient-to-r from-slate-900 via-slate-800 to-blue-950 text-white shadow-xl flex flex-col md:flex-row items-center justify-between gap-8">
      <div className="max-w-2xl">
        <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-blue-500/20 border border-blue-400/30 text-[10px] font-bold uppercase tracking-wider text-blue-300 mb-3">
          <Building2 size={13} />
          <span>Enterprise Workspace Onboarding</span>
        </div>
        <h3 className="text-2xl sm:text-3xl font-bold font-display tracking-tight text-white mb-2.5">
          Need custom team seats, dedicated SLA, or private VPC hosting?
        </h3>
        <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
          HirrApp provides enterprise organization onboarding with company domain verification, team seats, multi-user recruitment pipelines, and formal GST B2B billing agreements.
        </p>
        <div className="mt-4 flex flex-wrap items-center gap-4 text-xs text-slate-400">
          <div className="flex items-center gap-1.5">
            <ShieldCheck size={14} className="text-emerald-400" />
            <span>SOC 2 Type II Certified</span>
          </div>
          <div className="flex items-center gap-1.5">
            <ShieldCheck size={14} className="text-emerald-400" />
            <span>DPDP Act 2023 Compliant</span>
          </div>
          <div className="flex items-center gap-1.5">
            <ShieldCheck size={14} className="text-emerald-400" />
            <span>18% GST with Input Tax Credit</span>
          </div>
        </div>
      </div>

      <div className="flex flex-col sm:flex-row items-center gap-3 shrink-0 w-full md:w-auto">
        <Link
          to="/company-register"
          className="w-full sm:w-auto flex items-center justify-center gap-2 py-3.5 px-6 rounded-xl text-xs sm:text-sm font-semibold bg-white text-slate-900 hover:bg-slate-100 transition-all shadow-md active:scale-[0.99] no-underline group"
        >
          <span>Register Company Workspace</span>
          <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" />
        </Link>
        <Link
          to="/contact"
          className="w-full sm:w-auto flex items-center justify-center gap-2 py-3.5 px-5 rounded-xl text-xs sm:text-sm font-semibold bg-slate-800/80 hover:bg-slate-700/80 text-white border border-slate-700 transition-all no-underline"
        >
          <span>Talk to Sales</span>
        </Link>
      </div>
    </div>
  );
};
