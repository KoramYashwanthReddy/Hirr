import React from 'react';
import { CheckCircle2 } from 'lucide-react';
import {
  RESUME_OPTIMIZATION_CONTENT,
  SCREENING_MATRIX_ITEMS,
} from '../data/sections.data';
import { FeatureSplitLayout } from '../components/FeatureSplitLayout';
import { StatusBadge } from '../components/StatusBadge';
import { landingStyles } from '../styles/landing.styles';

export const ResumeOptimizationSection: React.FC = () => {
  return (
    <FeatureSplitLayout
      content={RESUME_OPTIMIZATION_CONTENT}
      surfaceVariant="alt"
    >
      <div className={landingStyles.cardSurface}>
        <div className="mb-5 flex items-start justify-between gap-3 border-b border-border-default pb-4">
          <div>
            <div className="mb-1 font-mono text-[0.65rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
              READINESS ENGINE
            </div>
            <h3 className="m-0 font-display text-[1.05rem] font-bold tracking-[-0.025em] text-ink-primary">
              3-Point Screening Verification Matrix
            </h3>
          </div>

          <StatusBadge tone="success">
            <CheckCircle2 size={12} />
            Verified ATS-Ready
          </StatusBadge>
        </div>

        <div className="flex flex-col gap-3.5">
          {SCREENING_MATRIX_ITEMS.map((item) => {
            const textToneClass =
              item.badgeTone === 'success'
                ? 'text-status-success-fg'
                : item.badgeTone === 'accent'
                ? 'text-tier-pro'
                : 'text-ink-primary';

            const barToneClass =
              item.badgeTone === 'success'
                ? 'bg-status-success-fg w-full'
                : item.badgeTone === 'accent'
                ? 'bg-tier-pro w-[94%]'
                : 'bg-brand-primary w-[88%]';

            return (
              <div key={item.index} className={landingStyles.cardBandSubtle}>
                <div className="mb-1.5 flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span
                      className={`inline-flex h-5 w-5 items-center justify-center rounded border border-border-default bg-surface font-mono text-[0.7rem] font-bold ${textToneClass}`}
                    >
                      {item.index}
                    </span>
                    <span className="text-[0.825rem] font-bold text-ink-primary">
                      {item.title}
                    </span>
                  </div>

                  <span
                    className={`font-mono text-[0.6875rem] font-bold ${textToneClass}`}
                  >
                    {item.badgeText}
                  </span>
                </div>

                <p className="mb-2.5 text-xs leading-normal text-ink-secondary">
                  {item.description}
                </p>

                <div
                  className="h-1.25 w-full overflow-hidden rounded-full bg-border-default"
                  role="progressbar"
                  aria-valuenow={item.progressPercent}
                  aria-valuemin={0}
                  aria-valuemax={100}
                  aria-label={`${item.title} score`}
                >
                  <div
                    className={`h-full rounded-full transition-all duration-700 ease-out ${barToneClass}`}
                  />
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </FeatureSplitLayout>
  );
};
