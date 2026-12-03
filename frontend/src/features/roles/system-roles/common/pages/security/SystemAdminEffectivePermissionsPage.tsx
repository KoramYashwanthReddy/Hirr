import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { EffectivePermissionsSection } from '../../../system-admin/sections/security/EffectivePermissionsSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminEffectivePermissionsPageProps {
  activeRole?: string;
}

export const SystemAdminEffectivePermissionsPage: React.FC<SystemAdminEffectivePermissionsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Effective Permissions">
    <main className={systemAdminStyles.main}>
      <EffectivePermissionsSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
