import React from 'react';
import { ArrowRight } from 'lucide-react';
import { useScrollReveal } from '../hooks/useScrollReveal';
import { landingStyles } from '../styles/landing.styles';
import type { LandingActionProps } from '../types/landing.types';

export const LandingCtaSection: React.FC<LandingActionProps> = () => {
  const { ref, isVisible } = useScrollReveal<HTMLElement>();

  const revealClass = isVisible
    ? 'hirr-reveal hirr-reveal-visible'
    : 'hirr-reveal';

  return (
    <section
      ref={ref}
      className="bg-canvas py-16 md:py-24"
      aria-label="Create your candidate account"
    >
      <div className={landingStyles.container}>
        <div
          className={`hirr-cta-radial rounded-[20px] border border-[#27272A] bg-[#09090B] px-8 py-16 text-center text-[#FAFAFA] transition-shadow duration-300 hover:shadow-[0_24px_48px_-12px_rgba(9,9,11,0.35)] ${revealClass}`}
        >
          <div className="mb-5.5 inline-flex items-center gap-1.5 rounded-full border border-[#60A5FA]/40 bg-[#3B82F6]/15 px-3.5 py-1.25 font-mono text-[0.6875rem] font-bold tracking-[0.06em] text-[#93C5FD] uppercase">
            100% FREE FOR CANDIDATES
          </div>

          <h2 className="mx-auto mb-4 max-w-[580px] font-display text-[clamp(1.85rem,3.5vw,2.75rem)] leading-[1.12] font-bold tracking-[-0.025em] text-[#FAFAFA]">
            Your next role deserves a transparent process.
          </h2>

          <p className="mx-auto mb-7 max-w-[540px] font-sans text-[0.975rem] leading-relaxed text-[#A1A1AA]">
            Join thousands of engineers and designers tracking their interviews
            and finding verified roles with total visibility.
          </p>

          <div>
            <a
              href="/auth/register/"
              className="group inline-flex items-center justify-center gap-2 rounded-lg border border-[#FAFAFA] bg-[#FAFAFA] px-6.5 py-3.25 font-sans text-sm font-bold text-[#09090B] no-underline transition-all duration-200 ease-out hover:-translate-y-0.5 hover:bg-[#E4E4E7] hover:shadow-[0_12px_24px_-6px_rgba(255,255,255,0.22)] active:translate-y-0 active:scale-[0.98]"
            >
              <span>Create Free Candidate Account</span>
              <ArrowRight
                size={15}
                className="transition-transform duration-200 group-hover:translate-x-1"
              />
            </a>
          </div>

          <div className="mt-3.5 text-xs font-medium text-[#71717A]">
            No credit card required • Set up in under 2 minutes
          </div>
        </div>
      </div>
    </section>
  );
};
