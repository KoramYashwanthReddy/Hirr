import React from 'react';
import { useSystemAdminAudit } from '../../system-admin/hooks/useSystemAdminAudit';
import { AuditHeaderSection, AuditLogsListSection, SystemAdminFooterSection } from '../../system-admin/sections';
import { AuditStatsSection, AuditLogDetailsModal } from '../../system-admin/components/audit';
import { AdminConsoleLayout } from '../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../system-admin/styles/system-admin.styles';

export interface SystemAdminAuditLogsPageProps {
  activeRole?: string;
}

export const SystemAdminAuditLogsPage: React.FC<SystemAdminAuditLogsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    logs, stats, verification, isVerifying, isLoading, totalElements,
    totalPages, page, query, typeFilter, actionFilter, selectedLog,
    setSelectedLog, setPage, setQuery, setTypeFilter, setActionFilter,
    verifyChain, exportAuditData, refresh,
  } = useSystemAdminAudit();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Audit Logs">
      <main className={systemAdminStyles.main}>
        <AuditHeaderSection totalLogs={totalElements} isLoading={isLoading} onRefresh={refresh} />
        <AuditStatsSection
          stats={stats} verification={verification} isVerifying={isVerifying}
          onVerify={verifyChain} isLoading={isLoading}
        />
        <AuditLogsListSection
          logs={logs} totalElements={totalElements} page={page} totalPages={totalPages}
          search={query} typeFilter={typeFilter} actionFilter={actionFilter} isLoading={isLoading}
          onSearchChange={setQuery} onTypeChange={setTypeFilter} onActionChange={setActionFilter}
          onPageChange={setPage} onExport={exportAuditData} onSelectLog={setSelectedLog}
        />
        <AuditLogDetailsModal log={selectedLog} onClose={() => setSelectedLog(null)} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAuditLogsPage = SystemAdminAuditLogsPage;
