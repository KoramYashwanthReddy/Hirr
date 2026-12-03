import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminBroadcastPageProps {
  activeRole?: string;
}

export const SystemAdminBroadcastPage: React.FC<SystemAdminBroadcastPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="broadcast" />;
};

export default SystemAdminBroadcastPage;

export const SystemBroadcastPage = SystemAdminBroadcastPage;
