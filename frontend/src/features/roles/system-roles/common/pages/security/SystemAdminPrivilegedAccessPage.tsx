import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { PrivilegedAccessSection } from '../../../system-admin/sections/security/PrivilegedAccessSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminPrivilegedAccessPageProps {
  activeRole?: string;
}

export const SystemAdminPrivilegedAccessPage: React.FC<SystemAdminPrivilegedAccessPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Privileged Access (JIT & Break-Glass)">
      <main className={systemAdminStyles.main}>
        <PrivilegedAccessSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
