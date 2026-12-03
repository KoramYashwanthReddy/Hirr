import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { PolicyGovernanceSection } from '../../../system-admin/sections/security/PolicyGovernanceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminPolicyGovernancePageProps {
  activeRole?: string;
}

export const SystemAdminPolicyGovernancePage: React.FC<SystemAdminPolicyGovernancePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Policy Governance">
    <main className={systemAdminStyles.main}>
      <PolicyGovernanceSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
