import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportCopilotPageProps {
  activeRole?: string;
}

export const SystemAdminSupportCopilotPage: React.FC<SystemAdminSupportCopilotPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="copilot" />;
};

export const SystemSupportCopilotPage = SystemAdminSupportCopilotPage;
