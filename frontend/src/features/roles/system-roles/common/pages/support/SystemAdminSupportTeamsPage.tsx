import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportTeamsPageProps {
  activeRole?: string;
}

export const SystemAdminSupportTeamsPage: React.FC<SystemAdminSupportTeamsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="teams" />;
};

export const SystemSupportTeamsPage = SystemAdminSupportTeamsPage;
