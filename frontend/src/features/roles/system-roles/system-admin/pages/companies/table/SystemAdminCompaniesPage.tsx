import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminCompanies } from '../../../hooks/useSystemAdminCompanies';
import {
  CompaniesHeaderSection,
  CompaniesCountStatsSection,
  SystemAdminCompaniesSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const SystemAdminCompaniesPage: React.FC = () => {
  const navigate = useNavigate();
  const {
    companies,
    totalCount,
    totalPages,
    page,
    query,
    tierFilter,
    statusFilter,
    isLoading,
    setPage,
    setQuery,
    setTierFilter,
    setStatusFilter,
    refresh,
  } = useSystemAdminCompanies();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Companies Directory">
      <main className={systemAdminStyles.main}>
        <CompaniesHeaderSection
          totalCount={totalCount}
          isLoading={isLoading}
          onRefresh={refresh}
        />
        <CompaniesCountStatsSection
          totalCount={totalCount}
          filteredCount={companies.length}
          verifiedCount={companies.filter((c) => c.verificationStatus === 'VERIFIED' || c.verificationStatus === 'APPROVED').length}
          pendingCount={companies.filter((c) => ['PENDING', 'SUBMITTED', 'UNDER_VERIFICATION'].includes(c.verificationStatus)).length}
          isLoading={isLoading}
        />
        <SystemAdminCompaniesSection
          companies={companies}
          totalCount={totalCount}
          page={page}
          totalPages={totalPages}
          query={query}
          tierFilter={tierFilter}
          statusFilter={statusFilter}
          isLoading={isLoading}
          onSearch={setQuery}
          onTierFilter={setTierFilter}
          onStatusFilter={setStatusFilter}
          onPageChange={setPage}
          onSelectCompany={(c) => navigate(`/system-admin/companies/${c.id}`)}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
