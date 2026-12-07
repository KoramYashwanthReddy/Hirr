import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerBillingSection, BillingView } from '../sections/OwnerBillingSection';
import { BILLING_VIEW_TITLES } from '../data/owner-workspace.data';

export const OwnerBillingPage: React.FC<{ view: BillingView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={BILLING_VIEW_TITLES[view]}>
    <OwnerBillingSection view={view} />
  </CompanyRoleLayout>
);
