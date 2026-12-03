import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityPrivacyPanel } from '../../../system-admin/components/security';
import { useSecurityPrivacy } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityPrivacyPageProps {
  activeRole?: string;
}

export const SystemAdminSecurityPrivacyPage: React.FC<SystemAdminSecurityPrivacyPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { summary, requests, loading, refresh, submitRequest, previewDeletion } = useSecurityPrivacy();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Privacy & DSAR">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Data Privacy &amp; Subject Rights (DSAR)
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              GDPR &amp; CCPA right-to-be-forgotten lifecycle, deletion previews, and data retention policies
            </p>
          </div>
          <button
            type="button"
            onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        <SecurityPrivacyPanel
          summary={summary}
          requests={requests}
          loading={loading}
          onSubmitRequest={submitRequest}
          onPreviewDeletion={previewDeletion}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityPrivacyPage = SystemAdminSecurityPrivacyPage;
