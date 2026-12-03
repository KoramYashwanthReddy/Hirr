import React from 'react';
import { RefreshCw, CheckCircle2, AlertTriangle } from 'lucide-react';
import type { PolicyConsumer } from '../../../types/enforcement.types';

interface PolicyDistributionPanelProps {
  consumers: PolicyConsumer[];
  busyAction: string | null;
  onReconcile: (consumerId: string) => void;
}

export const PolicyDistributionPanel: React.FC<PolicyDistributionPanelProps> = ({
  consumers,
  busyAction,
  onReconcile,
}) => (
  <section aria-labelledby="policy-dist-heading" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
    <div>
      <h2 id="policy-dist-heading" className="text-base font-bold font-display text-slate-900">
        Distributed Policy Release Consumers &amp; Propagation
      </h2>
      <p className="text-xs text-slate-500">
        Tracks expected vs acknowledged policy release revisions, evaluator compatibility, and reconciliation status.
      </p>
    </div>

    {consumers.length === 0 ? (
      <p className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-xs text-slate-500">
        No policy release consumers registered.
      </p>
    ) : (
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-600">
              <th className="px-3 py-2.5">Service / Domain</th>
              <th className="px-3 py-2.5">Evaluator</th>
              <th className="px-3 py-2.5">Expected Release</th>
              <th className="px-3 py-2.5">Ack Release / Seq</th>
              <th className="px-3 py-2.5">Status</th>
              <th className="px-3 py-2.5">Action</th>
            </tr>
          </thead>
          <tbody>
            {consumers.map((c) => (
              <tr key={c.id} className="border-b border-slate-100">
                <td className="px-3 py-2.5">
                  <div className="font-semibold text-slate-900">{c.domainId}</div>
                  <div className="font-mono text-[11px] text-slate-500">{c.serviceName}</div>
                </td>
                <td className="px-3 py-2.5 font-mono">v{c.evaluatorVersion} / {c.adapterVersion}</td>
                <td className="px-3 py-2.5 font-mono text-slate-600">{c.expectedReleaseId ?? 'NONE_ACTIVE'}</td>
                <td className="px-3 py-2.5 font-mono text-slate-700">
                  {c.acknowledgedReleaseId ?? '—'} (seq {c.acknowledgedSequence})
                </td>
                <td className="px-3 py-2.5">
                  {c.status === 'ACKNOWLEDGED' ? (
                    <span className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-emerald-50 px-2 py-0.5 font-semibold text-emerald-800">
                      <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                      ACKNOWLEDGED
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2 py-0.5 font-semibold text-amber-800">
                      <AlertTriangle className="h-3 w-3" aria-hidden="true" />
                      {c.status}
                    </span>
                  )}
                </td>
                <td className="px-3 py-2.5">
                  <button
                    type="button"
                    disabled={busyAction === `reconcile:${c.id}`}
                    onClick={() => onReconcile(c.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
                  >
                    <RefreshCw className="h-3 w-3" aria-hidden="true" />
                    Reconcile
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )}
  </section>
);
