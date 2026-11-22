import React from 'react';
import { Building2, CheckCircle2, Clock, AlertTriangle, ExternalLink } from 'lucide-react';
import { RecentCompanyItem } from '../../../types/system-admin.types';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface RecentCompaniesTableProps {
  companies?: RecentCompanyItem[];
  onInspectCompany?: (companyId: string) => void;
}

export const RecentCompaniesTable: React.FC<RecentCompaniesTableProps> = ({ companies, onInspectCompany }) => {
  const list = companies ?? [];

  const getTierBadge = (tier: RecentCompanyItem['tier']) => {
    switch (tier) {
      case 'ENTERPRISE':
        return 'bg-purple-100 text-purple-900 border-purple-300';
      case 'GROWTH':
        return 'bg-blue-100 text-blue-900 border-blue-300';
      default:
        return 'bg-slate-100 text-slate-800 border-slate-300';
    }
  };

  const getStatusBadge = (status: RecentCompanyItem['verificationStatus']) => {
    switch (status) {
      case 'VERIFIED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900 border border-emerald-300">
            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-700" />
            <span>Verified</span>
          </span>
        );
      case 'PENDING':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900 border border-amber-300">
            <Clock className="w-3.5 h-3.5 text-amber-700" />
            <span>Pending Review</span>
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold bg-rose-100 text-rose-900 border border-rose-300">
            <AlertTriangle className="w-3.5 h-3.5 text-rose-700" />
            <span>Action Required</span>
          </span>
        );
    }
  };

  return (
    <div className={systemAdminStyles.card}>
      <div className={systemAdminStyles.cardHeader}>
        <div>
          <h2 className={systemAdminStyles.cardTitle}>
            <Building2 className="w-4 h-4 text-sky-600" />
            <span>Recent Companies &amp; Tenant Workspaces</span>
          </h2>
          <p className={systemAdminStyles.cardSubtitle}>
            Recently onboarded employer organizations, compliance verification state, and team size
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50 border-y border-slate-200">
              <th className={systemAdminStyles.tableHeader}>Company &amp; Domain</th>
              <th className={systemAdminStyles.tableHeader}>Plan Tier</th>
              <th className={systemAdminStyles.tableHeader}>Verification Status</th>
              <th className={systemAdminStyles.tableHeader}>Team Members</th>
              <th className={systemAdminStyles.tableHeader}>Active Jobs</th>
              <th className={systemAdminStyles.tableHeader}>Onboarded</th>
              <th className={`${systemAdminStyles.tableHeader} text-right`}>Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {list.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-8 text-center text-xs font-semibold text-slate-500">
                  No company tenant workspaces onboarded yet.
                </td>
              </tr>
            ) : (
              list.map((c) => (
                <tr key={c.id} className="hover:bg-slate-50 transition-colors">
                  <td className={systemAdminStyles.tableCell}>
                    <div className="font-bold text-slate-900 text-sm">{c.name}</div>
                    <div className="text-xs font-mono text-slate-500 mt-0.5">{c.domain}</div>
                  </td>
                  <td className={systemAdminStyles.tableCell}>
                    <span className={`inline-flex items-center px-2.5 py-0.5 rounded text-xs font-bold border ${getTierBadge(c.tier)}`}>
                      {c.tier}
                    </span>
                  </td>
                  <td className={systemAdminStyles.tableCell}>
                    {getStatusBadge(c.verificationStatus)}
                  </td>
                  <td className={`${systemAdminStyles.tableCell} font-semibold font-mono text-slate-800`}>
                    {c.membersCount} members
                  </td>
                  <td className={`${systemAdminStyles.tableCell} font-semibold font-mono text-slate-800`}>
                    {c.jobsCount} jobs
                  </td>
                  <td className={`${systemAdminStyles.tableCell} text-slate-600 font-mono text-xs font-medium`}>
                    {c.joinedAt}
                  </td>
                  <td className={`${systemAdminStyles.tableCell} text-right`}>
                    <button
                      type="button"
                      onClick={() => onInspectCompany?.(c.id)}
                      className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg text-xs font-bold text-sky-700 bg-sky-50 hover:bg-sky-100 border border-sky-200 transition-colors cursor-pointer"
                    >
                      <span>Inspect</span>
                      <ExternalLink className="w-3 h-3" />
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
