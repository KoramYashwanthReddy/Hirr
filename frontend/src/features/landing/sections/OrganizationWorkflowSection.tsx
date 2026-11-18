import React from 'react';
import { Check, X, Shield, Users, Layers, Award } from 'lucide-react';
import { SectionHeader } from '../components/SectionHeader';
import {
  ORGANIZATION_ONBOARDING_STEPS,
  COMPARISON_ROWS,
} from '../data/organization.data';
import { landingStyles } from '../styles/landing.styles';

export const OrganizationWorkflowSection: React.FC = () => {
  return (
    <section id="how-it-works" className="border-b border-border-default bg-band py-16 md:py-24">
      <div className={landingStyles.container}>
        <SectionHeader
          eyebrow="EFFORTLESS ONBOARDING &amp; SETUP"
          title="How to get your organization started in minutes"
          subtitle="Launch your verified company workspace and onboard your entire hiring panel with zero IT friction."
        />

        {/* 4 Step Cards */}
        <div className="mt-12 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
          {ORGANIZATION_ONBOARDING_STEPS.map((stepItem) => (
            <div
              key={stepItem.step}
              className="flex flex-col justify-between rounded-2xl border border-border-default bg-surface p-6 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:border-tier-pro-border"
            >
              <div>
                <span className="inline-block rounded-full bg-tier-pro-bg px-3 py-1 font-mono text-[0.7rem] font-bold tracking-wider text-tier-pro uppercase">
                  {stepItem.step}
                </span>

                <h3 className="mt-3.5 mb-2 font-display text-lg font-bold text-ink-primary">
                  {stepItem.title}
                </h3>

                <p className="mb-4 font-sans text-xs leading-relaxed text-ink-secondary">
                  {stepItem.description}
                </p>
              </div>

              <div className="border-t border-border-subtle pt-3">
                <div className="mb-2 text-[0.65rem] font-bold tracking-wider text-ink-muted uppercase">
                  Included Milestone
                </div>
                <ul className="m-0 flex list-none flex-col gap-1.5 p-0">
                  {stepItem.deliverables.map((d) => (
                    <li
                      key={d}
                      className="flex items-center gap-2 text-xs font-medium text-ink-primary"
                    >
                      <Check size={13} className="shrink-0 text-status-success-fg" />
                      <span>{d}</span>
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          ))}
        </div>

        {/* Comparison: Legacy ATS vs Hirr Platform */}
        <div className="mt-16 rounded-2xl border border-border-default bg-surface p-7 md:p-9">
          <div className="mb-6 flex flex-wrap items-center justify-between gap-4 border-b border-border-default pb-5">
            <div>
              <div className="mb-1 font-mono text-[0.6875rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
                THE HIRR ADVANTAGE
              </div>
              <h3 className="m-0 font-display text-xl font-bold tracking-[-0.02em] text-ink-primary">
                Why Top Companies Migrate to Hirr from Legacy ATS Software
              </h3>
            </div>
            <div className="rounded-full bg-tier-pro-bg px-3.5 py-1 text-xs font-semibold text-tier-pro">
              Modern Talent Infrastructure
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full min-w-[560px] text-left text-xs md:text-sm">
              <thead>
                <tr className="border-b border-border-default font-mono text-[0.7rem] font-bold text-ink-muted uppercase">
                  <th className="py-3 pr-4">Capability</th>
                  <th className="py-3 px-4 text-status-error-fg">Legacy ATS Software</th>
                  <th className="py-3 pl-4 text-tier-pro">Hirr Enterprise Workspace</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {COMPARISON_ROWS.map((row) => (
                  <tr key={row.feature} className="transition-colors hover:bg-subtle/50">
                    <td className="py-3.5 pr-4 font-semibold text-ink-primary">
                      {row.feature}
                    </td>
                    <td className="py-3.5 px-4 text-ink-muted">
                      <div className="flex items-center gap-2">
                        <X size={15} className="shrink-0 text-status-error-fg" />
                        <span>{row.legacyAts}</span>
                      </div>
                    </td>
                    <td className="py-3.5 pl-4 font-medium text-ink-primary">
                      <div className="flex items-center gap-2">
                        <Check size={15} className="shrink-0 text-status-success-fg" />
                        <span>{row.hirrPlatform}</span>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </section>
  );
};
