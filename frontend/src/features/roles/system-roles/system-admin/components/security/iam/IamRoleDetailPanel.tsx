import React, { useState } from 'react';
import { GitCompare, History, Lock, Users, X } from 'lucide-react';
import type {
  AssignedIdentitySummary,
  PagedResult,
  RoleVersionComparison,
  SystemRoleDetailData,
} from '../../../types/iam-admin.types';

interface Props {
  detail: SystemRoleDetailData;
  identities: PagedResult<AssignedIdentitySummary> | null;
  comparison: RoleVersionComparison | null;
  readOnly: boolean;
  onClose: () => void;
  onCompare: (roleId: number, baseRev: number, targetRev: number) => void;
  onOpenClone: () => void;
  onOpenEdit: () => void;
  onOpenLifecycle: () => void;
}

export const IamRoleDetailPanel: React.FC<Props> = ({
  detail,
  identities,
  comparison,
  readOnly,
  onClose,
  onCompare,
  onOpenClone,
  onOpenEdit,
  onOpenLifecycle,
}) => {
  const { summary, assignmentStats, dependencies, permissions, impactPreview, versions, auditTimeline } = detail;
  const [baseRev, setBaseRev] = useState<number>(versions[1]?.revision ?? versions[0]?.revision ?? 1);
  const [targetRev, setTargetRev] = useState<number>(versions[0]?.revision ?? 1);
  const isProtected = summary.protectedRole || summary.reservedSystemRole;

  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900 space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-200 pb-4 dark:border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="font-mono text-base font-bold text-slate-900 dark:text-white">{summary.canonicalId}</h2>
            {isProtected && (
              <span className="inline-flex items-center gap-1 rounded-full bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                <Lock className="h-3 w-3" aria-hidden="true" />
                PROTECTED
              </span>
            )}
          </div>
          <p className="mt-1 text-xs text-slate-500">{summary.description}</p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {!readOnly && summary.id !== null && (
            <>
              <button
                type="button"
                onClick={onOpenClone}
                className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
              >
                Request Clone
              </button>
              <button
                type="button"
                disabled={isProtected}
                onClick={onOpenEdit}
                className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40 dark:border-slate-700 dark:text-slate-200"
              >
                Request Metadata Edit
              </button>
              <button
                type="button"
                disabled={isProtected}
                onClick={onOpenLifecycle}
                className="rounded-lg bg-slate-900 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-40 dark:bg-blue-600"
              >
                Request Lifecycle Change
              </button>
            </>
          )}
          <button
            type="button"
            onClick={onClose}
            aria-label="Close role details"
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      </div>

      <div className="grid gap-4 md:grid-cols-3 text-xs">
        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/50">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Impact Assessment</h3>
          <p className="mt-1 text-slate-600 dark:text-slate-300">{impactPreview.blockerReason}</p>
          <p className="mt-1 text-slate-500">
            Active assignments: {impactPreview.affectedActiveAssignments} · Dependent child roles:{' '}
            {impactPreview.dependentChildRoles} · SoD rules: {impactPreview.relatedSodRules}
          </p>
        </div>

        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/50">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Dependencies &amp; Hierarchy</h3>
          <p className="mt-1 text-slate-600 dark:text-slate-300">
            Parents: {dependencies.parentRoles.length > 0 ? dependencies.parentRoles.join(', ') : 'None'}
          </p>
          <p className="mt-1 text-slate-600 dark:text-slate-300">
            Children: {dependencies.childRoles.length > 0 ? dependencies.childRoles.join(', ') : 'None'}
          </p>
          <p className="mt-1 text-slate-500">Resolution: {dependencies.permissionResolutionStatus}</p>
        </div>

        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/50">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Assignment Statistics</h3>
          <p className="mt-1 text-slate-600 dark:text-slate-300">
            Active: {assignmentStats.activeCount} · Pending: {assignmentStats.pendingCount} · Expired:{' '}
            {assignmentStats.expiredCount} · Revoked: {assignmentStats.revokedCount}
          </p>
          <p className="mt-1 text-slate-500">Core enum users: {assignmentStats.enumUserCount}</p>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-2 text-xs">
        <div className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
          <div className="flex items-center gap-1.5 font-semibold text-slate-900 dark:text-white">
            <Users className="h-3.5 w-3.5" aria-hidden="true" />
            Assigned Identities (Masked)
          </div>
          {!identities || identities.content.length === 0 ? (
            <p className="mt-2 text-slate-500">No assigned identities recorded.</p>
          ) : (
            <ul className="mt-2 divide-y divide-slate-100 dark:divide-slate-800">
              {identities.content.map((id) => (
                <li key={`${id.principalId}-${id.assignmentStatus}`} className="flex justify-between py-1.5">
                  <span>
                    {id.displayLabel} ({id.maskedEmail})
                  </span>
                  <span className="font-semibold text-slate-600 dark:text-slate-300">{id.assignmentStatus}</span>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
          <div className="flex items-center justify-between gap-2">
            <span className="inline-flex items-center gap-1.5 font-semibold text-slate-900 dark:text-white">
              <GitCompare className="h-3.5 w-3.5" aria-hidden="true" />
              Version History &amp; Comparison
            </span>
            {versions.length >= 2 && summary.id !== null && (
              <div className="flex items-center gap-1.5">
                <select
                  value={baseRev}
                  onChange={(e) => setBaseRev(Number(e.target.value))}
                  aria-label="Base revision"
                  className="rounded border border-slate-200 px-1.5 py-0.5 text-[11px] dark:border-slate-700 dark:bg-slate-800"
                >
                  {versions.map((v) => (
                    <option key={v.revision} value={v.revision}>
                      v{v.revision}
                    </option>
                  ))}
                </select>
                <span>→</span>
                <select
                  value={targetRev}
                  onChange={(e) => setTargetRev(Number(e.target.value))}
                  aria-label="Target revision"
                  className="rounded border border-slate-200 px-1.5 py-0.5 text-[11px] dark:border-slate-700 dark:bg-slate-800"
                >
                  {versions.map((v) => (
                    <option key={v.revision} value={v.revision}>
                      v{v.revision}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  onClick={() => onCompare(summary.id!, baseRev, targetRev)}
                  className="rounded bg-slate-900 px-2 py-0.5 text-[11px] font-semibold text-white dark:bg-blue-600"
                >
                  Compare
                </button>
              </div>
            )}
          </div>
          {comparison && (
            <div className="mt-2 rounded-lg bg-slate-50 p-2 text-[11px] dark:bg-slate-800">
              {comparison.differences.map((d) => (
                <div key={d.field} className="py-0.5">
                  <strong>{d.field}:</strong> {d.beforeValue} → {d.afterValue}
                </div>
              ))}
            </div>
          )}
          <ul className="mt-2 divide-y divide-slate-100 dark:divide-slate-800">
            {versions.slice(0, 5).map((v) => (
              <li key={v.revision} className="py-1.5">
                <span className="font-semibold">Rev {v.revision}</span> · {v.actorIdMasked} · {v.reason}
              </li>
            ))}
          </ul>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-2 text-xs">
        <div className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
          <h3 className="font-semibold text-slate-900 dark:text-white">
            Discovered Permission Catalog ({permissions.length})
          </h3>
          <ul className="mt-2 max-h-40 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800">
            {permissions.slice(0, 10).map((p) => (
              <li key={p.permissionKey} className="flex justify-between py-1">
                <span className="font-mono">{p.permissionKey}</span>
                <span className="text-amber-700 dark:text-amber-300">{p.status}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
          <div className="flex items-center gap-1.5 font-semibold text-slate-900 dark:text-white">
            <History className="h-3.5 w-3.5" aria-hidden="true" />
            Role Audit Timeline
          </div>
          {auditTimeline.length === 0 ? (
            <p className="mt-2 text-slate-500">No Module 51 audit events for this role yet.</p>
          ) : (
            <ul className="mt-2 max-h-40 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800">
              {auditTimeline.map((a) => (
                <li key={a.eventCode} className="py-1">
                  <span className="font-semibold">{a.actionType}</span> ({a.outcome}) — {a.reason}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
};
