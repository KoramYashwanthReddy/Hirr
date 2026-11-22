import React from 'react';
import { useFinanceAdmin } from '../hooks/useFinanceAdmin';
import { FinanceAdminHeader } from '../components/FinanceAdminHeader';
import { FinancialLedgerOverview } from '../components/FinancialLedgerOverview';
import { RefundApprovalQueue } from '../components/RefundApprovalQueue';
import { BillingTransactionsTable } from '../components/BillingTransactionsTable';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { financeAdminStyles } from '../styles/finance-admin.styles';

export const FinanceAdminDashboardPage: React.FC = () => {
  const {
    data,
    isLoading,
    isExecuting,
    refreshFinanceData,
    adjudicateRefund,
    runReconciliation,
  } = useFinanceAdmin();

  return (
    <AdminConsoleLayout activeRole="FINANCE_ADMIN" pageTitle="Finance Admin">
      <div className={financeAdminStyles.main}>
        <FinanceAdminHeader
          data={data}
          isLoading={isLoading}
          onRefresh={refreshFinanceData}
          onReconcile={runReconciliation}
          isExecuting={isExecuting}
        />

        <FinancialLedgerOverview
          credits={data.credits}
          slaPenalty={data.slaBreachPenaltyExposure}
        />

        <RefundApprovalQueue
          refunds={data.refundApprovals}
          isExecuting={isExecuting}
          onAdjudicate={adjudicateRefund}
        />

        <BillingTransactionsTable transactions={data.recentTransactions} />
      </div>
    </AdminConsoleLayout>
  );
};
