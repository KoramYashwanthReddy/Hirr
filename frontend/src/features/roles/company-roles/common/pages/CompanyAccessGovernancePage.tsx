import React from 'react';
import { AdminConsoleLayout } from '../../../system-roles/components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-roles/system-admin/sections';
import { systemAdminStyles } from '../../../system-roles/system-admin/styles/system-admin.styles';
import { CompanyAccessGovernanceSection } from '../sections/CompanyAccessGovernanceSection';

export interface CompanyAccessGovernancePageProps {
  activeRole?: string;
}

export const CompanyAccessGovernancePage: React.FC<CompanyAccessGovernancePageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Company Access Governance">
    <main className={systemAdminStyles.main}>
      <CompanyAccessGovernanceSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
