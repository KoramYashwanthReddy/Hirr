import React from 'react';
import { AboutHeroSection } from '../sections/AboutHeroSection';
import { AboutMissionSection } from '../sections/AboutMissionSection';
import { AboutPrinciplesSection } from '../sections/AboutPrinciplesSection';

export const AboutPage: React.FC = () => {
  return (
    <main id="main-content" className="bg-canvas">
      <AboutHeroSection />
      <AboutMissionSection />
      <AboutPrinciplesSection />
    </main>
  );
};
