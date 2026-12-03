import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { AccessAssignmentsM53Section } from '../../../system-admin/sections/security/AccessAssignmentsM53Section';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminAccessAssignmentsM53PageProps {
  activeRole?: string;
}

export const SystemAdminAccessAssignmentsM53Page: React.FC<SystemAdminAccessAssignmentsM53PageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Access Assignments (M53)">
    <main className={systemAdminStyles.main}>
      <AccessAssignmentsM53Section activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
