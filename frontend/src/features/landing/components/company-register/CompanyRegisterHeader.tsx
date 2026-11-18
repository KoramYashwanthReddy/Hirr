import React from 'react';
import { Link } from 'react-router-dom';
import { Building2, ArrowRight } from 'lucide-react';

export const CompanyRegisterHeader: React.FC = () => {
  return (
    <header className="w-full border-b border-slate-100 bg-white/80 backdrop-blur-xs sticky top-0 z-40">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-8">
        <div className="flex items-center gap-3">
          <Link
            to="/"
            className="group inline-flex items-baseline font-display text-2xl font-extrabold tracking-[-0.03em] text-slate-900 no-underline transition-transform duration-200 hover:scale-[1.02]"
            aria-label="Hirr home"
          >
            <span>Hirr</span>
            <span className="text-blue-600 transition-transform duration-200 group-hover:scale-125">
              .
            </span>
          </Link>
          <span className="text-slate-300 font-light select-none" aria-hidden="true">
            /
          </span>
          <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border border-blue-200/80 bg-blue-50/60 text-[11px] font-semibold tracking-wider text-blue-700 uppercase shadow-2xs">
            <Building2 className="w-3.5 h-3.5 text-blue-600 shrink-0" />
            <span>Organization Onboarding</span>
          </div>
        </div>

        <div className="flex items-center gap-1 text-xs sm:text-sm text-slate-500">
          <span className="hidden sm:inline">Already have a workspace?</span>
          <Link
            to="/login"
            className="inline-flex items-center gap-1 font-semibold text-slate-900 hover:text-blue-600 hover:underline transition-colors no-underline ml-1"
          >
            <span>Sign In</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>
      </div>
    </header>
  );
};
