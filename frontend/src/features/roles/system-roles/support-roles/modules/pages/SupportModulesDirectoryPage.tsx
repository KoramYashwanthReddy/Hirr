import React from 'react';
import { SupportShell } from '../../common/components/SupportShell';
import { SupportModulesDirectorySection } from '../components/SupportModulesDirectorySection';

export const SupportModulesDirectoryPage: React.FC = () => (
  <SupportShell
    activeNav="modules"
    roleCode="SUPPORT"
    badgeText="SM"
    title="Support Modules Directory"
    subtitle="Enterprise Support Capabilities & Governance Consoles"
    pillText="59 LIVE MODULES"
  >
    <SupportModulesDirectorySection />
  </SupportShell>
);
