import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationCatalogTable } from '../../../system-admin/components/integrations/IntegrationCatalogTable';
import { useSystemAdminIntegrationCatalog } from '../../../system-admin/hooks/useSystemAdminIntegrationCatalog';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationCatalogPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationCatalogPage: React.FC<SystemAdminIntegrationCatalogPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    providers,
    categories,
    selectedCategory,
    setSelectedCategory,
    searchTerm,
    setSearchTerm,
    loading,
    refresh,
  } = useSystemAdminIntegrationCatalog();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Connector Catalog & Registry">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Connector Catalog
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Available platform connectors, authentication protocols, and lifecycle definitions
            </p>
          </div>
          <button
            type="button"
            onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        <IntegrationCatalogTable
          providers={providers}
          categories={categories}
          selectedCategory={selectedCategory}
          onSelectCategory={setSelectedCategory}
          searchTerm={searchTerm}
          onSearchChange={setSearchTerm}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationCatalogPage = SystemAdminIntegrationCatalogPage;
