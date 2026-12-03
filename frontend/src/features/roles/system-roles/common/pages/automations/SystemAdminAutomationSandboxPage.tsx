import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationDryRunSandbox } from '../../../system-admin/components/automations/sandbox/AutomationDryRunSandbox';
import { useAutomationDryRun } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminAutomationSandboxPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationSandboxPage: React.FC<SystemAdminAutomationSandboxPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { running, result, runSimulation, clearResult } = useAutomationDryRun();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Dry-Run Sandbox">
      <main className={systemAdminStyles.main}>
        <div>
          <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
            Zero-Mutation Dry-Run Sandbox
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Safely test and simulate rule triggers against custom event payloads with 100% side-effect isolation
          </p>
        </div>

        <AutomationDryRunSandbox
          onRunSimulation={runSimulation}
          running={running}
          result={result}
          onClear={clearResult}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationSandboxPage = SystemAdminAutomationSandboxPage;
