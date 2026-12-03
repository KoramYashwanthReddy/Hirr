import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RolePermissionsAndHierarchySection } from '../../../system-admin/sections/security/RolePermissionsAndHierarchySection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminRolePermissionsPageProps {
  activeRole?: string;
}

export const SystemAdminRolePermissionsPage: React.FC<SystemAdminRolePermissionsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Role-Permission & Hierarchy">
    <main className={systemAdminStyles.main}>
      <RolePermissionsAndHierarchySection />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
