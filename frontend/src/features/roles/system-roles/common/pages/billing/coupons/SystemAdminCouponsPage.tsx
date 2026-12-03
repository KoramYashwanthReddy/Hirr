import React, { useState } from 'react';
import { useSystemAdminCoupons } from '../../../../system-admin/hooks/useSystemAdminCoupons';
import { CouponMetricsSection } from '../../../../system-admin/components/billing/coupons/CouponMetricsSection';
import { CouponsTable } from '../../../../system-admin/components/billing/coupons/CouponsTable';
import { CreateCouponModal } from '../../../../system-admin/components/billing/coupons/CreateCouponModal';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminCouponsPageProps {
  activeRole?: string;
}

export const SystemAdminCouponsPage: React.FC<SystemAdminCouponsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    metrics, coupons, statusFilter, setStatusFilter, search, setSearch,
    loading, error, actionSuccess, clearActionSuccess, createCoupon,
    toggleCouponStatus, deleteCoupon,
  } = useSystemAdminCoupons();
  const [createModalOpen, setCreateModalOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Coupons & Discounts">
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
        <CouponMetricsSection metrics={metrics} onOpenCreate={() => setCreateModalOpen(true)} />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading promotional discounts registry...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <CouponsTable
            coupons={coupons} statusFilter={statusFilter} onStatusChange={setStatusFilter}
            search={search} onSearchChange={setSearch} onToggleStatus={toggleCouponStatus} onDelete={deleteCoupon}
          />
        )}
        <SystemAdminFooterSection />
      </main>
      <CreateCouponModal isOpen={createModalOpen} onClose={() => setCreateModalOpen(false)} onSubmit={createCoupon} />
    </AdminConsoleLayout>
  );
};

export const SystemCouponsPage = SystemAdminCouponsPage;
