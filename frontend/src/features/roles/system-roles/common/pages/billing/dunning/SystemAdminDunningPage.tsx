import React, { useState } from 'react';
import { useSystemAdminDunning } from '../../../../system-admin/hooks/useSystemAdminDunning';
import { DunningMetricsSection } from '../../../../system-admin/components/billing/dunning/DunningMetricsSection';
import { DunningCasesTable } from '../../../../system-admin/components/billing/dunning/DunningCasesTable';
import { DunningActionModal } from '../../../../system-admin/components/billing/dunning/DunningActionModal';
import { DunningCaseItem } from '../../../../system-admin/types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminDunningPageProps {
  activeRole?: string;
}

export const SystemAdminDunningPage: React.FC<SystemAdminDunningPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    metrics,
    cases,
    loading,
    error,
    actionSuccess,
    clearActionSuccess,
    retryCase,
    rescheduleCase,
    closeCase,
    triggerSweep,
  } = useSystemAdminDunning();

  const [activeModalCase, setActiveModalCase] = useState<DunningCaseItem | null>(null);
  const [modalMode, setModalMode] = useState<'RESCHEDULE' | 'CLOSE' | null>(null);

  const handleOpenAction = (caseItem: DunningCaseItem, mode: 'RESCHEDULE' | 'CLOSE') => {
    setActiveModalCase(caseItem);
    setModalMode(mode);
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Dunning & Recoveries">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between animate-in fade-in">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{actionSuccess}</span>
            </div>
            <button
              type="button"
              onClick={clearActionSuccess}
              className="text-[11px] font-bold text-emerald-700 hover:underline cursor-pointer"
            >
              Dismiss
            </button>
          </div>
        )}

        <DunningMetricsSection metrics={metrics} onTriggerSweep={triggerSweep} />

        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading dunning cases & recovery telemetry...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <DunningCasesTable cases={cases} onRetry={retryCase} onOpenAction={handleOpenAction} />
        )}

        <SystemAdminFooterSection />
      </main>

      <DunningActionModal
        caseItem={activeModalCase}
        mode={modalMode}
        onClose={() => setModalMode(null)}
        onConfirmReschedule={rescheduleCase}
        onConfirmClose={closeCase}
      />
    </AdminConsoleLayout>
  );
};

export const SystemDunningPage = SystemAdminDunningPage;
