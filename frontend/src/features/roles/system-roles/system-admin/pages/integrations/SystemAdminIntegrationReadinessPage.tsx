import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationReadinessAuditPanel } from '../../components/integrations/IntegrationReadinessAuditPanel';
import { useSystemAdminIntegrationInsights } from '../../hooks/useSystemAdminIntegrationInsights';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationReadinessPage: React.FC = () => {
  const { readiness, findings, runAudit, auditing, loading, refresh } =
    useSystemAdminIntegrationInsights();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Architecture Audit (Module 01)">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Readiness &amp; Architecture Audit
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Comprehensive baseline compliance check, tenant boundaries, and audit scoring
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Sync
          </button>
        </div>

        <IntegrationReadinessAuditPanel
          readiness={readiness}
          findings={findings}
          onRunAudit={runAudit}
          auditing={auditing}
          loading={loading}
        />
      </div>
    </AdminConsoleLayout>
  );
};
