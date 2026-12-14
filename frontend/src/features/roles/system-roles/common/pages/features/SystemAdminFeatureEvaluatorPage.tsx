import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { DiagnosticSimulatorForm } from '../../../system-admin/components/features/evaluator/DiagnosticSimulatorForm';
import { EvaluationResultCard } from '../../../system-admin/components/features/evaluator/EvaluationResultCard';
import { useFeatureEvaluator } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { Cpu } from 'lucide-react';

export interface SystemAdminFeatureEvaluatorPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureEvaluatorPage: React.FC<SystemAdminFeatureEvaluatorPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { evaluating, result, features, environments, error, evaluate } = useFeatureEvaluator();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Evaluation Simulator">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900 flex items-center gap-2">
              <Cpu className="w-5 h-5 text-indigo-600" />
              Runtime Diagnostic Simulator
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Execute real-time flag evaluation against simulated tenant contexts, targeting rules, and attributes
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7">
            <DiagnosticSimulatorForm
              onEvaluate={evaluate}
              evaluating={evaluating}
              features={features}
              environments={environments}
            />
          </div>
          <div className="lg:col-span-5">
            <EvaluationResultCard result={result} error={error} />
          </div>
        </div>

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureEvaluatorPage = SystemAdminFeatureEvaluatorPage;
