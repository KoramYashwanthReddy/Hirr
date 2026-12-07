import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerReferralFinanceSection, ReferralFinanceView } from '../sections/OwnerReferralFinanceSection';
import { REFERRAL_FINANCE_VIEW_TITLES } from '../data/owner-workspace.data';

export const OwnerReferralFinancePage: React.FC<{ view: ReferralFinanceView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={REFERRAL_FINANCE_VIEW_TITLES[view]}>
    <OwnerReferralFinanceSection view={view} />
  </CompanyRoleLayout>
);
