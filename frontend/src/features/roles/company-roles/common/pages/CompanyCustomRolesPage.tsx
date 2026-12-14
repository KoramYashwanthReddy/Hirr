import React from 'react';
import { CompanyRoleLayout } from '../components/layout/CompanyRoleLayout';
import { CompanyCustomRolesSection } from '../sections/CompanyCustomRolesSection';

export interface CompanyCustomRolesPageProps {
  activeRole?: string;
}

export const CompanyCustomRolesPage: React.FC<CompanyCustomRolesPageProps> = ({
  activeRole = 'COMPANY_OWNER',
}) => (
  <CompanyRoleLayout pageTitle="Custom Roles" activeRole={activeRole}>
    <CompanyCustomRolesSection activeRole={activeRole} />
  </CompanyRoleLayout>
);
