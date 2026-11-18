import React from 'react';
import {
  ACCOUNTABILITY_STAGES,
  APPLICATION_TRACKER_CONTENT,
} from '../data/sections.data';
import { FeatureSplitLayout } from '../components/FeatureSplitLayout';
import { StatusBadge } from '../components/StatusBadge';
import { landingStyles } from '../styles/landing.styles';

export const ApplicationTrackerSection: React.FC = () => {
  return (
    <FeatureSplitLayout
      content={APPLICATION_TRACKER_CONTENT}
      surfaceVariant="canvas"
    >
      <div className={landingStyles.cardSurface}>
        <div className="mb-5 flex items-start justify-between gap-3 border-b border-border-default pb-4">
          <div>
            <div className="mb-1 font-mono text-[0.65rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
              ACCOUNTABILITY TIMELINE
            </div>
            <h3 className="m-0 font-display text-[1.05rem] font-bold tracking-[-0.025em] text-ink-primary">
              The Candidate Communication Contract
            </h3>
          </div>

          <StatusBadge tone="success">Verified Response SLA</StatusBadge>
        </div>

        <div className="flex flex-col gap-3">
          {ACCOUNTABILITY_STAGES.map((stage) => {
            const dotClass = stage.highlighted
              ? 'bg-status-success-fg animate-pulse'
              : stage.badgeTone === 'neutral'
              ? 'bg-brand-primary'
              : 'bg-tier-pro';

            const badgeClass =
              stage.badgeTone === 'success'
                ? 'text-status-success-fg'
                : stage.badgeTone === 'accent'
                ? 'text-tier-pro'
                : 'text-ink-muted';

            return (
              <div key={stage.step} className="group flex items-start gap-3">
                <div
                  aria-hidden="true"
                  className={`mt-3.5 h-2.5 w-2.5 shrink-0 rounded-full transition-transform duration-200 group-hover:scale-125 ${dotClass}`}
                />
                <div
                  className={`flex-1 rounded-xl border px-3.5 py-3 transition-all duration-200 group-hover:translate-x-1 ${
                    stage.highlighted
                      ? 'border-tier-pro-border bg-tier-pro-bg shadow-xs'
                      : 'border-border-default bg-band group-hover:border-border-hover group-hover:bg-surface'
                  }`}
                >
                  <div className="mb-1 flex flex-wrap items-center justify-between gap-2">
                    <span
                      className={`text-[0.8125rem] font-bold ${
                        stage.highlighted ? 'text-tier-pro' : 'text-ink-primary'
                      }`}
                    >
                      {stage.step} {stage.title}
                    </span>
                    <span
                      className={`font-mono text-[0.6875rem] font-bold ${badgeClass}`}
                    >
                      {stage.badgeText}
                    </span>
                  </div>
                  <p className="m-0 text-xs leading-normal text-ink-secondary">
                    {stage.description}
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </FeatureSplitLayout>
  );
};
