import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Building2, ShieldCheck, Sparkles, PhoneCall } from 'lucide-react';
import { landingStyles } from '../styles/landing.styles';

export const OrganizationCtaSection: React.FC = () => {
  return (
    <section className="bg-canvas py-16 md:py-24">
      <div className={landingStyles.container}>
        <div className="relative overflow-hidden rounded-3xl border border-border-default bg-gradient-to-br from-slate-950 via-slate-900 to-slate-950 p-8 text-center text-white shadow-2xl md:p-14">
          <div className="relative z-10 mx-auto max-w-2xl">
            <span className="mb-4 inline-flex items-center gap-1.5 rounded-full border border-blue-400/30 bg-blue-500/10 px-3 py-1 font-mono text-xs font-semibold text-blue-300">
              <Sparkles size={12} />
              JOIN THE NEW STANDARD IN HIRING
            </span>

            <h2 className="mb-4 font-display text-2xl font-bold tracking-tight text-white md:text-4xl">
              Ready to modernize your organization’s hiring?
            </h2>

            <p className="mb-8 font-sans text-sm leading-relaxed text-slate-300 md:text-base">
              Set up your verified company workspace today. Deploy objective rubric scorecards,
              collaborate across hiring teams, and secure elite talent with zero recruiter chaos.
            </p>

            <div className="flex flex-wrap items-center justify-center gap-3.5">
              <Link
                to="/company-register"
                className="inline-flex items-center gap-2 rounded-xl bg-white px-5 py-3 font-sans text-sm font-bold text-slate-950 shadow-md transition-all hover:bg-slate-100 hover:scale-[1.02] active:scale-[0.98]"
              >
                <Building2 size={16} />
                <span>Register Company Workspace</span>
                <ArrowRight size={15} />
              </Link>

              <Link
                to="/contact"
                className="inline-flex items-center gap-2 rounded-xl border border-white/20 bg-white/5 px-5 py-3 font-sans text-sm font-semibold text-white backdrop-blur-sm transition-all hover:bg-white/10 active:scale-[0.98]"
              >
                <PhoneCall size={15} />
                <span>Contact Enterprise Sales</span>
              </Link>
            </div>

            <div className="mt-8 flex flex-wrap items-center justify-center gap-6 text-xs text-slate-400">
              <div className="flex items-center gap-1.5">
                <ShieldCheck size={14} className="text-emerald-400" />
                <span>2-Minute Fast Onboarding</span>
              </div>
              <div className="flex items-center gap-1.5">
                <ShieldCheck size={14} className="text-emerald-400" />
                <span>No Credit Card Required</span>
              </div>
              <div className="flex items-center gap-1.5">
                <ShieldCheck size={14} className="text-emerald-400" />
                <span>SOC 2 Type II Certified</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
};
