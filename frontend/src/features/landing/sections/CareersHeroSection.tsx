import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowDown, Globe2, ShieldCheck, Users } from 'lucide-react';
import { SectionHeader } from '../components/SectionHeader';
import { landingStyles } from '../styles/landing.styles';

interface CareersHeroSectionProps {
  openingsCount: number;
}

export const CareersHeroSection: React.FC<CareersHeroSectionProps> = ({
  openingsCount,
}) => {
  return (
    <section
      aria-labelledby="careers-hero-heading"
      className="border-b border-border-default bg-band py-16 md:py-24"
    >
      <div className={landingStyles.container}>
        <div id="careers-hero-heading">
          <SectionHeader
            eyebrow="JOIN THE TEAM"
            title="Help us build the future of hiring."
            subtitle="We're a team of engineers, designers, and career advocates building high-impact tools used by thousands daily."
          />
        </div>

        <div className="mx-auto flex max-w-2xl flex-wrap items-center justify-center gap-3">
          <a
            href="#open-positions"
            className={`${landingStyles.btnPrimaryObsidian} min-h-[44px] focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none`}
          >
            <span>Explore Open Positions ({openingsCount})</span>
            <ArrowDown
              size={15}
              className="transition-transform duration-200 group-hover:translate-y-0.5"
            />
          </a>
          <Link
            to="/about"
            className={`${landingStyles.btnOutlineSurface} min-h-[44px] focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none`}
          >
            <span>Our Engineering Culture</span>
          </Link>
        </div>

        <div className="mx-auto mt-10 flex max-w-3xl flex-wrap items-center justify-center gap-x-8 gap-y-3 border-t border-border-default pt-8 text-xs font-medium text-ink-muted">
          <span className="inline-flex items-center gap-2">
            <Globe2 size={15} className="text-tier-pro" />
            Remote-First Across US &amp; EU
          </span>
          <span className="inline-flex items-center gap-2">
            <Users size={15} className="text-tier-pro" />
            High-Ownership Small Teams
          </span>
          <span className="inline-flex items-center gap-2">
            <ShieldCheck size={15} className="text-tier-pro" />
            Enterprise-Grade Infrastructure
          </span>
        </div>
      </div>
    </section>
  );
};
