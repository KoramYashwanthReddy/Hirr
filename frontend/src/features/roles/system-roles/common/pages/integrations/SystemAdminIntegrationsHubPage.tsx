import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationHubWorkspaceSection } from '../../../system-admin/components/integrations/IntegrationHubWorkspaceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminIntegrationsHubPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationsHubPage: React.FC<SystemAdminIntegrationsHubPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Integrations & Infrastructure">
    <main className={systemAdminStyles.main}>
      <IntegrationHubWorkspaceSection />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);

export const SystemIntegrationsHubPage = SystemAdminIntegrationsHubPage;
