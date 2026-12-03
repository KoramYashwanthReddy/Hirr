import React from 'react';
import { Lock, Server, ShieldOff } from 'lucide-react';
import type { OperationalOverview } from '../../../types/iam-admin.types';

interface Props {
  operational: OperationalOverview;
}

export const IamOperationalOverviewPanel: React.FC<Props> = ({ operational }) => {
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Authorization &amp; Registry Health</span>
            <Server className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <dl className="mt-3 space-y-1.5 text-xs">
            <div className="flex justify-between">
              <dt className="text-slate-500">Authorization Service</dt>
              <dd className="font-semibold text-slate-900 dark:text-white">{operational.authorizationServiceHealth}</dd>
            </div>
            <div className="flex justify-between">
              <dt className="text-slate-500">Canonical Registry</dt>
              <dd className="font-semibold text-amber-700 dark:text-amber-300">{operational.canonicalRegistryReadiness}</dd>
            </div>
            <div className="flex justify-between">
              <dt className="text-slate-500">Policy Enforcement</dt>
              <dd className="font-semibold text-amber-700 dark:text-amber-300">{operational.policyEnforcementStatus}</dd>
            </div>
          </dl>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Revocation &amp; Integration Readiness</span>
            <Lock className="h-4 w-4 text-indigo-600" aria-hidden="true" />
          </div>
          <dl className="mt-3 space-y-1.5 text-xs">
            <div className="flex justify-between">
              <dt className="text-slate-500">Revocation / Invalidation</dt>
              <dd className="font-semibold text-slate-900 dark:text-white">{operational.revocationInvalidationHealth}</dd>
            </div>
            <div className="flex justify-between">
              <dt className="text-slate-500">Outbox Integration</dt>
              <dd className="font-semibold text-slate-900 dark:text-white">
                {operational.integrationReadiness} ({operational.pendingOutboxEvents} pending / {operational.failedOutboxEvents} failed)
              </dd>
            </div>
            <div className="flex justify-between">
              <dt className="text-slate-500">Governance Enrollments</dt>
              <dd className="font-semibold text-slate-900 dark:text-white">{operational.activeGovernanceEnrollments} active</dd>
            </div>
          </dl>
        </div>

        <div className="rounded-2xl border border-rose-200 bg-rose-50/70 p-4 shadow-xs dark:border-rose-900/60 dark:bg-rose-950/20">
          <div className="flex items-center justify-between text-xs font-semibold text-rose-800 dark:text-rose-200">
            <span>Production Activation Gate</span>
            <ShieldOff className="h-4 w-4 text-rose-600" aria-hidden="true" />
          </div>
          <p className="mt-2 text-2xl font-bold font-space-grotesk text-rose-800 dark:text-rose-200">
            {operational.productionActivationDecision}
          </p>
          <p className="mt-1 text-xs text-rose-700 dark:text-rose-300">
            Delegation: {operational.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'} · Redis:{' '}
            {operational.redisEnabled ? 'ENABLED' : 'DISABLED'}
          </p>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
          IAM Recovery Dependencies (IAM-R1 through IAM-R6)
        </h3>
        <div className="mt-3 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                <th className="py-2 pr-3">Gate</th>
                <th className="py-2 pr-3">Dependency</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2">Detail</th>
              </tr>
            </thead>
            <tbody>
              {operational.iamRecoveryGates.map((gate) => (
                <tr key={gate.gateId} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                  <td className="py-2 pr-3 font-mono font-semibold text-slate-900 dark:text-white">{gate.gateId}</td>
                  <td className="py-2 pr-3 font-medium text-slate-800 dark:text-slate-200">{gate.title}</td>
                  <td className="py-2 pr-3">
                    <span
                      className={`inline-flex rounded-full px-2 py-0.5 text-[10px] font-bold ${
                        gate.status === 'VERIFIED'
                          ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300'
                          : gate.status === 'BLOCKED'
                            ? 'bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300'
                            : 'bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300'
                      }`}
                    >
                      {gate.status}
                    </span>
                  </td>
                  <td className="py-2 text-slate-600 dark:text-slate-300">{gate.detail}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
