import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SupportWorkspaceCoordinator } from '../../../system-admin/components/support/SupportWorkspaceCoordinator';
import { SupportTabId } from '../../../system-admin/types/system-admin-support.types';

export interface SystemAdminSupportPageProps {
  activeRole?: string;
  initialTab?: SupportTabId;
}

export const SystemAdminSupportPage: React.FC<SystemAdminSupportPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  initialTab = 'command-center',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Enterprise Support">
    <SupportWorkspaceCoordinator initialTab={initialTab} />
  </AdminConsoleLayout>
);

export default SystemAdminSupportPage;

export const SystemSupportPage = SystemAdminSupportPage;
