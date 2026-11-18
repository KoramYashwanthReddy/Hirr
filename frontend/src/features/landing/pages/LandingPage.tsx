import React from 'react';
import { HeroSection } from '../sections/HeroSection';
import { JobDiscoverySection } from '../sections/JobDiscoverySection';
import { ApplicationTrackerSection } from '../sections/ApplicationTrackerSection';
import { ResumeOptimizationSection } from '../sections/ResumeOptimizationSection';
import { InterviewReadinessSection } from '../sections/InterviewReadinessSection';
import { LandingCtaSection } from '../sections/LandingCtaSection';
import type { LandingActionProps } from '../types/landing.types';
import '../styles/landing.css';

export const LandingPage: React.FC<LandingActionProps> = ({
  onOpenRegister,
  onOpenLogin,
}) => {
  return (
    <main
      id="main-content"
      className="bg-canvas font-sans text-ink-primary antialiased"
      tabIndex={-1}
    >
      <HeroSection onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />
      <JobDiscoverySection />
      <ApplicationTrackerSection />
      <ResumeOptimizationSection />
      <InterviewReadinessSection />
      <LandingCtaSection onOpenRegister={onOpenRegister} />
    </main>
  );
};

export default LandingPage;
