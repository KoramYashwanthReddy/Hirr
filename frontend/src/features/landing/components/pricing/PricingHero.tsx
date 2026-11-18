import React from 'react';
import { ShieldCheck, Sparkles, Building2, User } from 'lucide-react';

interface PricingHeroProps {
  audience: 'CANDIDATE' | 'ORGANIZATION';
  setAudience: (val: 'CANDIDATE' | 'ORGANIZATION') => void;
  annualBilling: boolean;
  setAnnualBilling: (val: boolean) => void;
}

export const PricingHero: React.FC<PricingHeroProps> = ({
  audience,
  setAudience,
  annualBilling,
  setAnnualBilling,
}) => {
  return (
    <div className="text-center max-w-3xl mx-auto mb-12 sm:mb-16">
      {/* India Compliance Eyebrow */}
      <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full border border-blue-200 bg-blue-50/70 text-[11px] sm:text-xs font-semibold text-blue-700 tracking-wide mb-4 shadow-2xs uppercase">
        <ShieldCheck size={14} className="text-blue-600 shrink-0" />
        <span>Govt. of India GST (SAC 998314) &amp; RBI E-Mandate Compliant</span>
      </div>

      <h1 className="text-3xl sm:text-4xl md:text-5xl font-extrabold font-display tracking-tight text-slate-900 leading-[1.15]">
        Enterprise hiring intelligence,{' '}
        <span className="text-blue-600">scaled for every ambition.</span>
      </h1>

      <p className="mt-4 text-base sm:text-lg text-slate-600 leading-relaxed max-w-2xl mx-auto">
        Predictable plans in Indian Rupees (₹). From active job seekers to multi-seat enterprise hiring pipelines with automated GST B2B tax invoicing.
      </p>

      {/* Audience Segment Switcher (Google & ChatGPT Enterprise style) */}
      <div className="mt-8 flex justify-center">
        <div className="inline-flex items-center p-1 rounded-xl bg-slate-100 border border-slate-200 text-xs font-semibold shadow-2xs">
          <button
            type="button"
            onClick={() => setAudience('CANDIDATE')}
            className={`flex items-center gap-1.5 px-4 py-2 rounded-lg transition-all cursor-pointer ${
              audience === 'CANDIDATE'
                ? 'bg-white text-slate-900 shadow-xs'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <User size={14} />
            <span>For Candidates</span>
          </button>

          <button
            type="button"
            onClick={() => setAudience('ORGANIZATION')}
            className={`flex items-center gap-1.5 px-4 py-2 rounded-lg transition-all cursor-pointer ${
              audience === 'ORGANIZATION'
                ? 'bg-slate-900 text-white shadow-xs'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Building2 size={14} />
            <span>For Companies &amp; ATS</span>
          </button>
        </div>
      </div>

      {/* Billing Cadence Toggle */}
      <div className="mt-6 flex items-center justify-center gap-3 text-xs sm:text-sm">
        <span className={!annualBilling ? 'font-bold text-slate-900' : 'text-slate-500'}>
          Monthly Billing
        </span>

        <button
          type="button"
          role="switch"
          aria-checked={annualBilling}
          onClick={() => setAnnualBilling(!annualBilling)}
          aria-label="Toggle annual billing discount"
          className={`w-12 h-6 rounded-full transition-colors relative cursor-pointer p-0.5 focus:outline-none focus:ring-2 focus:ring-blue-600/30 ${
            annualBilling ? 'bg-blue-600' : 'bg-slate-300'
          }`}
        >
          <div
            className={`w-5 h-5 rounded-full bg-white transition-transform duration-200 shadow-2xs ${
              annualBilling ? 'translate-x-6' : 'translate-x-0'
            }`}
          />
        </button>

        <span className={`flex items-center gap-1.5 ${annualBilling ? 'font-bold text-slate-900' : 'text-slate-500'}`}>
          <span>Annual Billing</span>
          <span className="inline-flex items-center gap-0.5 px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 uppercase tracking-wide">
            <Sparkles size={10} /> Save 20%
          </span>
        </span>
      </div>
    </div>
  );
};
