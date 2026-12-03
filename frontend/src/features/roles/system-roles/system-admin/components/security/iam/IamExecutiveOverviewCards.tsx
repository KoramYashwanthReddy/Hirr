import React from 'react';
import { Activity, KeyRound, ShieldAlert, ShieldCheck, Users } from 'lucide-react';
import type { DataAvailability, ExecutiveOverview } from '../../../types/iam-admin.types';

interface Props {
  executive: ExecutiveOverview;
}

const AvailabilityBadge: React.FC<{ availability: DataAvailability }> = ({ availability }) => {
  const style =
    availability === 'AVAILABLE'
      ? 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800'
      : availability === 'UNVERIFIED'
        ? 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/40 dark:text-amber-300 dark:border-amber-800'
        : 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/40 dark:text-rose-300 dark:border-rose-800';
  return (
    <span className={`inline-flex items-center rounded-full border px-2 py-0.5 text-[10px] font-semibold ${style}`}>
      {availability}
    </span>
  );
};

export const IamExecutiveOverviewCards: React.FC<Props> = ({ executive }) => {
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <article className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-500">Total Identities</span>
            <Users className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            {executive.totalIdentities.toLocaleString()}
          </p>
          <div className="mt-2 flex flex-wrap gap-1.5 text-[11px] text-slate-600 dark:text-slate-300">
            {executive.accountStatusDistribution.map((s) => (
              <span key={s.status} className="rounded bg-slate-100 px-1.5 py-0.5 dark:bg-slate-800">
                {s.status}: {s.count}
              </span>
            ))}
          </div>
        </article>

        <article className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-500">Role &amp; Permission Inventory</span>
            <ShieldCheck className="h-4 w-4 text-indigo-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            {executive.persistedCanonicalRoleCount} canonical
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {executive.systemRoleEnumCount} core + {executive.companyRoleEnumCount} company enums ·{' '}
            {executive.protectedRoleCount} protected · {executive.permissionInventoryCount} perms
          </p>
        </article>

        <article className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-medium text-slate-500">Role Assignments &amp; PAM</span>
            <AvailabilityBadge availability={executive.assignmentAvailability} />
          </div>
          <p className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            {executive.activeAssignments} active
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Expired: {executive.expiredAssignments} · Revoked: {executive.revokedAssignments} · PAM sessions:{' '}
            {executive.activePrivilegedSessions} ({executive.pendingElevationRequests} pending)
          </p>
        </article>

        <article className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-medium text-slate-500">Governance, Risk &amp; Compliance</span>
            <AvailabilityBadge availability={executive.riskAndComplianceAvailability} />
          </div>
          <p className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            {executive.pendingGovernanceApprovals} pending
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Open risks: {executive.openRiskFindings} ({executive.criticalRiskFindings} critical) · Controls:{' '}
            {executive.complianceControlsVerified} verified / {executive.complianceControlsUnverified} unverified
          </p>
        </article>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              Canonical Role Lifecycle Distribution
            </h3>
            <KeyRound className="h-4 w-4 text-slate-400" aria-hidden="true" />
          </div>
          <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
            {executive.canonicalRoleLifecycleDistribution.map((item) => (
              <div key={item.status} className="rounded-xl border border-slate-100 bg-slate-50 p-2.5 dark:border-slate-800 dark:bg-slate-800/60">
                <div className="text-[11px] font-medium text-slate-500">{item.status}</div>
                <div className="mt-0.5 text-lg font-bold text-slate-900 dark:text-white">{item.count}</div>
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              Recent Administrative Activity
            </h3>
            <Activity className="h-4 w-4 text-slate-400" aria-hidden="true" />
          </div>
          {executive.recentAdministrativeActivity.length === 0 ? (
            <div className="mt-3 flex items-center gap-2 rounded-xl border border-dashed border-slate-200 p-4 text-xs text-slate-500 dark:border-slate-700">
              <ShieldAlert className="h-4 w-4 text-slate-400" aria-hidden="true" />
              No Module 51 administrative activity recorded yet.
            </div>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 text-xs dark:divide-slate-800">
              {executive.recentAdministrativeActivity.slice(0, 6).map((act) => (
                <li key={act.eventCode} className="flex items-center justify-between gap-3 py-2">
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-slate-800 dark:text-slate-100">
                      {act.actionType} · {act.targetId}
                    </p>
                    <p className="truncate text-slate-500">
                      {act.actorIdMasked} ({act.actorRole}) — {act.reason}
                    </p>
                  </div>
                  <span className="shrink-0 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                    {act.outcome}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
};
