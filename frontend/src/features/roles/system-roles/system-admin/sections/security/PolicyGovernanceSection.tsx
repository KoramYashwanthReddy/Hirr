import React, { useState } from 'react';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { iamGovernanceApi } from '../../api/iam-governance.api';
import { useGovernanceHub } from '../../hooks/useGovernanceHub';
import type { PolicyRequestKind } from '../../types/iam-governance.types';

interface Props {
  activeRole: string;
}

export const PolicyGovernanceSection: React.FC<Props> = ({ activeRole }) => {
  const {
    policies,
    policyRequests,
    simulation,
    setSimulation,
    comparison,
    setComparison,
    loading,
    submitting,
    error,
    message,
    refresh,
    runAction,
  } = useGovernanceHub();

  const [policyKey, setPolicyKey] = useState('HIR_IAM_BASELINE_POLICY');
  const [targetVersion, setTargetVersion] = useState('V1.0.1');
  const [requestKind, setRequestKind] = useState<PolicyRequestKind>('POLICY_UPDATE');
  const [justification, setJustification] = useState('');
  const [simRole, setSimRole] = useState('CORE_SYSTEM:SYSTEM_ADMIN');
  const [simPerm, setSimPerm] = useState('support.ticket.read');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  return (
    <section aria-labelledby="policy-governance-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="policy-governance-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Enterprise Policy Governance
          </h1>
          <p className="mt-1 text-slate-500">
            Policy registry, isolated simulation, version comparison, and governed publication/rollback (Module 55)
          </p>
        </div>
        <button
          type="button"
          onClick={() => void refresh()}
          disabled={loading}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2 text-blue-900">
          <ShieldAlert className="h-4 w-4" />
          Read-only policy visibility active for {activeRole}.
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 overflow-x-auto">
        <h2 className="mb-2 text-sm font-semibold">Policy Registry &amp; Versions</h2>
        <table className="w-full text-left">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Policy Key</th>
              <th className="py-2 pr-3">Version</th>
              <th className="py-2 pr-3">Status / Mode</th>
              <th className="py-2 pr-3">Runtime Effective</th>
              <th className="py-2">Summary</th>
            </tr>
          </thead>
          <tbody>
            {policies.map((p) => (
              <tr key={`${p.policyKey}-${p.version}`} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                <td className="py-2 pr-3 font-mono font-semibold">{p.policyKey}</td>
                <td className="py-2 pr-3">{p.version}</td>
                <td className="py-2 pr-3">
                  {p.status} · {p.enforcementMode}
                </td>
                <td className="py-2 pr-3">{p.effectiveInRuntime ? 'EFFECTIVE' : 'NOT_EFFECTIVE (NO-GO)'}</td>
                <td className="py-2 text-slate-600 dark:text-slate-300">{p.summary}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-sm font-semibold">Isolated Policy Simulation &amp; Version Compare</h2>
          <div className="grid grid-cols-2 gap-2">
            <input value={simRole} onChange={(e) => setSimRole(e.target.value)} className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input value={simPerm} onChange={(e) => setSimPerm(e.target.value)} className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() =>
                void iamGovernanceApi
                  .simulatePolicy({ policyKey, candidateVersion: targetVersion, subjectRole: simRole, targetPermission: simPerm })
                  .then(setSimulation)
              }
              className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600"
            >
              Run Isolated Simulation
            </button>
            <button
              type="button"
              onClick={() =>
                void iamGovernanceApi.comparePolicyVersions(policyKey, 'V1.0.0', targetVersion).then(setComparison)
              }
              className="rounded-lg border border-slate-200 px-3 py-1.5 font-semibold"
            >
              Compare Versions
            </button>
          </div>
          {simulation && (
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              Outcome: <strong>{simulation.simulatedOutcome}</strong> · Isolated: {String(simulation.isolatedFromLiveRuntime)}
            </div>
          )}
          {comparison && (
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              {comparison.differences.join(' | ')}
            </div>
          )}
        </div>

        {!readOnly && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void runAction(
                () =>
                  iamGovernanceApi.submitPolicyRequest({
                    requestKind,
                    policyKey,
                    targetVersion,
                    justification,
                    correlationId: `m55-pol-${Date.now()}`,
                  }),
                `Submitted policy request for ${policyKey}`,
              );
            }}
            className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900"
          >
            <h2 className="text-sm font-semibold">Submit Governed Policy Request</h2>
            <div className="grid grid-cols-3 gap-2">
              <select value={requestKind} onChange={(e) => setRequestKind(e.target.value as PolicyRequestKind)} className="rounded-lg border px-2 py-1.5 dark:border-slate-700 dark:bg-slate-800">
                {['POLICY_CREATE', 'POLICY_UPDATE', 'POLICY_PUBLISH', 'POLICY_ROLLBACK'].map((k) => (
                  <option key={k} value={k}>
                    {k}
                  </option>
                ))}
              </select>
              <input required value={policyKey} onChange={(e) => setPolicyKey(e.target.value)} className="rounded-lg border px-2 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
              <input required value={targetVersion} onChange={(e) => setTargetVersion(e.target.value)} className="rounded-lg border px-2 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            </div>
            <div className="flex gap-2">
              <input required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Justification..." className="flex-1 rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
              <button type="submit" disabled={submitting} className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">
                Submit
              </button>
            </div>
          </form>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="mb-2 text-sm font-semibold">Policy Change Requests (Requested · Approved · Published · Effective)</h2>
        {!policyRequests || policyRequests.content.length === 0 ? (
          <p className="text-slate-500">No policy governance requests submitted yet.</p>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {policyRequests.content.map((r) => (
              <li key={r.id} className="flex items-center justify-between gap-2 py-2">
                <div>
                  <span className="font-mono font-semibold">{r.requestCode}</span> · {r.policyKey} ({r.targetVersion})
                  <div className="text-[11px] text-slate-500">
                    {r.requestedState} / {r.approvedState} / {r.publishedState} / {r.effectiveState}
                  </div>
                </div>
                {!readOnly && r.status === 'PENDING_APPROVAL' && (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() =>
                      void runAction(
                        () =>
                          iamGovernanceApi.decidePolicyRequest(r.id, {
                            expectedVersion: r.version,
                            approve: true,
                            reason: 'Approved by independent reviewer',
                            correlationId: `m55-app-${r.id}`,
                          }),
                        `Approved ${r.requestCode}`,
                      )
                    }
                    className="rounded bg-emerald-600 px-2 py-1 text-[11px] font-semibold text-white"
                  >
                    Approve
                  </button>
                )}
                {!readOnly && r.status === 'APPROVED' && (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() =>
                      void runAction(
                        () =>
                          iamGovernanceApi.publishPolicyRequest(r.id, {
                            expectedVersion: r.version,
                            reason: 'Attempt policy publish',
                            correlationId: `m55-pub-${r.id}`,
                          }),
                        `Published ${r.requestCode}`,
                      )
                    }
                    className="rounded bg-slate-900 px-2 py-1 text-[11px] font-semibold text-white dark:bg-blue-600"
                  >
                    Publish
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
};
