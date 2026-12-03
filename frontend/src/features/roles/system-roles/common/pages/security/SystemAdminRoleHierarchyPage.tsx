import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RoleHierarchySection } from '../../../system-admin/sections/security/RoleHierarchySection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminRoleHierarchyPageProps {
  activeRole?: string;
}

export const SystemAdminRoleHierarchyPage: React.FC<SystemAdminRoleHierarchyPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Role Hierarchy Explorer">
    <main className={systemAdminStyles.main}>
      <RoleHierarchySection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
