import React from 'react';
import { CheckCircle2 } from 'lucide-react';
import { ABOUT_MISSION_PARAGRAPHS } from '../data/about.data';
import { landingStyles } from '../styles/landing.styles';

const MISSION_HIGHLIGHTS = [
  'Unified candidate & recruiter intelligence',
  'Structured evaluation scorecards & audit trails',
  'Verified company profiles & zero dark patterns',
];

export const AboutMissionSection: React.FC = () => {
  return (
    <section
      aria-labelledby="about-mission-heading"
      className="border-b border-border-default bg-canvas py-16 md:py-24"
    >
      <div className={landingStyles.container}>
        <div className="grid grid-cols-1 items-start gap-10 lg:grid-cols-12 lg:gap-12">
          <div className="lg:col-span-5">
            <p className={landingStyles.eyebrowMono}>OUR MISSION</p>
            <h2
              id="about-mission-heading"
              className="mt-2 font-display text-2xl leading-tight font-bold tracking-tight text-ink-primary sm:text-3xl"
            >
              Uniting both sides of hiring in one high-integrity ecosystem.
            </h2>
            <ul className="mt-6 space-y-3 p-0 list-none">
              {MISSION_HIGHLIGHTS.map((item) => (
                <li
                  key={item}
                  className="flex items-start gap-2.5 text-sm font-medium text-ink-secondary"
                >
                  <CheckCircle2
                    size={16}
                    className="mt-0.5 shrink-0 text-tier-pro"
                    aria-hidden="true"
                  />
                  <span>{item}</span>
                </li>
              ))}
            </ul>
          </div>

          <div className="rounded-2xl border border-border-default bg-surface p-7 shadow-2xs sm:p-10 lg:col-span-7">
            <div className="space-y-5 text-base leading-relaxed text-ink-secondary">
              {ABOUT_MISSION_PARAGRAPHS.map((paragraph, idx) => (
                <p key={idx}>{paragraph}</p>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
};
