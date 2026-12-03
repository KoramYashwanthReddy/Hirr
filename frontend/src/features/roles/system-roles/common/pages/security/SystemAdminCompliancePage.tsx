import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { ComplianceGovernanceSection } from '../../../system-admin/sections/security/ComplianceGovernanceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminCompliancePageProps {
  activeRole?: string;
}

export const SystemAdminCompliancePage: React.FC<SystemAdminCompliancePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Enterprise Compliance Governance">
      <main className={systemAdminStyles.main}>
        <ComplianceGovernanceSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
