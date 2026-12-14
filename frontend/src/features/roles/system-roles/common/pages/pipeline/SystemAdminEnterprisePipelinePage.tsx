import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { EnterpriseKanbanBoard } from '../../../../../../shared/pipeline/EnterpriseKanbanBoard';

export interface SystemAdminEnterprisePipelinePageProps {
  activeRole?: string;
}

export const SystemAdminEnterprisePipelinePage: React.FC<SystemAdminEnterprisePipelinePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Enterprise Kanban Pipeline">
    <main className={systemAdminStyles.main}>
      <div>
        <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
          Enterprise Workflow Kanban Pipeline
        </h1>
        <p className="text-xs text-slate-500 mt-1">
          Unified, role-scoped Kanban pipeline across verifications, feature rollouts, support tickets, and platform recruitment
        </p>
      </div>
      <EnterpriseKanbanBoard />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
