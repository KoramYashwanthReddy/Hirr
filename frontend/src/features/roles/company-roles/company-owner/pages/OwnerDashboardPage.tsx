import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerDashboardSection } from '../sections/OwnerDashboardSection';

export const OwnerDashboardPage: React.FC = () => (
  <CompanyRoleLayout pageTitle="Company Owner Dashboard">
    <OwnerDashboardSection />
  </CompanyRoleLayout>
);
