import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, ShieldCheck } from 'lucide-react';
import { SectionHeader } from '../components/SectionHeader';
import { ABOUT_METRICS } from '../data/about.data';
import { landingStyles } from '../styles/landing.styles';

export const AboutHeroSection: React.FC = () => {
  return (
    <section
      aria-labelledby="about-hero-heading"
      className="border-b border-border-default bg-band py-16 md:py-24"
    >
      <div className={landingStyles.container}>
        <div id="about-hero-heading">
          <SectionHeader
            eyebrow="ABOUT HYRRAPP"
            title="Built for professionals, engineered for excellence."
            subtitle="HirrApp was founded to transform chaotic job searches and disjointed recruitment into high-velocity, structured workflows."
          />
        </div>

        <div className="mx-auto flex max-w-2xl flex-wrap items-center justify-center gap-3">
          <Link
            to="/careers"
            className={`${landingStyles.btnPrimaryObsidian} min-h-[44px] focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none`}
          >
            <span>Explore Open Roles</span>
            <ArrowRight
              size={15}
              className="transition-transform duration-200 group-hover:translate-x-0.5"
            />
          </Link>
          <Link
            to="/trust-center"
            className={`${landingStyles.btnOutlineSurface} min-h-[44px] focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none`}
          >
            <ShieldCheck size={15} className="text-tier-pro" />
            <span>Trust &amp; Security</span>
          </Link>
        </div>

        <div className="mx-auto mt-12 grid max-w-4xl grid-cols-2 gap-4 border-t border-border-default pt-8 md:grid-cols-4">
          {ABOUT_METRICS.map((metric) => (
            <div
              key={metric.label}
              className="rounded-xl border border-border-default bg-surface px-4 py-3.5 text-center"
            >
              <div className="font-display text-lg font-bold tracking-tight text-ink-primary sm:text-xl">
                {metric.value}
              </div>
              <div className="mt-1 font-mono text-[11px] font-medium tracking-wide text-ink-muted uppercase">
                {metric.label}
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
};
