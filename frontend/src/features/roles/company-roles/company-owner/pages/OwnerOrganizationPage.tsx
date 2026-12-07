import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerTeamSection } from '../sections/OwnerTeamSection';
import { OwnerDepartmentsSection } from '../sections/OwnerDepartmentsSection';

export const OwnerOrganizationPage: React.FC<{ view: 'team' | 'roles' | 'departments' }> = ({ view }) => {
  const title = view === 'departments' ? 'Departments' : view === 'roles' ? 'Roles & Permissions' : 'Team & Invitations';
  return (
    <CompanyRoleLayout pageTitle={title}>
      {view === 'departments' ? <OwnerDepartmentsSection /> : <OwnerTeamSection mode={view} />}
    </CompanyRoleLayout>
  );
};
