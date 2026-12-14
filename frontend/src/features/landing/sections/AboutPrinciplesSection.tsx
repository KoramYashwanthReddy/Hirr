import React from 'react';
import { Shield, Target, Users, Zap } from 'lucide-react';
import { ABOUT_PRINCIPLES, type AboutPrinciple } from '../data/about.data';
import { landingStyles } from '../styles/landing.styles';

const PRINCIPLE_ICONS: Record<
  AboutPrinciple['accent'],
  { icon: React.ReactNode; badgeClass: string }
> = {
  pro: {
    icon: <Target size={20} />,
    badgeClass: 'border-tier-pro-border bg-tier-pro-bg text-tier-pro',
  },
  success: {
    icon: <Shield size={20} />,
    badgeClass:
      'border-status-success-border bg-status-success-bg text-status-success-fg',
  },
  warning: {
    icon: <Zap size={20} />,
    badgeClass:
      'border-status-warning-border bg-status-warning-bg text-status-warning-fg',
  },
  indigo: {
    icon: <Users size={20} />,
    badgeClass: 'border-tier-pro-border bg-tier-pro-bg text-tier-pro',
  },
};

export const AboutPrinciplesSection: React.FC = () => {
  return (
    <section
      aria-labelledby="about-principles-heading"
      className="bg-band py-16 md:py-24"
    >
      <div className={landingStyles.container}>
        <div className="mb-10 flex flex-col gap-2 md:flex-row md:items-end md:justify-between">
          <div>
            <p className={landingStyles.eyebrowMono}>CORE PRINCIPLES</p>
            <h2
              id="about-principles-heading"
              className="mt-2 font-display text-2xl font-bold tracking-tight text-ink-primary sm:text-3xl"
            >
              Our Core Principles
            </h2>
          </div>
          <p className="max-w-md text-sm leading-relaxed text-ink-secondary">
            The engineering and product commitments that guide every feature we
            ship.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
          {ABOUT_PRINCIPLES.map((principle) => {
            const style = PRINCIPLE_ICONS[principle.accent];
            return (
              <article
                key={principle.id}
                className={landingStyles.cardSurface}
              >
                <div
                  className={`mb-5 inline-flex h-11 w-11 items-center justify-center rounded-xl border ${style.badgeClass}`}
                  aria-hidden="true"
                >
                  {style.icon}
                </div>
                <h3 className="mb-2 font-display text-xl font-bold tracking-tight text-ink-primary">
                  {principle.title}
                </h3>
                <p className="text-sm leading-relaxed text-ink-secondary">
                  {principle.description}
                </p>
              </article>
            );
          })}
        </div>
      </div>
    </section>
  );
};
