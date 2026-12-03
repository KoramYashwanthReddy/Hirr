import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { IamRoleManagementSection } from '../../../system-admin/sections/security/IamRoleManagementSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminRoleManagementPageProps {
  activeRole?: string;
}

export const SystemAdminRoleManagementPage: React.FC<SystemAdminRoleManagementPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="System Role Management">
      <main className={systemAdminStyles.main}>
        <IamRoleManagementSection activeRole={activeRole} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
