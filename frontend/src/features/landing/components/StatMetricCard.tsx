import React from 'react';
import type { HeroStatItem } from '../types/landing.types';

interface StatMetricCardProps {
  stat: HeroStatItem;
}

export const StatMetricCard: React.FC<StatMetricCardProps> = ({ stat }) => {
  return (
    <div
      className="rounded-xl border border-border-default bg-surface px-4 py-5 text-center transition-all duration-300 ease-out hover:-translate-y-1 hover:border-border-hover hover:shadow-[0_10px_24px_-8px_rgba(9,9,11,0.07)]"
      role="listitem"
    >
      <div className="mb-1 font-display text-2xl font-bold tracking-[-0.025em] text-ink-primary">
        {stat.value}
      </div>
      <div className="mb-1 text-[0.65rem] font-bold tracking-[0.06em] text-ink-secondary uppercase">
        {stat.label}
      </div>
      <div
        className={`text-xs font-medium ${
          stat.accentSubtext ? 'text-tier-pro' : 'text-ink-muted'
        }`}
      >
        {stat.subtext}
      </div>
    </div>
  );
};
