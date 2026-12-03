import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminCompanies } from '../../../../system-admin/hooks/useSystemAdminCompanies';
import {
  CompaniesHeaderSection,
  CompaniesCountStatsSection,
  SystemAdminCompaniesSection,
  SystemAdminFooterSection,
} from '../../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';

export interface SystemAdminCompaniesPageProps {
  activeRole?: string;
}

export const SystemAdminCompaniesPage: React.FC<SystemAdminCompaniesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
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
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Companies Directory">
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

export const SystemCompaniesPage = SystemAdminCompaniesPage;
