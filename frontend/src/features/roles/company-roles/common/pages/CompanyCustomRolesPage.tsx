import React from 'react';
import { AdminConsoleLayout } from '../../../system-roles/components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-roles/system-admin/sections';
import { systemAdminStyles } from '../../../system-roles/system-admin/styles/system-admin.styles';
import { CompanyCustomRolesSection } from '../sections/CompanyCustomRolesSection';

export interface CompanyCustomRolesPageProps {
  activeRole?: string;
}

export const CompanyCustomRolesPage: React.FC<CompanyCustomRolesPageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Company Custom Roles">
    <main className={systemAdminStyles.main}>
      <CompanyCustomRolesSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
