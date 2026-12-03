import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminUsers } from '../../../system-admin/hooks/useSystemAdminUsers';
import {
  UsersHeaderSection,
  UsersCountStatsSection,
  SystemAdminUsersSection,
  SystemAdminFooterSection,
} from '../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemUsersPageProps {
  activeRole?: string;
  basePath?: string;
}

export const SystemUsersPage: React.FC<SystemUsersPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  basePath = '/system-admin/users',
}) => {
  const navigate = useNavigate();
  const {
    users,
    totalCount,
    totalPages,
    page,
    query,
    roleFilter,
    statusFilter,
    isLoading,
    setPage,
    setQuery,
    setRoleFilter,
    setStatusFilter,
    refresh,
  } = useSystemAdminUsers();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Users Directory">
      <main className={systemAdminStyles.main}>
        <UsersHeaderSection totalCount={totalCount} isLoading={isLoading} onRefresh={refresh} />
        <UsersCountStatsSection
          totalCount={totalCount}
          filteredCount={users.length}
          activeCount={users.filter((u) => u.status === 'ACTIVE').length}
          adminCount={users.filter((u) => u.role.includes('ADMIN') || u.role.includes('RECRUITER')).length}
          isLoading={isLoading}
        />
        <SystemAdminUsersSection
          users={users}
          totalCount={totalCount}
          page={page}
          totalPages={totalPages}
          query={query}
          roleFilter={roleFilter}
          statusFilter={statusFilter}
          isLoading={isLoading}
          onSearch={setQuery}
          onRoleFilter={setRoleFilter}
          onStatusFilter={setStatusFilter}
          onPageChange={setPage}
          onSelectUser={(u) => navigate(`${basePath}/${u.id}`)}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAdminUsersPage = SystemUsersPage;
