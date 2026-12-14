import React from 'react';
import { CompanyRoleLayout } from '../components/layout/CompanyRoleLayout';
import { CompanyAccessGovernanceSection } from '../sections/CompanyAccessGovernanceSection';

export interface CompanyAccessGovernancePageProps {
  activeRole?: string;
}

export const CompanyAccessGovernancePage: React.FC<CompanyAccessGovernancePageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <CompanyRoleLayout pageTitle="Access Governance" activeRole={activeRole}>
    <CompanyAccessGovernanceSection activeRole={activeRole} />
  </CompanyRoleLayout>
);
