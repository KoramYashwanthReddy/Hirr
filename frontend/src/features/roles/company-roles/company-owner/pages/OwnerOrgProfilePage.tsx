import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerOrgProfileSection, OrgProfileView } from '../sections/OwnerOrgProfileSection';
import { ORG_PROFILE_VIEW_TITLES } from '../data/owner-workspace.data';

export const OwnerOrgProfilePage: React.FC<{ view: OrgProfileView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={ORG_PROFILE_VIEW_TITLES[view]}>
    <OwnerOrgProfileSection view={view} />
  </CompanyRoleLayout>
);
