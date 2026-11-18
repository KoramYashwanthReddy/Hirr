import React from 'react';
import { CheckCircle2 } from 'lucide-react';
import { TRANSPARENCY_PILLARS } from '../data/hero.data';
import { StatusBadge } from './StatusBadge';

export const TransparencyPillarsCard: React.FC = () => {
  return (
    <div
      className="hirr-animate-scale-in hirr-delay-400 rounded-2xl border border-border-default bg-surface p-7 transition-shadow duration-300 hover:shadow-[0_14px_34px_-10px_rgba(9,9,11,0.06)]"
      aria-label="Four Transparent Pillars of Every Hiring Process"
    >
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-border-default pb-5">
        <div>
          <div className="mb-1.5 font-mono text-[0.6875rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
            THE CANDIDATE PROMISE
          </div>
          <h2 className="m-0 font-display text-xl font-bold tracking-[-0.025em] text-ink-primary">
            Four Transparent Pillars of Every Hiring Process
          </h2>
        </div>

        <StatusBadge tone="success" withDot>
          LIVE CANDIDATE WORKSPACE PREVIEW
        </StatusBadge>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {TRANSPARENCY_PILLARS.map((pillar) => (
          <article
            key={pillar.number}
            className="group flex flex-col justify-between rounded-xl border border-border-default bg-band p-5 transition-all duration-300 ease-out hover:-translate-y-1 hover:border-tier-pro-border hover:bg-surface hover:shadow-[0_10px_24px_-8px_rgba(37,99,235,0.1)]"
          >
            <div>
              <div className="mb-4 flex items-center justify-between">
                <span className="inline-flex h-6.5 w-6.5 items-center justify-center rounded-md bg-brand-primary font-mono text-xs font-bold text-brand-primary-fg transition-colors duration-200 group-hover:bg-tier-pro">
                  {pillar.number}
                </span>
                <span className="font-mono text-[0.65rem] font-bold tracking-[0.06em] text-tier-pro">
                  {pillar.category}
                </span>
              </div>

              <h3 className="mb-2 font-display text-[0.95rem] font-bold tracking-[-0.025em] text-ink-primary">
                {pillar.title}
              </h3>

              <p className="mb-4.5 text-[0.8125rem] leading-[1.55] text-ink-secondary">
                {pillar.description}
              </p>
            </div>

            <div className="flex items-center gap-1.5 border-t border-border-default pt-3 text-[0.72rem] font-medium text-ink-muted transition-colors duration-200 group-hover:text-ink-secondary">
              <CheckCircle2
                size={13}
                className="shrink-0 text-ink-muted transition-colors duration-200 group-hover:text-tier-pro"
              />
              <span>{pillar.footerMetric}</span>
            </div>
          </article>
        ))}
      </div>
    </div>
  );
};
