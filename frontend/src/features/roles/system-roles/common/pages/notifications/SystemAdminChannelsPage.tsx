import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminChannelsPageProps {
  activeRole?: string;
}

export const SystemAdminChannelsPage: React.FC<SystemAdminChannelsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="channels" />;
};

export default SystemAdminChannelsPage;

export const SystemChannelsPage = SystemAdminChannelsPage;
