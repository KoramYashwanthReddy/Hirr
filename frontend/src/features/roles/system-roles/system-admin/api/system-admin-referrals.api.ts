import { systemAdminReferralsCoreApi } from './system-admin-referrals-core.api';
import { systemAdminReferralsGovernanceApi } from './system-admin-referrals-governance.api';
import { systemAdminReferralsOperationsApi } from './system-admin-referrals-operations.api';
import { systemAdminReferralsInfraApi } from './system-admin-referrals-infra.api';

export * from './system-admin-referrals-core.api';
export * from './system-admin-referrals-governance.api';
export * from './system-admin-referrals-operations.api';
export * from './system-admin-referrals-infra.api';

export const systemAdminReferralsApi = {
  ...systemAdminReferralsCoreApi,
  ...systemAdminReferralsGovernanceApi,
  ...systemAdminReferralsOperationsApi,
  ...systemAdminReferralsInfraApi,
};
