import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationRuleBuilderForm } from '../../../system-admin/components/automations/builder/AutomationRuleBuilderForm';
import { useAutomationBuilder } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminAutomationBuilderPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationBuilderPage: React.FC<SystemAdminAutomationBuilderPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { saving, validating, validationResult, validate, save } = useAutomationBuilder();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Rule Builder">
      <main className={systemAdminStyles.main}>
        <div>
          <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
            Declarative Automation Rule Studio
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Author event-driven automation rules with condition predicates and side-effect action chains
          </p>
        </div>

        <AutomationRuleBuilderForm
          onSave={save}
          onValidate={validate}
          saving={saving}
          validating={validating}
          validationResult={validationResult}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationBuilderPage = SystemAdminAutomationBuilderPage;
