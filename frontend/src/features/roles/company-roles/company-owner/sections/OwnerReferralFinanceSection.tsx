import React from 'react';
import { ReferralFinanceView } from '../../common/types/company-referral-finance.types';
import { ReferralFundingPanel } from '../../common/components/referrals/ReferralFundingPanel';
import { CampaignBudgetPanel } from '../../common/components/referrals/CampaignBudgetPanel';
import { BountyPoliciesPanel } from '../../common/components/referrals/BountyPoliciesPanel';
import { RewardDistributionPanel } from '../../common/components/referrals/RewardDistributionPanel';
import { BudgetReconciliationPanel } from '../../common/components/referrals/BudgetReconciliationPanel';
import { CampaignRecoveryPanel } from '../../common/components/referrals/CampaignRecoveryPanel';
import { EnterpriseContractsPanel } from '../../common/components/referrals/EnterpriseContractsPanel';
import { SubscriptionExceptionsPanel } from '../../common/components/referrals/SubscriptionExceptionsPanel';

export type { ReferralFinanceView };

export const OwnerReferralFinanceSection: React.FC<{ view: ReferralFinanceView }> = ({ view }) => {
  switch (view) {
    case 'referral-funding':
      return <ReferralFundingPanel />;
    case 'campaign-budget':
      return <CampaignBudgetPanel />;
    case 'bounty-policies':
      return <BountyPoliciesPanel />;
    case 'reward-distribution':
      return <RewardDistributionPanel />;
    case 'budget-reconciliation':
      return <BudgetReconciliationPanel />;
    case 'campaign-recovery':
      return <CampaignRecoveryPanel />;
    case 'contracts':
      return <EnterpriseContractsPanel />;
    case 'exceptions':
      return <SubscriptionExceptionsPanel />;
  }
};
