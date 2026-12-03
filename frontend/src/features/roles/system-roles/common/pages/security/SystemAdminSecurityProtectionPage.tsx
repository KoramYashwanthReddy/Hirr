import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityProtectionPanel } from '../../../system-admin/components/security';
import { useSecurityProtection } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityProtectionPageProps {
  activeRole?: string;
}

export const SystemAdminSecurityProtectionPage: React.FC<SystemAdminSecurityProtectionPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { health, keys, services, loading, refresh, rotateKey, rotateServiceKey, revokeService } = useSecurityProtection();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Key Management">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Encryption, Secrets &amp; Key Lifecycle
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Envelope encryption key rotations, JWT signing key registry, and machine-to-machine service identities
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

        <SecurityProtectionPanel
          health={health}
          keys={keys}
          services={services}
          loading={loading}
          onRotateKey={rotateKey}
          onRotateServiceKey={rotateServiceKey}
          onRevokeService={revokeService}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityProtectionPage = SystemAdminSecurityProtectionPage;
