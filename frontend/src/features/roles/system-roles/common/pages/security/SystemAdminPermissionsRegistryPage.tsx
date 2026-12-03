import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { PermissionsGovernanceSection } from '../../../system-admin/sections/security/PermissionsGovernanceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminPermissionsRegistryPageProps {
  activeRole?: string;
}

export const SystemAdminPermissionsRegistryPage: React.FC<SystemAdminPermissionsRegistryPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Permissions Registry">
    <main className={systemAdminStyles.main}>
      <PermissionsGovernanceSection />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
