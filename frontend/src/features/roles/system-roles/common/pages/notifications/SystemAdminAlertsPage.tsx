import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminAlertsPageProps {
  activeRole?: string;
}

export const SystemAdminAlertsPage: React.FC<SystemAdminAlertsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="alerts" />;
};

export default SystemAdminAlertsPage;

export const SystemAlertsPage = SystemAdminAlertsPage;
