import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useCompanyVerifications } from '../../system-admin/hooks/useCompanyVerifications';
import {
  VerificationQueueHeaderSection,
  SystemAdminVerificationQueueSection,
  SystemAdminFooterSection,
} from '../../system-admin/sections';
import { VerificationStatsSection } from '../../system-admin/components/verification';
import { AdminConsoleLayout } from '../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../system-admin/styles/system-admin.styles';

export interface SystemAdminVerificationPageProps {
  activeRole?: string;
}

export const SystemAdminVerificationPage: React.FC<SystemAdminVerificationPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const navigate = useNavigate();
  const {
    verifications,
    totalElements,
    totalPages,
    page,
    search,
    statusFilter,
    riskFilter,
    isLoading,
    pendingCount,
    highRiskCount,
    setPage,
    setSearch,
    setStatusFilter,
    setRiskFilter,
    refresh,
  } = useCompanyVerifications();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Company Verification Queue">
      <main className={systemAdminStyles.main}>
        <VerificationQueueHeaderSection
          totalItems={totalElements}
          isLoading={isLoading}
          onRefresh={refresh}
        />
        <VerificationStatsSection
          totalCount={totalElements}
          pendingCount={pendingCount}
          highRiskCount={highRiskCount}
          filteredCount={verifications.length}
          isLoading={isLoading}
        />
        <SystemAdminVerificationQueueSection
          items={verifications}
          totalElements={totalElements}
          page={page}
          totalPages={totalPages}
          search={search}
          statusFilter={statusFilter}
          riskFilter={riskFilter}
          isLoading={isLoading}
          onSearchChange={setSearch}
          onStatusChange={setStatusFilter}
          onRiskChange={setRiskFilter}
          onPageChange={setPage}
          onSelectVerification={(v) => navigate(`/system-admin/verification/${v.companyId}`)}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemVerificationPage = SystemAdminVerificationPage;
