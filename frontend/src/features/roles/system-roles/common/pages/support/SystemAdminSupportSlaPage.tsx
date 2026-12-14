import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportSlaPageProps {
  activeRole?: string;
}

export const SystemAdminSupportSlaPage: React.FC<SystemAdminSupportSlaPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="sla" />;
};

export const SystemSupportSlaPage = SystemAdminSupportSlaPage;
