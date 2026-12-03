import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminNotificationAnalyticsPageProps {
  activeRole?: string;
}

export const SystemAdminNotificationAnalyticsPage: React.FC<SystemAdminNotificationAnalyticsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="analytics" />;
};

export default SystemAdminNotificationAnalyticsPage;

export const SystemNotificationAnalyticsPage = SystemAdminNotificationAnalyticsPage;
