import React from 'react';
import { CAREERS_OPENINGS } from '../data/careers.data';
import { CareersHeroSection } from '../sections/CareersHeroSection';
import { CareersOpeningsSection } from '../sections/CareersOpeningsSection';
import { CareersPerksSection } from '../sections/CareersPerksSection';

export const CareersPage: React.FC = () => {
  return (
    <main id="main-content" className="bg-canvas">
      <CareersHeroSection openingsCount={CAREERS_OPENINGS.length} />
      <CareersPerksSection />
      <CareersOpeningsSection />
    </main>
  );
};
