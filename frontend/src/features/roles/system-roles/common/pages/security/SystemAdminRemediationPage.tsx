import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RemediationGovernanceSection } from '../../../system-admin/sections/security/RemediationGovernanceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminRemediationPageProps {
  activeRole?: string;
}

export const SystemAdminRemediationPage: React.FC<SystemAdminRemediationPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Remediation, Exceptions & Risk Acceptance">
      <main className={systemAdminStyles.main}>
        <RemediationGovernanceSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
