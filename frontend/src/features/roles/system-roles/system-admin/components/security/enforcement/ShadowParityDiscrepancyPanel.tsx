import React, { useState } from 'react';
import { FlaskConical, ShieldAlert } from 'lucide-react';
import type {
  DecisionComparison,
  DiscrepancyLifecycleState,
  EnforcementDiscrepancy,
  ParityCoverageReport,
} from '../../../types/enforcement.types';

interface ShadowParityDiscrepancyPanelProps {
  coverage: ParityCoverageReport | null;
  comparisons: DecisionComparison[];
  discrepancies: EnforcementDiscrepancy[];
  busyAction: string | null;
  onReproduce: (comparisonId: string) => void;
  onUpdateDiscrepancy: (id: string, state: DiscrepancyLifecycleState, evidence: string) => void;
}

export const ShadowParityDiscrepancyPanel: React.FC<ShadowParityDiscrepancyPanelProps> = ({
  coverage,
  comparisons,
  discrepancies,
  busyAction,
  onReproduce,
  onUpdateDiscrepancy,
}) => {
  const [evidenceInput, setEvidenceInput] = useState<Record<string, string>>({});

  return (
    <section aria-labelledby="parity-discrepancy-heading" className="space-y-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 id="parity-discrepancy-heading" className="text-base font-bold font-display text-slate-900">
              Shadow Evaluation &amp; Decision-Parity Verification
            </h2>
            <p className="text-xs text-slate-500">
              Non-authoritative diagnostic comparison. Shadow results never grant or revoke production access.
            </p>
          </div>
          <span className="inline-flex items-center gap-1 rounded-full border border-blue-200 bg-blue-50 px-2.5 py-0.5 text-xs font-semibold text-blue-800">
            <FlaskConical className="h-3.5 w-3.5" aria-hidden="true" />
            NON-AUTHORITATIVE SHADOW
          </span>
        </div>

        {coverage && (
          <div className="grid grid-cols-2 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 text-xs sm:grid-cols-5">
            <div><span className="text-slate-500">Shadow Evals</span><p className="font-mono font-bold text-slate-900">{coverage.totalShadowEvaluations}</p></div>
            <div><span className="text-slate-500">Comparisons</span><p className="font-mono font-bold text-slate-900">{coverage.totalComparisons}</p></div>
            <div><span className="text-slate-500">Exact Matches</span><p className="font-mono font-bold text-emerald-700">{coverage.exactMatches}</p></div>
            <div><span className="text-slate-500">Comparability</span><p className="font-mono font-bold text-slate-900">{coverage.comparabilityPct}%</p></div>
            <div><span className="text-slate-500">Blockers</span><p className="font-mono font-bold text-rose-700">{coverage.unresolvedSecurityBlockers}</p></div>
          </div>
        )}

        {comparisons.length === 0 ? (
          <p className="rounded-xl border border-dashed border-slate-200 p-5 text-center text-xs text-slate-500">
            No shadow comparisons recorded yet. Limitations: {coverage?.coverageLimitations.join(', ') || 'No traffic sampled'}.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-600">
                  <th className="px-3 py-2">Domain / EP</th>
                  <th className="px-3 py-2">Legacy vs Canonical</th>
                  <th className="px-3 py-2">Classification</th>
                  <th className="px-3 py-2">Simulation</th>
                </tr>
              </thead>
              <tbody>
                {comparisons.slice(0, 20).map((c) => (
                  <tr key={c.id} className="border-b border-slate-100">
                    <td className="px-3 py-2 font-semibold">{c.domainId} <span className="font-mono text-slate-500">{c.enforcementPointId}</span></td>
                    <td className="px-3 py-2 font-mono">{c.legacyOutcome} vs {c.canonicalOutcome}</td>
                    <td className="px-3 py-2 font-mono">{c.classification}</td>
                    <td className="px-3 py-2">
                      <button
                        type="button"
                        disabled={busyAction === `repro:${c.id}`}
                        onClick={() => onReproduce(c.id)}
                        className="rounded-lg border border-slate-200 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
                      >
                        {c.reproducedSimulationId ? 'Reproduced' : 'Reproduce'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
        <div className="flex items-center gap-2">
          <ShieldAlert className="h-4 w-4 text-rose-600" aria-hidden="true" />
          <h3 className="text-base font-bold font-display text-slate-900">Security Discrepancy Registry</h3>
        </div>
        {discrepancies.length === 0 ? (
          <p className="rounded-xl border border-dashed border-slate-200 p-5 text-center text-xs text-slate-500">
            Zero enforcement discrepancies recorded.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-600">
                  <th className="px-3 py-2">Domain / Classification</th>
                  <th className="px-3 py-2">Severity</th>
                  <th className="px-3 py-2">State</th>
                  <th className="px-3 py-2">Remediation Evidence &amp; Verify</th>
                </tr>
              </thead>
              <tbody>
                {discrepancies.map((d) => (
                  <tr key={d.id} className="border-b border-slate-100">
                    <td className="px-3 py-2">
                      <div className="font-semibold text-slate-900">{d.domainId} — {d.classification}</div>
                      <div className="font-mono text-[11px] text-slate-500">Occurrences: {d.occurrenceCount}</div>
                    </td>
                    <td className="px-3 py-2 font-bold">{d.severity}</td>
                    <td className="px-3 py-2 font-mono">{d.lifecycleState}</td>
                    <td className="px-3 py-2">
                      <div className="flex items-center gap-2">
                        <input
                          type="text"
                          aria-label={`Remediation evidence for ${d.id}`}
                          value={evidenceInput[d.id] ?? ''}
                          onChange={(e) => setEvidenceInput((prev) => ({ ...prev, [d.id]: e.target.value }))}
                          placeholder="Test/PR evidence..."
                          className="rounded-lg border border-slate-200 px-2 py-1 text-xs"
                        />
                        <button
                          type="button"
                          disabled={busyAction === `disc:${d.id}` || !(evidenceInput[d.id] ?? '').trim()}
                          onClick={() => onUpdateDiscrepancy(d.id, 'VERIFIED', (evidenceInput[d.id] ?? '').trim())}
                          className="rounded-lg bg-slate-900 px-2.5 py-1 font-semibold text-white hover:bg-slate-800 cursor-pointer"
                        >
                          Mark Verified
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
};
