import React, { useState } from 'react';
import type {
  ComplianceControlItem,
  ComplianceEvidenceItem,
  EffectivenessStatus,
  SourceModule,
} from '../../../types/compliance-governance.types';

interface Props {
  controls: ComplianceControlItem[];
  evidence: ComplianceEvidenceItem[];
  busy: boolean;
  readOnly: boolean;
  onCollectEvidence: (controlId: number, sourceModule: SourceModule) => Promise<void>;
  onValidateEvidence: (evidenceId: number, approved: boolean, version: number) => Promise<void>;
  onToggleLegalHold: (evidenceId: number, hold: boolean, version: number) => Promise<void>;
  onAssessControl: (controlId: number, effectiveness: EffectivenessStatus) => Promise<void>;
  onExportPackage: (controlId: number) => Promise<void>;
  onSelectHistory: (control: ComplianceControlItem) => void;
}

export const ComplianceControlsAndEvidenceTable: React.FC<Props> = ({
  controls,
  evidence,
  busy,
  readOnly,
  onCollectEvidence,
  onValidateEvidence,
  onToggleLegalHold,
  onAssessControl,
  onExportPackage,
  onSelectHistory,
}) => {
  const [sourceModule, setSourceModule] = useState<SourceModule>('CERTIFICATION_M47');

  return (
    <div className="space-y-4">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
            Regulatory Control Mapping Matrix ({controls.length})
          </h3>
          {!readOnly && (
            <select
              value={sourceModule}
              onChange={(e) => setSourceModule(e.target.value as SourceModule)}
              className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="IAM_REGISTRY">IAM_REGISTRY</option>
              <option value="GRANT_BOUNDARY">GRANT_BOUNDARY</option>
              <option value="TEMPORAL_M43">TEMPORAL_M43</option>
              <option value="PAM_M44">PAM_M44</option>
              <option value="SOD_M45">SOD_M45</option>
              <option value="JML_M46">JML_M46</option>
              <option value="CERTIFICATION_M47">CERTIFICATION_M47</option>
              <option value="ACCESS_RISK_M48">ACCESS_RISK_M48</option>
            </select>
          )}
        </div>
        {controls.length === 0 ? (
          <p className="text-xs text-slate-500">No compliance controls mapped yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                <tr>
                  <th className="py-2 pr-3">Control & Framework</th>
                  <th className="py-2 pr-3">Implementation</th>
                  <th className="py-2 pr-3">Effectiveness</th>
                  <th className="py-2">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800/70">
                {controls.map((c) => (
                  <tr key={c.id}>
                    <td className="py-2 pr-3">
                      <div className="font-semibold text-slate-900 dark:text-white">
                        {c.controlCode} · {c.frameworkCode} ({c.requirementRef})
                      </div>
                      <div className="text-[11px] text-slate-500">{c.title} · Owner #{c.ownerId}</div>
                    </td>
                    <td className="py-2 pr-3 font-mono text-[11px]">{c.implementationState}</td>
                    <td className="py-2 pr-3 font-mono text-[11px]">{c.effectivenessStatus}</td>
                    <td className="py-2">
                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() => onSelectHistory(c)}
                          className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50 dark:border-slate-700"
                        >
                          History
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void onExportPackage(c.id)}
                          className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50 dark:border-slate-700"
                        >
                          Export Package
                        </button>
                        {!readOnly && (
                          <>
                            <button
                              type="button"
                              disabled={busy}
                              onClick={() => void onCollectEvidence(c.id, sourceModule)}
                              className="rounded bg-blue-600 px-2 py-1 text-white hover:bg-blue-700"
                            >
                              Collect Evidence
                            </button>
                            <button
                              type="button"
                              disabled={busy}
                              onClick={() => void onAssessControl(c.id, 'EFFECTIVE')}
                              className="rounded bg-emerald-600 px-2 py-1 text-white hover:bg-emerald-700"
                            >
                              Assess Control
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">
          Evidence Queue & Legal Hold ({evidence.length})
        </h3>
        {evidence.length === 0 ? (
          <p className="text-xs text-slate-500">No evidence records collected yet.</p>
        ) : (
          <div className="space-y-2 text-xs">
            {evidence.map((ev) => (
              <div key={ev.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
                <div>
                  <span className="font-semibold">{ev.evidenceCode}</span> · Control #{ev.controlId} · {ev.sourceModule} ·{' '}
                  <span className="font-mono">{ev.evidenceStatus}</span>
                  {ev.legalHold && <span className="ml-2 rounded bg-rose-100 px-1.5 py-0.5 text-rose-800">LEGAL HOLD</span>}
                  <div className="text-[11px] text-slate-500">SHA-256: {ev.sha256Digest.slice(0, 16)}...</div>
                </div>
                {!readOnly && (
                  <div className="flex gap-1.5">
                    {ev.evidenceStatus === 'COLLECTED' && (
                      <>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void onValidateEvidence(ev.id, true, ev.version)}
                          className="rounded bg-emerald-600 px-2 py-1 text-white hover:bg-emerald-700"
                        >
                          Validate
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void onValidateEvidence(ev.id, false, ev.version)}
                          className="rounded bg-rose-600 px-2 py-1 text-white hover:bg-rose-700"
                        >
                          Reject
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => void onToggleLegalHold(ev.id, !ev.legalHold, ev.version)}
                      className="rounded border border-slate-300 px-2 py-1 hover:bg-white dark:border-slate-700"
                    >
                      {ev.legalHold ? 'Release Hold' : 'Legal Hold'}
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
