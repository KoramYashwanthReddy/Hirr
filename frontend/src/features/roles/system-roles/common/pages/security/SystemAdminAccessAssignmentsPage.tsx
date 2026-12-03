import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { AccessAssignmentsAndEffectiveSection } from '../../../system-admin/sections/security/AccessAssignmentsAndEffectiveSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminAccessAssignmentsPageProps {
  activeRole?: string;
}

export const SystemAdminAccessAssignmentsPage: React.FC<SystemAdminAccessAssignmentsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Access & Effective Permissions">
    <main className={systemAdminStyles.main}>
      <AccessAssignmentsAndEffectiveSection />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
