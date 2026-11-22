import React from 'react';
import { Users, CheckCircle2, Clock, AlertTriangle, Shield } from 'lucide-react';
import { RecentUserItem } from '../../../types/system-admin.types';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface RecentUsersTableProps {
  users?: RecentUserItem[];
  onManageUser?: (userId: string) => void;
}

export const RecentUsersTable: React.FC<RecentUsersTableProps> = ({ users, onManageUser }) => {
  const list = users ?? [];

  const getRoleBadge = (role: string) => {
    switch (role) {
      case 'COMPANY_ADMIN':
        return 'bg-indigo-100 text-indigo-900 border-indigo-300';
      case 'RECRUITER':
        return 'bg-sky-100 text-sky-900 border-sky-300';
      case 'HIRING_MANAGER':
        return 'bg-purple-100 text-purple-900 border-purple-300';
      default:
        return 'bg-slate-100 text-slate-800 border-slate-300';
    }
  };

  const getStatusBadge = (status: RecentUserItem['status']) => {
    switch (status) {
      case 'ACTIVE':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900 border border-emerald-300">
            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-700" />
            <span>Active</span>
          </span>
        );
      case 'PENDING_VERIFICATION':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900 border border-amber-300">
            <Clock className="w-3.5 h-3.5 text-amber-700" />
            <span>Pending Email</span>
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-rose-100 text-rose-900 border border-rose-300">
            <AlertTriangle className="w-3.5 h-3.5 text-rose-700" />
            <span>Suspended</span>
          </span>
        );
    }
  };

  return (
    <div className={systemAdminStyles.card}>
      <div className={systemAdminStyles.cardHeader}>
        <div>
          <h2 className={systemAdminStyles.cardTitle}>
            <Users className="w-4 h-4 text-sky-600" />
            <span>Recent Platform Users</span>
          </h2>
          <p className={systemAdminStyles.cardSubtitle}>
            Recently registered candidate, recruiter, and enterprise administrator accounts
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50 border-y border-slate-200">
              <th className={systemAdminStyles.tableHeader}>User &amp; Email</th>
              <th className={systemAdminStyles.tableHeader}>Assigned Role</th>
              <th className={systemAdminStyles.tableHeader}>Organization</th>
              <th className={systemAdminStyles.tableHeader}>Status</th>
              <th className={systemAdminStyles.tableHeader}>Registered</th>
              <th className={`${systemAdminStyles.tableHeader} text-right`}>Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {list.length === 0 ? (
              <tr>
                <td colSpan={6} className="py-8 text-center text-xs font-semibold text-slate-500">
                  No recently registered platform users found.
                </td>
              </tr>
            ) : (
              list.map((u) => (
                <tr key={u.id} className="hover:bg-slate-50 transition-colors">
                  <td className={systemAdminStyles.tableCell}>
                    <div className="font-bold text-slate-900 text-sm">{u.name}</div>
                    <div className="text-xs font-mono text-slate-500 mt-0.5">{u.email}</div>
                  </td>
                  <td className={systemAdminStyles.tableCell}>
                    <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded text-xs font-bold border ${getRoleBadge(u.role)}`}>
                      <Shield className="w-3 h-3" />
                      <span>{u.role}</span>
                    </span>
                  </td>
                  <td className={`${systemAdminStyles.tableCell} font-semibold text-slate-800 text-xs`}>
                    {u.companyName ?? <span className="text-slate-500 italic font-normal">Independent Candidate</span>}
                  </td>
                  <td className={systemAdminStyles.tableCell}>
                    {getStatusBadge(u.status)}
                  </td>
                  <td className={`${systemAdminStyles.tableCell} text-slate-600 font-mono text-xs font-medium`}>
                    {u.createdAt}
                  </td>
                  <td className={`${systemAdminStyles.tableCell} text-right`}>
                    <button
                      type="button"
                      onClick={() => onManageUser?.(u.id)}
                      className="inline-flex items-center px-3 py-1.5 rounded-lg text-xs font-bold text-slate-700 bg-slate-100 hover:bg-slate-200 border border-slate-300 transition-colors cursor-pointer"
                    >
                      Manage
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
