import React from 'react';
import { AdminConsoleLayout } from '../../../system-roles/components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-roles/system-admin/sections';
import { systemAdminStyles } from '../../../system-roles/system-admin/styles/system-admin.styles';
import { CompanyOrgGovernanceSection } from '../sections/CompanyOrgGovernanceSection';

export interface CompanyOrgGovernancePageProps {
  activeRole?: string;
}

export const CompanyOrgGovernancePage: React.FC<CompanyOrgGovernancePageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Organization Governance">
    <main className={systemAdminStyles.main}>
      <CompanyOrgGovernanceSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
