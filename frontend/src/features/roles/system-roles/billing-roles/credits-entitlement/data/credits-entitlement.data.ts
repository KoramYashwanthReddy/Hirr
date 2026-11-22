import { CreditsEntitlementMetrics } from '../types/credits-entitlement.types';

export const DEFAULT_CREDITS_ENTITLEMENT_METRICS: CreditsEntitlementMetrics = {
  totalCirculatingCredits: 4250000,
  escrowHeldCredits: 380000,
  allocatedEnterprisePools: 148,
  monthlyBurnRate: 620000,
  pools: [
    {
      id: 'pool-1',
      companyName: 'Acme Global Corp',
      planTier: 'Enterprise Scale',
      allocatedCredits: 500000,
      consumedCredits: 284000,
      remainingCredits: 216000,
      status: 'active',
    },
    {
      id: 'pool-2',
      companyName: 'Apex Innovations',
      planTier: 'Growth Team',
      allocatedCredits: 100000,
      consumedCredits: 92500,
      remainingCredits: 7500,
      status: 'warning',
    },
    {
      id: 'pool-3',
      companyName: 'Zenith Logistics',
      planTier: 'Growth Team',
      allocatedCredits: 75000,
      consumedCredits: 75000,
      remainingCredits: 0,
      status: 'exhausted',
    },
  ],
  escrows: [
    {
      id: 'escrow-101',
      referralId: 'REF-8891',
      candidateName: 'Marcus Vance',
      referrerCompany: 'Talent Scout Labs',
      escrowCredits: 25000,
      lockExpiryDate: '2026-12-05',
      status: 'locked',
    },
    {
      id: 'escrow-102',
      referralId: 'REF-8894',
      candidateName: 'Elena Rostova',
      referrerCompany: 'Apex Innovations',
      escrowCredits: 15000,
      lockExpiryDate: '2026-11-20',
      status: 'eligible',
    },
  ],
};
