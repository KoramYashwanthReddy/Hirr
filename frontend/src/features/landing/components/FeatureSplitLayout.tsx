import React from 'react';
import { Check } from 'lucide-react';
import { useScrollReveal } from '../hooks/useScrollReveal';
import { landingStyles } from '../styles/landing.styles';
import type { FeatureSectionContent } from '../types/landing.types';

interface FeatureSplitLayoutProps {
  content: FeatureSectionContent;
  surfaceVariant?: 'alt' | 'canvas';
  children: React.ReactNode;
}

export const FeatureSplitLayout: React.FC<FeatureSplitLayoutProps> = ({
  content,
  surfaceVariant = 'alt',
  children,
}) => {
  const { ref, isVisible } = useScrollReveal<HTMLElement>();

  const sectionBgClass =
    surfaceVariant === 'alt'
      ? landingStyles.sectionCanvas
      : landingStyles.sectionBand;

  const revealClass = isVisible
    ? 'hirr-reveal hirr-reveal-visible'
    : 'hirr-reveal';

  const copyColumn = (
    <div className={revealClass}>
      <div className={`mb-3 ${landingStyles.eyebrowMono}`}>
        {content.stepNumber} / {content.eyebrowLabel}
      </div>
      <h2 className={`mb-4 ${landingStyles.sectionHeading}`}>
        {content.title}
      </h2>
      <p className={`mb-7 ${landingStyles.sectionDescription}`}>
        {content.description}
      </p>
      <ul className="m-0 flex list-none flex-col gap-4 p-0">
        {content.bullets.map((bullet) => (
          <li
            key={bullet.title}
            className="flex items-start gap-3 text-sm leading-[1.55] text-ink-secondary"
          >
            <span
              aria-hidden="true"
              className="mt-0.5 inline-flex shrink-0 text-tier-pro"
            >
              <Check size={16} strokeWidth={2.5} />
            </span>
            <span>
              <strong className="font-bold text-ink-primary">
                {bullet.title}
              </strong>{' '}
              {bullet.description}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );

  const visualColumn = (
    <div className={`${revealClass} hirr-delay-100`}>{children}</div>
  );

  return (
    <section
      ref={ref}
      id={content.id}
      className={`${landingStyles.sectionBase} ${sectionBgClass}`}
    >
      <div className={landingStyles.container}>
        <div className="grid grid-cols-1 items-center gap-10 lg:grid-cols-2 lg:gap-14">
          {content.visualPosition === 'left' ? (
            <>
              {visualColumn}
              {copyColumn}
            </>
          ) : (
            <>
              {copyColumn}
              {visualColumn}
            </>
          )}
        </div>
      </div>
    </section>
  );
};
