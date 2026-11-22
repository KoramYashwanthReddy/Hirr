import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useCompanyVerifications } from '../hooks/useCompanyVerifications';
import {
  VerificationQueueHeaderSection,
  SystemAdminVerificationQueueSection,
  SystemAdminFooterSection,
} from '../sections';
import { VerificationStatsSection } from '../components/verification';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminVerificationPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Company Verification Queue">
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
