import React from 'react';
import { Briefcase, Heart, Sparkles } from 'lucide-react';
import { CAREERS_PERKS, type CareerPerk } from '../data/careers.data';
import { landingStyles } from '../styles/landing.styles';

const PERK_STYLES: Record<
  CareerPerk['accent'],
  { icon: React.ReactNode; badgeClass: string }
> = {
  error: {
    icon: <Heart size={20} />,
    badgeClass:
      'border-status-error-border bg-status-error-bg text-status-error-fg',
  },
  warning: {
    icon: <Sparkles size={20} />,
    badgeClass:
      'border-status-warning-border bg-status-warning-bg text-status-warning-fg',
  },
  pro: {
    icon: <Briefcase size={20} />,
    badgeClass: 'border-tier-pro-border bg-tier-pro-bg text-tier-pro',
  },
};

export const CareersPerksSection: React.FC = () => {
  return (
    <section
      aria-labelledby="careers-perks-heading"
      className="border-b border-border-default bg-canvas py-16 md:py-20"
    >
      <div className={landingStyles.container}>
        <div className="mb-10 flex flex-col gap-2 md:flex-row md:items-end md:justify-between">
          <div>
            <p className={landingStyles.eyebrowMono}>BENEFITS &amp; CULTURE</p>
            <h2
              id="careers-perks-heading"
              className="mt-2 font-display text-2xl font-bold tracking-tight text-ink-primary sm:text-3xl"
            >
              Built to support your best work
            </h2>
          </div>
          <p className="max-w-md text-sm leading-relaxed text-ink-secondary">
            Meaningful ownership, transparent compensation, and benefits
            designed around long-term health and focus.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-6 md:grid-cols-3">
          {CAREERS_PERKS.map((perk) => {
            const style = PERK_STYLES[perk.accent];
            return (
              <article key={perk.id} className={landingStyles.cardSurface}>
                <div
                  className={`mb-5 inline-flex h-11 w-11 items-center justify-center rounded-xl border ${style.badgeClass}`}
                  aria-hidden="true"
                >
                  {style.icon}
                </div>
                <h3 className="mb-2 font-display text-lg font-bold tracking-tight text-ink-primary">
                  {perk.title}
                </h3>
                <p className="text-sm leading-relaxed text-ink-secondary">
                  {perk.description}
                </p>
              </article>
            );
          })}
        </div>
      </div>
    </section>
  );
};
