import React from 'react';
import { SystemAdminFeaturesRegistryPage } from './SystemAdminFeaturesRegistryPage';

export interface SystemAdminFeaturesPageProps {
  activeRole?: string;
}

export const SystemAdminFeaturesPage: React.FC<SystemAdminFeaturesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminFeaturesRegistryPage />;
};

export default SystemAdminFeaturesPage;

export const SystemFeaturesPage = SystemAdminFeaturesPage;
