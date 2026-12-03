import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { TemporalAccessSection } from '../../../system-admin/sections/security/TemporalAccessSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminTemporalAccessPageProps {
  activeRole?: string;
}

export const SystemAdminTemporalAccessPage: React.FC<SystemAdminTemporalAccessPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Temporary Access Management">
      <main className={systemAdminStyles.main}>
        <TemporalAccessSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
