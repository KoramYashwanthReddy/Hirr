import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerAnalyticsSection } from '../sections/OwnerAnalyticsSection';

export const OwnerAnalyticsPage: React.FC<{ mode: 'analytics' | 'intelligence' }> = ({ mode }) => (
  <CompanyRoleLayout pageTitle={mode === 'intelligence' ? 'Workforce Intelligence' : 'Hiring Analytics'}>
    <OwnerAnalyticsSection mode={mode} />
  </CompanyRoleLayout>
);
