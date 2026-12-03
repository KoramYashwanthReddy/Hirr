import React, { useState } from 'react';
import { X } from 'lucide-react';
import type { SystemRoleSummary } from '../../../types/iam-admin.types';

export type ModalMode = 'create' | 'clone' | 'metadata' | 'lifecycle' | null;

interface Props {
  mode: ModalMode;
  targetRole: SystemRoleSummary | null;
  submitting: boolean;
  onClose: () => void;
  onSubmitCreate: (payload: {
    namespace: string;
    roleCode: string;
    classification: string;
    owner: string;
    provenance: string;
    description: string;
    protectedRole: boolean;
    justification: string;
    correlationId: string;
  }) => void;
  onSubmitClone: (
    roleId: number,
    payload: {
      namespace: string;
      roleCode: string;
      classification: string;
      owner: string;
      provenance: string;
      description: string;
      protectedRole: boolean;
      justification: string;
      correlationId: string;
    },
  ) => void;
  onSubmitMetadata: (
    roleId: number,
    payload: {
      expectedRoleVersion: number;
      description: string;
      provenance: string;
      justification: string;
      correlationId: string;
    },
  ) => void;
  onSubmitLifecycle: (
    roleId: number,
    payload: {
      expectedRoleVersion: number;
      targetLifecycle: string;
      justification: string;
      correlationId: string;
    },
  ) => void;
}

export const IamRoleGovernanceModals: React.FC<Props> = ({
  mode,
  targetRole,
  submitting,
  onClose,
  onSubmitCreate,
  onSubmitClone,
  onSubmitMetadata,
  onSubmitLifecycle,
}) => {
  const [namespace, setNamespace] = useState(targetRole?.namespace ?? 'SYSTEM');
  const [roleCode, setRoleCode] = useState(targetRole ? `${targetRole.roleCode}_CLONE` : '');
  const [classification, setClassification] = useState(targetRole?.classification ?? 'SYSTEM');
  const [owner, setOwner] = useState(targetRole?.owner ?? 'IAM_GOVERNANCE');
  const [provenance, setProvenance] = useState(targetRole?.provenance ?? 'HIAM_MODULE_51');
  const [description, setDescription] = useState(targetRole?.description ?? '');
  const [targetLifecycle, setTargetLifecycle] = useState('REVIEWED');
  const [justification, setJustification] = useState('');
  const [confirmed, setConfirmed] = useState(false);

  if (!mode) return null;

  const correlationId = `m51-${Date.now()}`;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!confirmed) return;
    if (mode === 'create') {
      onSubmitCreate({
        namespace,
        roleCode,
        classification,
        owner,
        provenance,
        description,
        protectedRole: false,
        justification,
        correlationId,
      });
    } else if (mode === 'clone' && targetRole?.id != null) {
      onSubmitClone(targetRole.id, {
        namespace,
        roleCode,
        classification,
        owner,
        provenance,
        description,
        protectedRole: false,
        justification,
        correlationId,
      });
    } else if (mode === 'metadata' && targetRole?.id != null) {
      onSubmitMetadata(targetRole.id, {
        expectedRoleVersion: targetRole.version,
        description,
        provenance,
        justification,
        correlationId,
      });
    } else if (mode === 'lifecycle' && targetRole?.id != null) {
      onSubmitLifecycle(targetRole.id, {
        expectedRoleVersion: targetRole.version,
        targetLifecycle,
        justification,
        correlationId,
      });
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Role governance request"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4"
    >
      <div className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-5 shadow-xl dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center justify-between border-b border-slate-200 pb-3 dark:border-slate-800">
          <h3 className="text-sm font-bold text-slate-900 dark:text-white">
            {mode === 'create' && 'Request New Governed Role'}
            {mode === 'clone' && `Clone Role (${targetRole?.canonicalId})`}
            {mode === 'metadata' && `Edit Role Metadata (${targetRole?.canonicalId})`}
            {mode === 'lifecycle' && `Transition Role Lifecycle (${targetRole?.canonicalId})`}
          </h3>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1 text-slate-400 hover:text-slate-700">
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-3 text-xs">
          {(mode === 'create' || mode === 'clone') && (
            <div className="grid grid-cols-2 gap-3">
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Namespace</span>
                <input
                  required
                  value={namespace}
                  onChange={(e) => setNamespace(e.target.value.toUpperCase())}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Role Code</span>
                <input
                  required
                  value={roleCode}
                  onChange={(e) => setRoleCode(e.target.value.toUpperCase())}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Classification</span>
                <select
                  value={classification}
                  onChange={(e) => setClassification(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                >
                  {['SYSTEM', 'PLATFORM', 'COMPANY', 'SECURITY', 'SUPPORT', 'BILLING', 'RECRUITMENT', 'SPECIALIST', 'GENERAL'].map(
                    (c) => (
                      <option key={c} value={c}>
                        {c}
                      </option>
                    ),
                  )}
                </select>
              </label>
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Owner</span>
                <input
                  required
                  value={owner}
                  onChange={(e) => setOwner(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
            </div>
          )}

          {mode === 'lifecycle' && (
            <label className="block">
              <span className="font-medium text-slate-700 dark:text-slate-300">Target Lifecycle</span>
              <select
                value={targetLifecycle}
                onChange={(e) => setTargetLifecycle(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
              >
                {['REVIEWED', 'ACTIVE', 'SUSPENDED', 'DEPRECATED', 'RETIRED', 'ARCHIVED'].map((l) => (
                  <option key={l} value={l}>
                    {l}
                  </option>
                ))}
              </select>
            </label>
          )}

          {mode !== 'lifecycle' && (
            <>
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Provenance</span>
                <input
                  required
                  value={provenance}
                  onChange={(e) => setProvenance(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
              <label className="block">
                <span className="font-medium text-slate-700 dark:text-slate-300">Description</span>
                <textarea
                  required
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
            </>
          )}

          <label className="block">
            <span className="font-medium text-slate-700 dark:text-slate-300">Governance Justification</span>
            <textarea
              required
              rows={2}
              value={justification}
              onChange={(e) => setJustification(e.target.value)}
              placeholder="Explain why this change is required..."
              className="mt-1 w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
          </label>

          <label className="flex items-start gap-2 rounded-lg bg-amber-50 p-2.5 text-[11px] text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(e) => setConfirmed(e.target.checked)}
              className="mt-0.5"
            />
            <span>
              I confirm this submits a governed request only (REQUESTED state). Independent approval and IAM-R1..IAM-R6
              gates are required before publishing or effective enforcement.
            </span>
          </label>

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={onClose} className="rounded-lg border border-slate-200 px-3 py-1.5 font-semibold">
              Cancel
            </button>
            <button
              type="submit"
              disabled={!confirmed || submitting}
              className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {submitting ? 'Submitting...' : 'Submit Governed Request'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
