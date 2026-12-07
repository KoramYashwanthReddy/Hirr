import React from 'react';
import { SUPPORT_MODULES_BY_SLUG } from '../data/support-modules.data';
import { SupportModuleConsole } from '../components/SupportModuleConsole';

interface SupportModulePageProps {
  slug: string;
}

export const SupportModulePage: React.FC<SupportModulePageProps> = ({ slug }) => {
  const config = SUPPORT_MODULES_BY_SLUG[slug];
  if (!config) {
    return null;
  }
  return <SupportModuleConsole config={config} />;
};
