import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportEscalationsPageProps {
  activeRole?: string;
}

export const SystemAdminSupportEscalationsPage: React.FC<SystemAdminSupportEscalationsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="escalations" />;
};

export const SystemSupportEscalationsPage = SystemAdminSupportEscalationsPage;
