import React from 'react';
import { Check, Play, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyGovernanceRequestItem } from '../../types/iam-company.types';

export interface CompanyGovernanceRequestsPanelProps {
  requests: CompanyGovernanceRequestItem[];
  readOnly: boolean;
  submitting: boolean;
  onApprove: (r: CompanyGovernanceRequestItem) => void;
  onReject: (r: CompanyGovernanceRequestItem) => void;
  onExecute: (r: CompanyGovernanceRequestItem) => void;
}

const STATUS_STYLE: Record<string, string> = {
  PENDING_APPROVAL: 'bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-950/40 dark:text-amber-300 dark:border-amber-900',
  APPROVED: 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/40 dark:text-blue-300 dark:border-blue-900',
  EXECUTED: 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-900',
  REJECTED: 'bg-red-50 text-red-700 border-red-200 dark:bg-red-950/40 dark:text-red-300 dark:border-red-900',
  EXECUTION_BLOCKED: 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/40 dark:text-rose-300 dark:border-rose-900',
};

export const CompanyGovernanceRequestsPanel: React.FC<CompanyGovernanceRequestsPanelProps> = ({
  requests,
  readOnly,
  submitting,
  onApprove,
  onReject,
  onExecute,
}) => (
  <section aria-labelledby="gov-requests-title" className={companyRoleStyles.card}>
    <div className="flex items-center justify-between mb-4">
      <h2 id="gov-requests-title" className={companyRoleStyles.sectionTitle}>
        Governance Approval &amp; Execution Queue ({requests.length})
      </h2>
    </div>
    {requests.length === 0 ? (
      <p className="text-xs text-[#71717A] py-4 text-center">
        No pending or historical governance requests for this company tenant.
      </p>
    ) : (
      <ul className="divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
        {requests.map((r) => (
          <li key={r.id} className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 py-3">
            <div className="min-w-0 space-y-1">
              <div className="flex items-center gap-2 flex-wrap">
                <span className="font-mono text-xs font-semibold text-[#09090B] dark:text-[#FAFAFA]">{r.requestCode}</span>
                <span className="text-xs font-medium text-[#52525B] dark:text-[#A1A1AA]">{r.requestKind}</span>
                <span className={`px-2 py-0.5 rounded-full text-[11px] font-medium border ${STATUS_STYLE[r.status] || 'border-[#E4E4E7]'}`}>
                  {r.status}
                </span>
              </div>
              <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] truncate">
                Target: <span className="font-medium text-[#09090B] dark:text-[#FAFAFA]">{r.targetIdentifier}</span>
                {r.justification ? ` · ${r.justification}` : ''}
              </p>
              <p className="text-[11px] text-[#71717A] font-mono">
                {r.requestedState} → {r.approvedState} → {r.executionState} → {r.effectiveState}
              </p>
            </div>
            {!readOnly && (
              <div className="flex items-center gap-2 shrink-0">
                {r.status === 'PENDING_APPROVAL' && (
                  <>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => onApprove(r)}
                      className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 px-3 py-1.5 text-xs font-medium text-white disabled:opacity-50 cursor-pointer"
                    >
                      <Check className="w-3.5 h-3.5" /> Approve
                    </button>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => onReject(r)}
                      className="inline-flex items-center gap-1 rounded-lg border border-red-200 text-red-700 hover:bg-red-50 px-3 py-1.5 text-xs font-medium disabled:opacity-50 cursor-pointer"
                    >
                      <X className="w-3.5 h-3.5" /> Reject
                    </button>
                  </>
                )}
                {r.status === 'APPROVED' && (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => onExecute(r)}
                    className={companyRoleStyles.primaryBtn}
                  >
                    <Play className="w-3.5 h-3.5" /> Execute
                  </button>
                )}
              </div>
            )}
          </li>
        ))}
      </ul>
    )}
  </section>
);
