import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Building2, CheckCircle2, ShieldCheck, Sparkles } from 'lucide-react';
import {
  ORGANIZATION_HERO_STATS,
  ORGANIZATION_KEY_PILLARS,
} from '../data/organization.data';
import { StatMetricCard } from '../components/StatMetricCard';
import { StatusBadge } from '../components/StatusBadge';
import { landingStyles } from '../styles/landing.styles';

export const OrganizationHeroSection: React.FC = () => {
  return (
    <section
      id="organization-hero"
      className="border-b border-border-default bg-band pt-14 pb-16 md:pt-16 md:pb-20"
    >
      <div className={landingStyles.container}>
        <div className="mx-auto mb-10 max-w-3xl text-center">
          <div className="hirr-animate-fade-up mb-4.5">
            <StatusBadge tone="accent" withDot>
              ENTERPRISE RECRUITMENT &amp; HIRING WORKSPACE
            </StatusBadge>
          </div>

          <h1 className="hirr-animate-fade-up hirr-delay-100 mx-auto mb-4 max-w-[760px] font-display text-[clamp(2.15rem,3.8vw,3.15rem)] leading-[1.08] font-bold tracking-[-0.025em] text-ink-primary">
            Empower Your Organization’s Hiring &amp; Talent Intelligence
          </h1>

          <p className="hirr-animate-fade-up hirr-delay-200 mx-auto mb-6.5 max-w-[620px] font-sans text-[0.98rem] leading-relaxed text-ink-secondary">
            Eliminate chaotic spreadsheets, biased evaluations, and resume black holes.
            Hirr gives companies, hiring managers, and interviewers a unified, SOC 2-compliant
            workspace to discover, evaluate, and hire elite talent faster.
          </p>

          <div className="hirr-animate-fade-up hirr-delay-300 flex flex-wrap items-center justify-center gap-3">
            <Link
              to="/company-register"
              className={landingStyles.btnPrimaryObsidian}
            >
              <Building2 size={16} />
              <span>Register Organization Workspace</span>
              <ArrowRight
                size={15}
                className="transition-transform duration-200 group-hover:translate-x-1"
              />
            </Link>

            <a href="#how-it-works" className={landingStyles.btnOutlineSurface}>
              See How It Helps
            </a>
          </div>
        </div>

        {/* 4 Metric Stat Cards */}
        <div
          className="hirr-animate-fade-up hirr-delay-300 mb-8 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4"
          role="list"
          aria-label="Enterprise organization metrics"
        >
          {ORGANIZATION_HERO_STATS.map((stat) => (
            <StatMetricCard
              key={stat.label}
              stat={{
                value: stat.value,
                label: stat.label,
                subtext: stat.subtext,
                accentSubtext: stat.accent,
              }}
            />
          ))}
        </div>

        {/* 4 Foundation Pillars Card */}
        <div className="hirr-animate-scale-in hirr-delay-400 rounded-2xl border border-border-default bg-surface p-7 transition-shadow duration-300 hover:shadow-[0_14px_34px_-10px_rgba(9,9,11,0.06)]">
          <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-border-default pb-5">
            <div>
              <div className="mb-1.5 font-mono text-[0.6875rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
                THE EMPLOYER PROMISE
              </div>
              <h2 className="m-0 font-display text-xl font-bold tracking-[-0.025em] text-ink-primary">
                Four Pillars of High-Velocity Organizational Hiring
              </h2>
            </div>
            <StatusBadge tone="success" withDot>
              LIVE ENTERPRISE WORKSPACE
            </StatusBadge>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {ORGANIZATION_KEY_PILLARS.map((pillar) => (
              <article
                key={pillar.title}
                className="group flex flex-col justify-between rounded-xl border border-border-default bg-band p-5 transition-all duration-300 ease-out hover:-translate-y-1 hover:border-tier-pro-border hover:bg-surface hover:shadow-[0_10px_24px_-8px_rgba(37,99,235,0.1)]"
              >
                <div>
                  <div className="mb-3 flex items-center justify-between">
                    <span className="font-mono text-xs font-bold text-tier-pro">
                      {pillar.number}
                    </span>
                    <span className="rounded bg-subtle px-2 py-0.5 font-mono text-[0.65rem] font-bold text-ink-muted">
                      {pillar.category}
                    </span>
                  </div>
                  <h3 className="mb-2 font-display text-[0.95rem] font-bold tracking-[-0.015em] text-ink-primary transition-colors group-hover:text-tier-pro">
                    {pillar.title}
                  </h3>
                  <p className="font-sans text-xs leading-relaxed text-ink-secondary">
                    {pillar.description}
                  </p>
                </div>
                <div className="mt-4 border-t border-border-subtle pt-3 font-mono text-[0.7rem] font-bold text-tier-pro">
                  {pillar.metric}
                </div>
              </article>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
};
