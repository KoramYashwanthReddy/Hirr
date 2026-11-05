import React from 'react';
import { HeroSection } from '../components/HeroSection';
import { CapabilitiesSection } from '../components/CapabilitiesSection';
import { WorkflowSection } from '../components/WorkflowSection';
import { ProblemSolutionSection } from '../components/ProblemSolutionSection';
import { FaqSection } from '../components/FaqSection';
import { CtaBanner } from '../components/CtaBanner';

interface HomePageProps {
  onOpenRegister: () => void;
  onOpenLogin: () => void;
}

export const HomePage: React.FC<HomePageProps> = ({ onOpenRegister, onOpenLogin }) => {
  return (
    <main id="main-content" tabIndex={-1}>
      <HeroSection onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />
      <CapabilitiesSection />
      <WorkflowSection />
      <ProblemSolutionSection />
      <FaqSection />
      <CtaBanner onOpenRegister={onOpenRegister} />
    </main>
  );
};

export default HomePage;
