import React, { useState } from 'react';
import { useSystemAdminOverrides } from '../../../../system-admin/hooks/useSystemAdminOverrides';
import { CompanyOverridesTable } from '../../../../system-admin/components/subscriptions/CompanyOverridesTable';
import { CreateOverrideModal } from '../../../../system-admin/components/subscriptions/CreateOverrideModal';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminCompanyOverridesPageProps {
  activeRole?: string;
}

export const SystemAdminCompanyOverridesPage: React.FC<SystemAdminCompanyOverridesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { overrides, loading, error, actionSuccess, clearSuccess, removeOverride, addOverride } = useSystemAdminOverrides();
  const [modalOpen, setModalOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Company Overrides">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Tenant Plan Overrides &amp; Exemptions</h1>
          <p className="text-xs text-slate-500 mt-0.5">Apply custom enterprise overrides, beta entitlements, and quota expansions per company.</p>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading tenant overrides...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <CompanyOverridesTable
            overrides={overrides}
            onRemove={removeOverride}
            onOpenAddModal={() => setModalOpen(true)}
          />
        )}
        <CreateOverrideModal
          isOpen={modalOpen}
          onClose={() => setModalOpen(false)}
          onSubmit={addOverride}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemCompanyOverridesPage = SystemAdminCompanyOverridesPage;
