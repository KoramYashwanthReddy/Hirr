import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { IdentityExplorerSection } from '../../../system-admin/sections/security/IdentityExplorerSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminIdentityExplorerPageProps {
  activeRole?: string;
}

export const SystemAdminIdentityExplorerPage: React.FC<SystemAdminIdentityExplorerPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Identity Access Explorer">
    <main className={systemAdminStyles.main}>
      <IdentityExplorerSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
