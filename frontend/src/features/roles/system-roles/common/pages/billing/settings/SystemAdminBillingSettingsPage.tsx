import React from 'react';
import { useSystemAdminBillingSettings } from '../../../../system-admin/hooks/useSystemAdminBillingSettings';
import { BillingSettingsFormSection } from '../../../../system-admin/components/billing/BillingSettingsFormSection';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { Settings, CheckCircle2 } from 'lucide-react';

export interface SystemAdminBillingSettingsPageProps {
  activeRole?: string;
}

export const SystemAdminBillingSettingsPage: React.FC<SystemAdminBillingSettingsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { settings, loading, saving, error, success, clearSuccess, saveSettings } =
    useSystemAdminBillingSettings();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Billing & Compliance Settings">
      <main className={systemAdminStyles.main}>
        {success && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{success}</span>
            </div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">
              Dismiss
            </button>
          </div>
        )}

        <div className="flex items-center gap-2.5">
          <Settings className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Billing & Statutory Settings</h1>
            <p className="text-xs text-slate-500 mt-0.5">Configure GSTIN, legal invoicing rules, and subscription recovery defaults.</p>
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading compliance parameters...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <BillingSettingsFormSection settings={settings} onSave={saveSettings} saving={saving} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemBillingSettingsPage = SystemAdminBillingSettingsPage;
