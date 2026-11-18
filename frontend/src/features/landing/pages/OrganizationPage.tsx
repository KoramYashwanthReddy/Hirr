import React from 'react';
import { OrganizationHeroSection } from '../sections/OrganizationHeroSection';
import { OrganizationFeaturesSection } from '../sections/OrganizationFeaturesSection';
import { OrganizationWorkflowSection } from '../sections/OrganizationWorkflowSection';
import { OrganizationDemoSection } from '../sections/OrganizationDemoSection';
import { OrganizationCtaSection } from '../sections/OrganizationCtaSection';

export const OrganizationPage: React.FC = () => {
  return (
    <main
      id="main-content"
      className="bg-canvas font-sans text-ink-primary antialiased"
      tabIndex={-1}
    >
      <OrganizationHeroSection />
      <OrganizationFeaturesSection />
      <OrganizationWorkflowSection />
      <OrganizationDemoSection />
      <OrganizationCtaSection />
    </main>
  );
};

export default OrganizationPage;
