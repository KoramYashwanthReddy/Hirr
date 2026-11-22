import React from 'react';
import { useSystemAdminCatalog } from '../../../hooks/useSystemAdminCatalog';
import { PlanCatalogMatrix } from '../../../components/subscriptions/PlanCatalogMatrix';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../sections';

export const SystemAdminCatalogPage: React.FC = () => {
  const { features, allFeatures, loading, error, categoryFilter, setCategoryFilter } = useSystemAdminCatalog();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Feature Catalog">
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
