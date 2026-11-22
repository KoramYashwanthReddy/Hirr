import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminUsers } from '../../../hooks/useSystemAdminUsers';
import {
  UsersHeaderSection,
  UsersCountStatsSection,
  SystemAdminUsersSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const SystemAdminUsersPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Users Directory">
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
          onSelectUser={(u) => navigate(`/system-admin/users/${u.id}`)}
        />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
