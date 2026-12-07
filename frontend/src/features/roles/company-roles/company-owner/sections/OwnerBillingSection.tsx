import React from 'react';
import { CompanyBillingWorkspace, BillingView } from '../../common/components';

export type { BillingView };

export const OwnerBillingSection: React.FC<{ view: BillingView }> = ({ view }) => (
  <CompanyBillingWorkspace view={view} />
);
