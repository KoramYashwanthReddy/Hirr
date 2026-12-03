import React, { useState } from 'react';
import { useSystemAdminTransactions } from '../../../../system-admin/hooks/useSystemAdminTransactions';
import { TransactionMetricsSection } from '../../../../system-admin/components/billing/transactions/TransactionMetricsSection';
import { TransactionFilterToolbar } from '../../../../system-admin/components/billing/transactions/TransactionFilterToolbar';
import { TransactionsTable } from '../../../../system-admin/components/billing/transactions/TransactionsTable';
import { TransactionDetailDrawer } from '../../../../system-admin/components/billing/transactions/TransactionDetailDrawer';
import { RefundActionModal } from '../../../../system-admin/components/billing/transactions/RefundActionModal';
import { TransactionItem } from '../../../../system-admin/types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminTransactionsPageProps {
  activeRole?: string;
}

export const SystemAdminTransactionsPage: React.FC<SystemAdminTransactionsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    metrics, transactions, selectedTxn, setSelectedTxn, statusFilter,
    setStatusFilter, customerTypeFilter, setCustomerTypeFilter, providerFilter,
    setProviderFilter, search, setSearch, loading, error, actionSuccess,
    clearActionSuccess, processRefund,
  } = useSystemAdminTransactions();
  const [refundTargetTxn, setRefundTargetTxn] = useState<TransactionItem | null>(null);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Transactions & Refunds">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{actionSuccess}</span>
            </div>
            <button type="button" onClick={clearActionSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">
              Dismiss
            </button>
          </div>
        )}
        <TransactionMetricsSection metrics={metrics} />
        <TransactionFilterToolbar
          statusFilter={statusFilter} onStatusChange={setStatusFilter}
          customerTypeFilter={customerTypeFilter} onCustomerTypeChange={setCustomerTypeFilter}
          providerFilter={providerFilter} onProviderChange={setProviderFilter}
          search={search} onSearchChange={setSearch} totalCount={transactions.length}
        />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading transaction authorizations...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <TransactionsTable transactions={transactions} onSelect={setSelectedTxn} onInitiateRefund={setRefundTargetTxn} />
        )}
        <SystemAdminFooterSection />
      </main>
      <TransactionDetailDrawer txn={selectedTxn} onClose={() => setSelectedTxn(null)} onOpenRefund={setRefundTargetTxn} />
      <RefundActionModal txn={refundTargetTxn} onClose={() => setRefundTargetTxn(null)} onConfirmRefund={processRefund} />
    </AdminConsoleLayout>
  );
};

export const SystemTransactionsPage = SystemAdminTransactionsPage;
