import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { SodGovernanceSection } from '../../../system-admin/sections/security/SodGovernanceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminSodGovernancePageProps {
  activeRole?: string;
}

export const SystemAdminSodGovernancePage: React.FC<SystemAdminSodGovernancePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Separation of Duties & Dual Control">
      <main className={systemAdminStyles.main}>
        <SodGovernanceSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
