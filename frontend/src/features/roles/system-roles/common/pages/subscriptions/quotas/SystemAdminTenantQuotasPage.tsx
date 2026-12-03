import React, { useState } from 'react';
import { useSystemAdminTenantQuotas } from '../../../../system-admin/hooks/useSystemAdminTenantQuotas';
import { TenantQuotasTable } from '../../../../system-admin/components/subscriptions/TenantQuotasTable';
import { AdjustQuotaModal } from '../../../../system-admin/components/subscriptions/AdjustQuotaModal';
import { TenantQuotaItem } from '../../../../system-admin/types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { Sliders, Search, CheckCircle2 } from 'lucide-react';

export interface SystemAdminTenantQuotasPageProps {
  activeRole?: string;
}

export const SystemAdminTenantQuotasPage: React.FC<SystemAdminTenantQuotasPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { quotas, totalCount, loading, error, actionSuccess, clearActionSuccess, search, setSearch, adjustQuota } =
    useSystemAdminTenantQuotas();
  const [selectedItem, setSelectedItem] = useState<TenantQuotaItem | null>(null);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Tenant Quotas & Entitlements">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <span className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600" />{actionSuccess}</span>
            <button type="button" onClick={clearActionSuccess} className="font-bold underline">Dismiss</button>
          </div>
        )}

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <Sliders className="w-5 h-5 text-blue-600" />
            <div>
              <h1 className="text-xl font-bold text-slate-900 tracking-tight">Tenant Usage & Platform Quotas</h1>
              <p className="text-xs text-slate-500 mt-0.5">Live resource consumption, plan quota enforcement, and tier adjustments.</p>
            </div>
          </div>
          <div className="relative w-full sm:w-64">
            <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search tenant or tier..."
              className="w-full pl-8 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-white"
            />
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading tenant platform quotas...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <TenantQuotasTable quotas={quotas} onOpenAdjust={setSelectedItem} />
        )}

        <SystemAdminFooterSection />
      </main>

      <AdjustQuotaModal quotaItem={selectedItem} onClose={() => setSelectedItem(null)} onConfirm={adjustQuota} />
    </AdminConsoleLayout>
  );
};

export const SystemTenantQuotasPage = SystemAdminTenantQuotasPage;
