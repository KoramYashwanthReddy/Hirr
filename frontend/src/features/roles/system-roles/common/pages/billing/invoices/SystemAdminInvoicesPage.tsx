import React, { useState } from 'react';
import { useSystemAdminInvoices } from '../../../../system-admin/hooks/useSystemAdminInvoices';
import { InvoiceMetricsSection } from '../../../../system-admin/components/billing/InvoiceMetricsSection';
import { InvoiceFilterToolbar } from '../../../../system-admin/components/billing/InvoiceFilterToolbar';
import { InvoicesTable } from '../../../../system-admin/components/billing/InvoicesTable';
import { InvoiceDetailDrawer } from '../../../../system-admin/components/billing/InvoiceDetailDrawer';
import { VoidInvoiceModal } from '../../../../system-admin/components/billing/VoidInvoiceModal';
import { InvoiceItem } from '../../../../system-admin/types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminInvoicesPageProps {
  activeRole?: string;
}

export const SystemAdminInvoicesPage: React.FC<SystemAdminInvoicesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    metrics, invoices, selectedInvoice, setSelectedInvoice, statusFilter,
    setStatusFilter, paymentStatusFilter, setPaymentStatusFilter, search,
    setSearch, loading, error, actionSuccess, clearActionSuccess, voidInvoice, resendInvoice,
  } = useSystemAdminInvoices();
  const [voidTarget, setVoidTarget] = useState<InvoiceItem | null>(null);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Invoices & AR">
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
        <InvoiceMetricsSection metrics={metrics} />
        <InvoiceFilterToolbar
          statusFilter={statusFilter} onStatusChange={setStatusFilter}
          paymentStatusFilter={paymentStatusFilter} onPaymentStatusChange={setPaymentStatusFilter}
          search={search} onSearchChange={setSearch} totalCount={invoices.length}
        />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading invoices ledger...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <InvoicesTable invoices={invoices} onSelect={setSelectedInvoice} />
        )}
        <SystemAdminFooterSection />
      </main>
      <InvoiceDetailDrawer invoice={selectedInvoice} onClose={() => setSelectedInvoice(null)} onOpenVoid={setVoidTarget} onResend={resendInvoice} />
      <VoidInvoiceModal invoice={voidTarget} onClose={() => setVoidTarget(null)} onConfirmVoid={voidInvoice} />
    </AdminConsoleLayout>
  );
};

export const SystemInvoicesPage = SystemAdminInvoicesPage;
