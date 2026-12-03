import React from 'react';
import { SystemAdminNotificationsPage } from './SystemAdminNotificationsPage';

export interface SystemAdminDeliveriesPageProps {
  activeRole?: string;
}

export const SystemAdminDeliveriesPage: React.FC<SystemAdminDeliveriesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminNotificationsPage initialTab="deliveries" />;
};

export default SystemAdminDeliveriesPage;

export const SystemDeliveriesPage = SystemAdminDeliveriesPage;
