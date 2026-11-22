import React, { useState } from 'react';
import {
  ShieldCheck,
  CheckCircle2,
  PauseCircle,
  XCircle,
  AlertTriangle,
  Lock,
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';

export interface JobDetailGovernanceTabProps {
  job: SystemAdminJobItem;
  isUpdating: boolean;
  onUpdateStatus: (status: string, reason?: string) => Promise<boolean>;
}

export const JobDetailGovernanceTab: React.FC<JobDetailGovernanceTabProps> = ({
  job,
  isUpdating,
  onUpdateStatus,
}) => {
  const [selectedAction, setSelectedAction] = useState<string | null>(null);

  const handleAction = async (status: string) => {
    setSelectedAction(status);
    try {
      await onUpdateStatus(status, `Moderated by System Admin to ${status}`);
    } finally {
      setSelectedAction(null);
    }
  };

  return (
    <div className="space-y-5">
      {/* Moderation Controls Card */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-5 sm:p-6 space-y-5">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-blue-600 mb-1">
            <ShieldCheck className="w-4 h-4" />
            <span>Platform Governance &amp; Listing Moderation</span>
          </div>
          <h3 className="font-display font-bold text-lg text-slate-900">
            Requisition Lifecycle Status
          </h3>
          <p className="text-xs text-slate-500 mt-0.5">
            System Administrators possess authoritative rights to moderate public visibility and candidate application intake.
          </p>
        </div>

        {/* Current Status Box */}
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80 flex items-center justify-between gap-3">
          <div>
            <div className="text-[11px] font-semibold text-slate-400 uppercase">Current State</div>
            <div className="font-bold text-slate-900 text-sm mt-0.5 flex items-center gap-2">
              <span className={`w-2.5 h-2.5 rounded-full ${
                job.status === 'ACTIVE'
                  ? 'bg-emerald-500 ring-2 ring-emerald-200'
                  : job.status === 'PAUSED'
                  ? 'bg-amber-500 ring-2 ring-amber-200'
                  : 'bg-slate-400 ring-2 ring-slate-200'
              }`} />
              <span>{job.status}</span>
            </div>
          </div>

          <div className="text-right text-xs text-slate-500">
            <span>Requisition ID: </span>
            <strong className="font-mono text-slate-700">REQ-#{job.id}</strong>
          </div>
        </div>

        {/* Action Controls */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2">
          <button
            type="button"
            disabled={isUpdating || job.status === 'ACTIVE'}
            onClick={() => handleAction('ACTIVE')}
            className="p-3.5 rounded-xl border border-emerald-200 bg-emerald-50/60 hover:bg-emerald-100/70 disabled:opacity-40 transition-all text-left cursor-pointer group"
          >
            <div className="flex items-center justify-between">
              <span className="font-bold text-emerald-800 text-xs">Set Active</span>
              <CheckCircle2 className="w-4 h-4 text-emerald-600" />
            </div>
            <p className="text-[11px] text-emerald-700/80 mt-1">
              Publish to live discovery index and accept candidate submissions.
            </p>
          </button>

          <button
            type="button"
            disabled={isUpdating || job.status === 'PAUSED'}
            onClick={() => handleAction('PAUSED')}
            className="p-3.5 rounded-xl border border-amber-200 bg-amber-50/60 hover:bg-amber-100/70 disabled:opacity-40 transition-all text-left cursor-pointer group"
          >
            <div className="flex items-center justify-between">
              <span className="font-bold text-amber-800 text-xs">Pause Listing</span>
              <PauseCircle className="w-4 h-4 text-amber-600" />
            </div>
            <p className="text-[11px] text-amber-700/80 mt-1">
              Temporarily freeze incoming submissions without deleting history.
            </p>
          </button>

          <button
            type="button"
            disabled={isUpdating || job.status === 'CLOSED'}
            onClick={() => handleAction('CLOSED')}
            className="p-3.5 rounded-xl border border-slate-200 bg-slate-50 hover:bg-slate-100 disabled:opacity-40 transition-all text-left cursor-pointer group"
          >
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-800 text-xs">Close Requisition</span>
              <XCircle className="w-4 h-4 text-slate-500" />
            </div>
            <p className="text-[11px] text-slate-600 mt-1">
              Mark position as filled or discontinued. Retains applicant pipeline.
            </p>
          </button>
        </div>
      </div>

      {/* Security & Audit Compliance Banner */}
      <div className="p-4 rounded-2xl bg-white border border-slate-200/90 shadow-2xs flex items-center justify-between text-xs text-slate-500">
        <div className="flex items-center gap-2">
          <Lock className="w-4 h-4 text-blue-600 shrink-0" />
          <span>Multi-tenant data isolation and SHA-256 audit trails active for all modifications.</span>
        </div>
        <span className="font-mono text-[11px] text-emerald-600 font-bold bg-emerald-50 px-2.5 py-1 rounded-lg border border-emerald-200">
          RBAC Governed
        </span>
      </div>
    </div>
  );
};
