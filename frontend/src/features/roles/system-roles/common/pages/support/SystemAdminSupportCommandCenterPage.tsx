import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportCommandCenterPageProps {
  activeRole?: string;
}

export const SystemAdminSupportCommandCenterPage: React.FC<SystemAdminSupportCommandCenterPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage initialTab="command-center" />;
};

export const SystemSupportCommandCenterPage = SystemAdminSupportCommandCenterPage;
