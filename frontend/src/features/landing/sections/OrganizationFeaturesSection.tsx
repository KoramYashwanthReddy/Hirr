import React from 'react';
import { SectionHeader } from '../components/SectionHeader';
import { OrganizationFeatureCard } from '../components/OrganizationFeatureCard';
import { ORGANIZATION_FEATURES } from '../data/organization.data';
import { landingStyles } from '../styles/landing.styles';

export const OrganizationFeaturesSection: React.FC = () => {
  return (
    <section id="features" className="border-b border-border-default bg-surface py-16 md:py-24">
      <div className={landingStyles.container}>
        <SectionHeader
          eyebrow="WHAT WE SOLVE FOR YOUR ORGANIZATION"
          title="Everything your team needs to hire with precision"
          subtitle="Designed from the ground up to eliminate collaboration bottlenecks across recruiters, hiring managers, interviewers, and executive leadership."
        />

        <div className="mt-12 grid grid-cols-1 gap-6 md:grid-cols-2 lg:grid-cols-3">
          {ORGANIZATION_FEATURES.map((feature) => (
            <OrganizationFeatureCard key={feature.id} feature={feature} />
          ))}
        </div>
      </div>
    </section>
  );
};
