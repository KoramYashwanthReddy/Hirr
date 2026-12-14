import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportTicketsPageProps {
  activeRole?: string;
}

export const SystemAdminSupportTicketsPage: React.FC<SystemAdminSupportTicketsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="tickets" />;
};

export const SystemSupportTicketsPage = SystemAdminSupportTicketsPage;
