import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportTriagePageProps {
  activeRole?: string;
}

export const SystemAdminSupportTriagePage: React.FC<SystemAdminSupportTriagePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="triage" />;
};

export const SystemSupportTriagePage = SystemAdminSupportTriagePage;
