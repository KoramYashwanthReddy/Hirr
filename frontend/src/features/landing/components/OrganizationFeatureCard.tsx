import React from 'react';
import { Check, Sparkles } from 'lucide-react';
import type { OrganizationFeatureItem } from '../data/organization.data';

interface OrganizationFeatureCardProps {
  feature: OrganizationFeatureItem;
}

export const OrganizationFeatureCard: React.FC<OrganizationFeatureCardProps> = ({
  feature,
}) => {
  return (
    <article className="group flex flex-col justify-between rounded-2xl border border-border-default bg-surface p-7 transition-all duration-300 ease-out hover:-translate-y-1.5 hover:border-tier-pro-border hover:shadow-[0_16px_36px_-12px_rgba(37,99,235,0.08)]">
      <div>
        <div className="mb-4 flex items-center justify-between gap-3">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-tier-pro-border bg-tier-pro-bg px-2.5 py-0.5 font-mono text-[0.6875rem] font-bold tracking-[0.06em] text-tier-pro uppercase">
            <Sparkles size={11} className="shrink-0" />
            {feature.badge}
          </span>
          <span className="rounded-md bg-subtle px-2 py-0.5 font-sans text-[0.7rem] font-semibold text-ink-muted">
            {feature.tag}
          </span>
        </div>

        <h3 className="mb-2.5 font-display text-[1.15rem] font-bold tracking-[-0.02em] text-ink-primary transition-colors group-hover:text-tier-pro">
          {feature.title}
        </h3>

        <p className="mb-5 font-sans text-[0.875rem] leading-relaxed text-ink-secondary">
          {feature.description}
        </p>
      </div>

      <div className="border-t border-border-subtle pt-4">
        <div className="mb-2.5 text-[0.7rem] font-bold tracking-[0.06em] text-ink-muted uppercase">
          Enterprise Capabilities
        </div>
        <ul className="m-0 flex list-none flex-col gap-2 p-0">
          {feature.capabilities.map((cap) => (
            <li
              key={cap}
              className="flex items-start gap-2 text-[0.8125rem] text-ink-primary"
            >
              <Check
                size={14}
                className="mt-0.5 shrink-0 text-status-success-fg"
                aria-hidden="true"
              />
              <span className="leading-snug">{cap}</span>
            </li>
          ))}
        </ul>
      </div>
    </article>
  );
};
