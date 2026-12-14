import React from 'react';
import { CompanyRoleLayout } from '../components/layout/CompanyRoleLayout';
import { CompanyOrgGovernanceSection } from '../sections/CompanyOrgGovernanceSection';

export interface CompanyOrgGovernancePageProps {
  activeRole?: string;
}

export const CompanyOrgGovernancePage: React.FC<CompanyOrgGovernancePageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <CompanyRoleLayout pageTitle="Org Governance" activeRole={activeRole}>
    <CompanyOrgGovernanceSection activeRole={activeRole} />
  </CompanyRoleLayout>
);
