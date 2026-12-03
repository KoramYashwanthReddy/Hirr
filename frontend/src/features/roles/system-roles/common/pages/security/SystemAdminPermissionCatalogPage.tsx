import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { PermissionCatalogSection } from '../../../system-admin/sections/security/PermissionCatalogSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminPermissionCatalogPageProps {
  activeRole?: string;
}

export const SystemAdminPermissionCatalogPage: React.FC<SystemAdminPermissionCatalogPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Permission Catalog">
    <main className={systemAdminStyles.main}>
      <PermissionCatalogSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
