import React, { useState } from 'react';
import { useRefundDisputes } from '../hooks/useRefundDisputes';
import {
  RefundDisputesHeader,
  RefundDisputesSubNav,
  ActiveChargebacksTable,
  RefundApprovalWorkflowCard,
  DisputeEvidenceSubmissionPanel,
  RefundDisputesFooter,
} from '../components';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { refundDisputesStyles } from '../styles/refund-disputes.styles';

export const RefundDisputesDashboardPage: React.FC = () => {
  const { metrics, isLoading, isExecuting, refreshMetrics, handleApproveRefund } =
    useRefundDisputes();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout
      activeRole="REFUND_DISPUTE_SPECIALIST"
      pageTitle="Refunds & Disputes Specialist"
    >
      <div className={refundDisputesStyles.main}>
        <RefundDisputesHeader
          metrics={metrics}
          isLoading={isLoading}
          onRefresh={refreshMetrics}
        />

        <RefundDisputesSubNav activeTab={activeTab} onSelectTab={setActiveTab} />

        {(activeTab === 'all' || activeTab === 'disputes') && (
          <ActiveChargebacksTable disputes={metrics.disputes} />
        )}

        {(activeTab === 'all' || activeTab === 'refunds') && (
          <RefundApprovalWorkflowCard
            approvals={metrics.refundApprovals}
            isExecuting={isExecuting}
            onApproveRefund={handleApproveRefund}
          />
        )}

        {(activeTab === 'all' || activeTab === 'evidence') && (
          <DisputeEvidenceSubmissionPanel />
        )}

        <RefundDisputesFooter />
      </div>
    </AdminConsoleLayout>
  );
};
