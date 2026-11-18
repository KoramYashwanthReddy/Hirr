import React from 'react';
import { Sparkles } from 'lucide-react';
import {
  INTERVIEW_READINESS_CONTENT,
  INTERVIEW_ROUNDS,
} from '../data/sections.data';
import { FeatureSplitLayout } from '../components/FeatureSplitLayout';
import { StatusBadge } from '../components/StatusBadge';
import { landingStyles } from '../styles/landing.styles';

export const InterviewReadinessSection: React.FC = () => {
  return (
    <FeatureSplitLayout
      content={INTERVIEW_READINESS_CONTENT}
      surfaceVariant="canvas"
    >
      <div className={landingStyles.cardSurface}>
        <div className="mb-5 flex items-start justify-between gap-3 border-b border-border-default pb-4">
          <div>
            <div className="mb-1 font-mono text-[0.65rem] font-bold tracking-[0.08em] text-tier-pro uppercase">
              PREP WORKSPACE
            </div>
            <h3 className="m-0 font-display text-[1.05rem] font-bold tracking-[-0.025em] text-ink-primary">
              3-Stage Engineering Interview Blueprint
            </h3>
          </div>

          <StatusBadge tone="neutral">Senior Backend Engineer</StatusBadge>
        </div>

        <div className="flex flex-col gap-3">
          {INTERVIEW_ROUNDS.map((round) => {
            const badgeClass =
              round.badgeTone === 'success'
                ? 'text-status-success-fg'
                : round.badgeTone === 'accent'
                ? 'text-tier-pro'
                : 'text-ink-muted';

            return (
              <div
                key={round.code}
                className={`rounded-xl bg-surface px-4 py-3.5 transition-all duration-200 hover:-translate-y-0.5 ${
                  round.highlighted
                    ? 'border-[1.5px] border-tier-pro shadow-[0_8px_20px_-6px_rgba(37,99,235,0.14)]'
                    : 'border border-border-default hover:border-border-hover hover:shadow-xs'
                }`}
              >
                <div className="mb-1.5 flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-1.5">
                    <span
                      className={`font-mono text-xs font-bold ${
                        round.highlighted ? 'text-tier-pro' : 'text-ink-muted'
                      }`}
                    >
                      {round.code}
                    </span>
                    <span className="text-[0.825rem] font-bold text-ink-primary">
                      {round.title}
                    </span>
                  </div>

                  <span
                    className={`font-mono text-[0.6875rem] font-bold ${badgeClass}`}
                  >
                    {round.badgeText}
                  </span>
                </div>

                <p className="m-0 text-xs leading-normal text-ink-secondary">
                  {round.description}
                </p>

                {round.tags && round.tags.length > 0 && (
                  <div className="mt-2.5 flex flex-wrap gap-1.5">
                    {round.tags.map((tag) => (
                      <span
                        key={tag}
                        className="rounded border border-border-default bg-band px-2 py-0.5 text-[0.6875rem] font-medium text-ink-secondary transition-colors duration-150 hover:border-tier-pro-border hover:text-tier-pro"
                      >
                        {tag}
                      </span>
                    ))}
                  </div>
                )}

                {round.rubricTitle && round.rubricDescription && (
                  <div className="mt-2.5 rounded-lg border border-tier-pro-border bg-tier-pro-bg px-3 py-2.5">
                    <div className="mb-0.5 flex items-center gap-1.5 text-[0.72rem] font-bold text-tier-pro">
                      <Sparkles size={12} />
                      <span>{round.rubricTitle}</span>
                    </div>
                    <div className="text-[0.72rem] leading-[1.45] text-ink-secondary">
                      {round.rubricDescription}
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </FeatureSplitLayout>
  );
};
