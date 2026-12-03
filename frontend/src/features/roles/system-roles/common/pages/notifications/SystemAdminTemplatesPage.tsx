import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminTemplatesPageProps {
  activeRole?: string;
}

export const SystemAdminTemplatesPage: React.FC<SystemAdminTemplatesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="templates" />;
};

export default SystemAdminTemplatesPage;

export const SystemTemplatesPage = SystemAdminTemplatesPage;
