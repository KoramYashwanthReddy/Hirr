import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { EnforcementWorkspaceSection } from '../../../system-admin/sections/security/EnforcementWorkspaceSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import type { EnforcementSectionTab } from '../../../system-admin/types/enforcement.types';

export interface SystemAdminDistributedEnforcementPageProps {
  activeRole?: string;
  initialTab?: EnforcementSectionTab;
}

export const SystemAdminDistributedEnforcementPage: React.FC<
  SystemAdminDistributedEnforcementPageProps
> = ({ activeRole = 'SYSTEM_ADMIN', initialTab = 'overview' }) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Distributed Policy Enforcement">
    <main className={systemAdminStyles.main}>
      <EnforcementWorkspaceSection initialTab={initialTab} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
