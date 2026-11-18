import React from 'react';
import { ArrowRight } from 'lucide-react';
import { HERO_STATS } from '../data/hero.data';
import { StatMetricCard } from '../components/StatMetricCard';
import { StatusBadge } from '../components/StatusBadge';
import { TransparencyPillarsCard } from '../components/TransparencyPillarsCard';
import { landingStyles } from '../styles/landing.styles';
import type { LandingActionProps } from '../types/landing.types';

export const HeroSection: React.FC<LandingActionProps> = () => {
  return (
    <section
      id="hero"
      className="border-b border-border-default bg-band pt-14 pb-16 md:pt-16 md:pb-20"
    >
      <div className={landingStyles.container}>
        <div className="mx-auto mb-10 max-w-3xl text-center">
          <div className="hirr-animate-fade-up mb-4.5">
            <StatusBadge tone="accent" withDot>
              BUILT FOR CANDIDATES
            </StatusBadge>
          </div>

          <h1 className="hirr-animate-fade-up hirr-delay-100 mx-auto mb-4 max-w-[740px] font-display text-[clamp(2.15rem,3.8vw,3.15rem)] leading-[1.08] font-bold tracking-[-0.025em] text-ink-primary">
            Great careers aren’t built in black holes. Know where every
            application stands, from first click to final offer.
          </h1>

          <p className="hirr-animate-fade-up hirr-delay-200 mx-auto mb-6.5 max-w-[600px] font-sans text-[0.98rem] leading-relaxed text-ink-secondary">
            Hirr gives job seekers complete visibility into every stage of the
            hiring process—combining verified roles, real-time status tracking,
            and structured interview preparation in one focused workspace.
          </p>

          <div className="hirr-animate-fade-up hirr-delay-300 flex flex-wrap items-center justify-center gap-3">
            <a
              href="/auth/register/"
              className={landingStyles.btnPrimaryObsidian}
            >
              <span>Create Your Free Profile</span>
              <ArrowRight
                size={15}
                className="transition-transform duration-200 group-hover:translate-x-1"
              />
            </a>

            <a href="#find-roles" className={landingStyles.btnOutlineSurface}>
              Explore All Features
            </a>
          </div>
        </div>

        {/* 4 Metric Stat Cards */}
        <div
          className="hirr-animate-fade-up hirr-delay-300 mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4"
          role="list"
          aria-label="Candidate transparency metrics"
        >
          {HERO_STATS.map((stat) => (
            <StatMetricCard key={stat.label} stat={stat} />
          ))}
        </div>

        {/* Four Transparent Pillars Showcase Card */}
        <TransparencyPillarsCard />
      </div>
    </section>
  );
};
