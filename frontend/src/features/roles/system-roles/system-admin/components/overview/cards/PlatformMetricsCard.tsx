import React from 'react';
import { Users, Building2, ShieldAlert, Award, ArrowUpRight } from 'lucide-react';
import { SystemAdminDashboardMetrics } from '../../../types/system-admin.types';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface PlatformMetricsCardProps {
  metrics?: SystemAdminDashboardMetrics;
}

export const PlatformMetricsCard: React.FC<PlatformMetricsCardProps> = ({ metrics }) => {
  const totalUsers = (metrics?.totalUsersCount ?? 0).toLocaleString();
  const activeUsers = (metrics?.activeUsersCount ?? 0).toLocaleString();
  const newUsers = metrics?.newUsersThisMonth ?? 0;
  const totalCompanies = (metrics?.totalCompaniesCount ?? 0).toLocaleString();
  const verifiedCompanies = metrics?.verifiedCompaniesCount ?? 0;
  const pendingVerifications = metrics?.pendingVerificationsCount ?? 0;
  const enterpriseSubs = metrics?.enterpriseSubscriptionsCount ?? 0;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {/* Users Count Card */}
      <div className={systemAdminStyles.card}>
        <div className="flex items-center justify-between">
          <span className="text-xs font-bold text-slate-600 uppercase tracking-wider">
            Total Users
          </span>
          <div className="p-2.5 rounded-xl bg-sky-50 text-sky-600 border border-sky-100">
            <Users className="w-4 h-4" />
          </div>
        </div>
        <div className="mt-3 flex items-baseline gap-2">
          <span className="text-3xl font-bold font-display text-slate-900 tracking-tight">
            {totalUsers}
          </span>
          <span className="inline-flex items-center text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-200 px-1.5 py-0.5 rounded">
            <ArrowUpRight className="w-3 h-3 mr-0.5" />
            <span>+{newUsers}/mo</span>
          </span>
        </div>
        <p className="text-xs font-medium text-slate-600 mt-2">
          {activeUsers} active candidate &amp; recruiter accounts
        </p>
      </div>

      {/* Companies Count Card */}
      <div className={systemAdminStyles.card}>
        <div className="flex items-center justify-between">
          <span className="text-xs font-bold text-slate-600 uppercase tracking-wider">
            Registered Companies
          </span>
          <div className="p-2.5 rounded-xl bg-indigo-50 text-indigo-600 border border-indigo-100">
            <Building2 className="w-4 h-4" />
          </div>
        </div>
        <div className="mt-3 flex items-baseline gap-2">
          <span className="text-3xl font-bold font-display text-slate-900 tracking-tight">
            {totalCompanies}
          </span>
          <span className="inline-flex items-center text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-200 px-1.5 py-0.5 rounded">
            <ArrowUpRight className="w-3 h-3 mr-0.5" />
            <span>{verifiedCompanies} verified</span>
          </span>
        </div>
        <p className="text-xs font-medium text-slate-600 mt-2">
          Multi-tenant employer &amp; staffing accounts
        </p>
      </div>

      {/* Pending Verifications Card */}
      <div className={systemAdminStyles.card}>
        <div className="flex items-center justify-between">
          <span className="text-xs font-bold text-slate-600 uppercase tracking-wider">
            Pending Verification
          </span>
          <div className="p-2.5 rounded-xl bg-amber-50 text-amber-600 border border-amber-100">
            <ShieldAlert className="w-4 h-4" />
          </div>
        </div>
        <div className="mt-3 flex items-baseline gap-2">
          <span className="text-3xl font-bold font-display text-slate-900 tracking-tight">
            {pendingVerifications}
          </span>
          <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-bold bg-amber-100 text-amber-900 border border-amber-300">
            Action Queue
          </span>
        </div>
        <p className="text-xs font-medium text-slate-600 mt-2">
          Employer documents awaiting compliance approval
        </p>
      </div>

      {/* Enterprise Subscriptions Card */}
      <div className={systemAdminStyles.card}>
        <div className="flex items-center justify-between">
          <span className="text-xs font-bold text-slate-600 uppercase tracking-wider">
            Enterprise Subscriptions
          </span>
          <div className="p-2.5 rounded-xl bg-purple-50 text-purple-600 border border-purple-100">
            <Award className="w-4 h-4" />
          </div>
        </div>
        <div className="mt-3 flex items-baseline gap-2">
          <span className="text-3xl font-bold font-display text-slate-900 tracking-tight">
            {enterpriseSubs}
          </span>
          <span className="inline-flex items-center text-xs font-bold text-purple-800 bg-purple-100 border border-purple-300 px-2 py-0.5 rounded">
            Paid Tiers
          </span>
        </div>
        <p className="text-xs font-medium text-slate-600 mt-2">
          Scale &amp; enterprise contracted tenant workspaces
        </p>
      </div>
    </div>
  );
};
