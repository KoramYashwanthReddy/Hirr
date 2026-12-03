import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { IamAdminDashboardSection } from '../../../system-admin/sections/security/IamAdminDashboardSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminIamCommandCenterPageProps {
  activeRole?: string;
}

export const SystemAdminIamCommandCenterPage: React.FC<SystemAdminIamCommandCenterPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="IAM Command Center">
      <main className={systemAdminStyles.main}>
        <IamAdminDashboardSection activeRole={activeRole} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
