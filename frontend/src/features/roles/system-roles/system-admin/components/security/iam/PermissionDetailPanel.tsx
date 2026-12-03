import React, { useState } from 'react';
import { X } from 'lucide-react';
import type { PermissionCatalogDetail } from '../../../types/iam-matrix.types';

interface Props {
  detail: PermissionCatalogDetail;
  readOnly: boolean;
  submitting: boolean;
  onClose: () => void;
  onRequestMetadataChange: (payload: {
    permissionKey: string;
    lifecycleStatus: string;
    nonDelegable: boolean;
    conditionalRule?: string;
    description: string;
    justification: string;
  }) => void;
}

export const PermissionDetailPanel: React.FC<Props> = ({
  detail,
  readOnly,
  submitting,
  onClose,
  onRequestMetadataChange,
}) => {
  const { item, dependencyKeys, conflictKeys, associatedRoles, bundles, auditHistory } = detail;
  const [lifecycleStatus, setLifecycleStatus] = useState(item.lifecycleStatus);
  const [description, setDescription] = useState(item.description);
  const [justification, setJustification] = useState('');

  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900 space-y-4 text-xs">
      <div className="flex items-start justify-between gap-4 border-b border-slate-200 pb-3 dark:border-slate-800">
        <div>
          <h2 className="font-mono text-sm font-bold text-slate-900 dark:text-white">{item.permissionKey}</h2>
          <p className="mt-0.5 text-slate-500">
            {item.domain} · {item.namespace}:{item.resource}:{item.action} · {item.provenance}
          </p>
        </div>
        <button type="button" onClick={onClose} aria-label="Close permission detail" className="p-1 text-slate-400 hover:text-slate-700">
          <X className="h-4 w-4" />
        </button>
      </div>

      <div className="grid gap-3 md:grid-cols-3">
        <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Dependencies &amp; Conflicts</h3>
          <p className="mt-1">Dependencies: {dependencyKeys.length ? dependencyKeys.join(', ') : 'None'}</p>
          <p className="mt-1">Conflicts: {conflictKeys.length ? conflictKeys.join(', ') : 'None'}</p>
        </div>
        <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Associated Roles &amp; Bundles</h3>
          <p className="mt-1">Roles: {associatedRoles.length ? associatedRoles.join(', ') : 'None configured'}</p>
          <p className="mt-1">Bundles: {bundles.length ? bundles.map((b) => b.bundleCode).join(', ') : 'None'}</p>
        </div>
        <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
          <h3 className="font-semibold text-slate-800 dark:text-slate-200">Audit History</h3>
          {auditHistory.length === 0 ? (
            <p className="mt-1 text-slate-500">No Module 52 changes recorded.</p>
          ) : (
            <ul className="mt-1 space-y-1">
              {auditHistory.slice(0, 4).map((a) => (
                <li key={a.eventCode}>
                  {a.actionType} ({a.outcome}) — {a.reason}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      {!readOnly && !item.protectedPermission && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            onRequestMetadataChange({
              permissionKey: item.permissionKey,
              lifecycleStatus,
              nonDelegable: item.nonDelegable,
              conditionalRule: item.conditionalRule ?? undefined,
              description,
              justification,
            });
          }}
          className="rounded-xl border border-slate-200 p-3 space-y-2.5 dark:border-slate-800"
        >
          <h3 className="font-semibold text-slate-900 dark:text-white">Request Governed Metadata Update</h3>
          <div className="grid gap-2 sm:grid-cols-2">
            <select
              value={lifecycleStatus}
              onChange={(e) => setLifecycleStatus(e.target.value)}
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            >
              {['REGISTERED', 'DRAFT', 'DEPRECATED', 'RETIRED'].map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
            <input
              required
              value={justification}
              onChange={(e) => setJustification(e.target.value)}
              placeholder="Governance justification..."
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
          </div>
          <input
            required
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
          />
          <button
            type="submit"
            disabled={submitting}
            className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {submitting ? 'Submitting...' : 'Submit Metadata Request'}
          </button>
        </form>
      )}
    </div>
  );
};
