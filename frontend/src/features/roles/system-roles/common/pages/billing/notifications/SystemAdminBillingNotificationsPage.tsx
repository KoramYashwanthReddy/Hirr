import React from 'react';
import { useSystemAdminBillingNotifications } from '../../../../system-admin/hooks/useSystemAdminBillingNotifications';
import { BillingNotificationsTable } from '../../../../system-admin/components/billing/BillingNotificationsTable';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { Mail, Search, CheckCircle2, AlertOctagon } from 'lucide-react';

export interface SystemAdminBillingNotificationsPageProps {
  activeRole?: string;
}

export const SystemAdminBillingNotificationsPage: React.FC<SystemAdminBillingNotificationsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { stats, notifications, loading, error, statusFilter, setStatusFilter, search, setSearch, retrying, handleRetry } =
    useSystemAdminBillingNotifications();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Billing Notifications">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <Mail className="w-5 h-5 text-blue-600" />
            <div>
              <h1 className="text-xl font-bold text-slate-900 tracking-tight">Billing Notifications Ledger</h1>
              <p className="text-xs text-slate-500 mt-0.5">Automated delivery audit for invoices, payment receipts, and dunning alerts.</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <div className="relative w-48">
              <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search recipient..."
                className="w-full pl-8 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-white"
              />
            </div>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="px-2.5 py-1.5 text-xs rounded-xl border border-slate-200 bg-white cursor-pointer"
            >
              <option value="ALL">All Statuses</option>
              <option value="DELIVERED">Delivered</option>
              <option value="FAILED">Failed</option>
            </select>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3">
          <div className="p-3.5 rounded-xl bg-white border border-slate-200 flex items-center justify-between">
            <span className="text-xs text-slate-500">Total Dispatched</span>
            <span className="text-lg font-bold text-slate-900">{stats.totalSent}</span>
          </div>
          <div className="p-3.5 rounded-xl bg-emerald-50/60 border border-emerald-100 flex items-center justify-between">
            <span className="text-xs text-emerald-800 flex items-center gap-1.5"><CheckCircle2 className="w-4 h-4 text-emerald-600" />Delivered</span>
            <span className="text-lg font-bold text-emerald-900">{stats.delivered}</span>
          </div>
          <div className="p-3.5 rounded-xl bg-rose-50/60 border border-rose-100 flex items-center justify-between">
            <span className="text-xs text-rose-800 flex items-center gap-1.5"><AlertOctagon className="w-4 h-4 text-rose-600" />Failed / Quarantine</span>
            <span className="text-lg font-bold text-rose-900">{stats.failed}</span>
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading email dispatch ledger...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <BillingNotificationsTable notifications={notifications} onRetry={handleRetry} retryingId={retrying} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemBillingNotificationsPage = SystemAdminBillingNotificationsPage;
