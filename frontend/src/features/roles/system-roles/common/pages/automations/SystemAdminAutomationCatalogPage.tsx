import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationCatalogGrid } from '../../../system-admin/components/automations/catalog/AutomationCatalogGrid';
import { useAutomationCatalog } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminAutomationCatalogPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationCatalogPage: React.FC<SystemAdminAutomationCatalogPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { catalog, loading } = useAutomationCatalog();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Automation Catalog">
      <main className={systemAdminStyles.main}>
        <div>
          <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
            Event Triggers &amp; Action Registry Catalog
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Authoritative platform catalog of registered domain lifecycle triggers, supported action types, and execution scopes
          </p>
        </div>

        <AutomationCatalogGrid catalog={catalog} loading={loading} />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationCatalogPage = SystemAdminAutomationCatalogPage;
