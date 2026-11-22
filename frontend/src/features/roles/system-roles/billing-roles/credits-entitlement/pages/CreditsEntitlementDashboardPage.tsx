import React, { useState } from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { useCreditsEntitlement } from '../hooks/useCreditsEntitlement';
import {
  CreditsEntitlementHeader,
  CreditsEntitlementSubNav,
  EnterpriseCreditPoolsCard,
  ReferralRewardEscrowMonitor,
  CreditGrantAdjustmentPanel,
  CreditsEntitlementFooter,
} from '../components';

export const CreditsEntitlementDashboardPage: React.FC = () => {
  const { metrics, isSyncing, syncTelemetry, grantCredits } = useCreditsEntitlement();
  const [activeTab, setActiveTab] = useState<'pools' | 'escrow' | 'adjustments'>('pools');

  return (
    <AdminConsoleLayout
      activeRole="CREDITS_ENTITLEMENT_SPECIALIST"
      pageTitle="Credits & Entitlement Specialist"
    >
      <div className="space-y-6">
        <CreditsEntitlementHeader
          metrics={metrics}
          isSyncing={isSyncing}
          onSync={syncTelemetry}
        />
        <CreditsEntitlementSubNav
          activeTab={activeTab}
          onTabChange={setActiveTab}
        />

        {activeTab === 'pools' && (
          <EnterpriseCreditPoolsCard pools={metrics.pools} />
        )}

        {activeTab === 'escrow' && (
          <ReferralRewardEscrowMonitor escrows={metrics.escrows} />
        )}

        {activeTab === 'adjustments' && (
          <CreditGrantAdjustmentPanel onGrant={grantCredits} />
        )}

        <CreditsEntitlementFooter
          totalCirculatingCredits={metrics.totalCirculatingCredits}
        />
      </div>
    </AdminConsoleLayout>
  );
};
