import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { AccessRiskSection } from '../../../system-admin/sections/security/AccessRiskSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminAccessRiskPageProps {
  activeRole?: string;
}

export const SystemAdminAccessRiskPage: React.FC<SystemAdminAccessRiskPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Access-Risk Detection & Remediation">
      <main className={systemAdminStyles.main}>
        <AccessRiskSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
