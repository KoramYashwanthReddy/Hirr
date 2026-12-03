import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RolePermissionMatrixSection } from '../../../system-admin/sections/security/RolePermissionMatrixSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminRolePermissionMatrixPageProps {
  activeRole?: string;
}

export const SystemAdminRolePermissionMatrixPage: React.FC<SystemAdminRolePermissionMatrixPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Role-Permission Matrix">
    <main className={systemAdminStyles.main}>
      <RolePermissionMatrixSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
