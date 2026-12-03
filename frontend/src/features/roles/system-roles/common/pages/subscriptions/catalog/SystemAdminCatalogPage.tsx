import React from 'react';
import { useSystemAdminCatalog } from '../../../../system-admin/hooks/useSystemAdminCatalog';
import { PlanCatalogMatrix } from '../../../../system-admin/components/subscriptions/PlanCatalogMatrix';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';

export interface SystemAdminCatalogPageProps {
  activeRole?: string;
}

export const SystemAdminCatalogPage: React.FC<SystemAdminCatalogPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { features, allFeatures, loading, error, categoryFilter, setCategoryFilter } = useSystemAdminCatalog();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Feature Catalog">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Platform Feature &amp; Capability Catalog</h1>
            <p className="text-xs text-slate-500 mt-0.5">Canonical registry of entitlements, quota types, and capability definitions.</p>
          </div>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading platform capabilities...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <PlanCatalogMatrix
            features={features}
            allFeatures={allFeatures}
            categoryFilter={categoryFilter}
            onCategoryChange={setCategoryFilter}
          />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemCatalogPage = SystemAdminCatalogPage;
