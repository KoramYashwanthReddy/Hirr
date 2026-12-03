import React from 'react';
import { AlertTriangle, CheckCircle2, Clock, FileWarning, Scale } from 'lucide-react';
import type { GovernanceOverview } from '../../../types/iam-admin.types';

interface Props {
  governance: GovernanceOverview;
}

export const IamGovernanceOverviewPanel: React.FC<Props> = ({ governance }) => {
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Access Certification</span>
            <CheckCircle2 className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-xl font-bold text-slate-900 dark:text-white">
            {governance.activeCertificationCampaigns} active
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {governance.pendingCertificationItems} pending items · {governance.completedCertificationCampaigns} completed
          </p>
          <p className="mt-1 text-[10px] font-semibold text-slate-400">{governance.certificationAvailability}</p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Remediation Cases</span>
            <FileWarning className="h-4 w-4 text-amber-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-xl font-bold text-slate-900 dark:text-white">
            {governance.openRemediationCases} open
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {governance.escalatedRemediationCases} escalated · {governance.openJmlCases} open JML cases
          </p>
          <p className="mt-1 text-[10px] font-semibold text-slate-400">{governance.remediationAvailability}</p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Governance Exceptions</span>
            <AlertTriangle className="h-4 w-4 text-orange-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-xl font-bold text-slate-900 dark:text-white">
            {governance.activeGovernanceExceptions} active
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {governance.expiringGovernanceExceptions} expiring within 7 days
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>SoD Conflicts</span>
            <Scale className="h-4 w-4 text-rose-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-xl font-bold text-slate-900 dark:text-white">
            {governance.openSodConflicts} open
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {governance.activeSodRules} active SoD rules ({governance.sodAvailability})
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Temporal Access</span>
            <Clock className="h-4 w-4 text-indigo-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-xl font-bold text-slate-900 dark:text-white">
            {governance.activeTemporalGrants} active
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {governance.expiringTemporalGrants24h} expiring &lt;24h · {governance.pendingTemporalRequests} pending
          </p>
          <p className="mt-1 text-[10px] font-semibold text-slate-400">{governance.temporalAvailability}</p>
        </div>
      </div>

      <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4 dark:border-amber-900/60 dark:bg-amber-950/20">
        <h3 className="text-sm font-semibold text-amber-900 dark:text-amber-200">
          Outstanding Security Verification Blockers ({governance.securityVerificationBlockers.length})
        </h3>
        <p className="mt-1 text-xs text-amber-800 dark:text-amber-300">
          Unverified legacy mappings: {governance.unverifiedLegacyMappings} · Unverified compliance controls:{' '}
          {governance.unverifiedComplianceControls}
        </p>
        <ul className="mt-2 grid gap-1.5 text-xs text-amber-900 dark:text-amber-200 sm:grid-cols-2">
          {governance.securityVerificationBlockers.map((blocker) => (
            <li key={blocker} className="flex items-start gap-1.5">
              <span className="mt-1 h-1.5 w-1.5 shrink-0 rounded-full bg-amber-600" />
              <span>{blocker}</span>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
};
