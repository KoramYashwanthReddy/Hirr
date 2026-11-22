import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationCatalogTable } from '../../components/integrations/IntegrationCatalogTable';
import { useSystemAdminIntegrationCatalog } from '../../hooks/useSystemAdminIntegrationCatalog';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationCatalogPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Connector Catalog & Registry">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Connector Catalog
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Available platform connectors, authentication protocols, and lifecycle definitions
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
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
      </div>
    </AdminConsoleLayout>
  );
};
