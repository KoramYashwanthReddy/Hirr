import React, { useState } from 'react';
import { ShieldAlert, Sliders } from 'lucide-react';
import type { EnforcementMode, EnforcementModeConfig, ModeTransitionPreview } from '../../../types/enforcement.types';

interface EnforcementModeGovernancePanelProps {
  configs: EnforcementModeConfig[];
  supportedModes: EnforcementMode[];
  preview: ModeTransitionPreview | null;
  busyAction: string | null;
  onPreview: (payload: Record<string, unknown>) => void;
  onTransition: (payload: Record<string, unknown>) => void;
  onEmergencyRestrict: (payload: Record<string, unknown>) => void;
}

export const EnforcementModeGovernancePanel: React.FC<EnforcementModeGovernancePanelProps> = ({
  configs,
  supportedModes,
  preview,
  busyAction,
  onPreview,
  onTransition,
  onEmergencyRestrict,
}) => {
  const [domainId, setDomainId] = useState('jobs');
  const [proposedMode, setProposedMode] = useState<EnforcementMode>('LEGACY_WITH_SHADOW');
  const [pilotCohort, setPilotCohort] = useState('');
  const [reason, setReason] = useState('');

  const payload = {
    domainId,
    serviceName: 'hyrrapp-core',
    operationName: '*',
    resourceType: '*',
    proposedMode,
    pilotCohort: pilotCohort.trim() || null,
    reason: reason.trim() || 'Governed enforcement mode review',
  };

  return (
    <section aria-labelledby="mode-governance-heading" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
      <div>
        <h2 id="mode-governance-heading" className="text-base font-bold font-display text-slate-900">
          Enforcement Mode Governance &amp; Controlled Pilot
        </h2>
        <p className="text-xs text-slate-500">
          Transitions from shadow to canonical pilot/enforcement require verified parity, zero security blockers, and an active release.
        </p>
      </div>

      <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
        <label className="text-xs font-semibold text-slate-700">
          Domain ID
          <input
            type="text"
            value={domainId}
            onChange={(e) => setDomainId(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
          />
        </label>
        <label className="text-xs font-semibold text-slate-700">
          Proposed Mode
          <select
            value={proposedMode}
            onChange={(e) => setProposedMode(e.target.value as EnforcementMode)}
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
          >
            {(supportedModes.length > 0 ? supportedModes : ['LEGACY_ONLY', 'LEGACY_WITH_SHADOW', 'DUAL_RESTRICTIVE', 'CANONICAL_PILOT', 'RESTRICTED']).map((m) => (
              <option key={m} value={m}>{m}</option>
            ))}
          </select>
        </label>
        <label className="text-xs font-semibold text-slate-700">
          Pilot Cohort (when pilot)
          <input
            type="text"
            value={pilotCohort}
            onChange={(e) => setPilotCohort(e.target.value)}
            placeholder="e.g., pilot-cohort-a"
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
          />
        </label>
        <label className="text-xs font-semibold text-slate-700">
          Justification
          <input
            type="text"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Audit justification..."
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
          />
        </label>
      </div>

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={busyAction === 'preview-mode'}
          onClick={() => onPreview(payload)}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
        >
          <Sliders className="h-3.5 w-3.5" aria-hidden="true" />
          Preview Transition
        </button>
        <button
          type="button"
          disabled={busyAction === 'transition-mode'}
          onClick={() => onTransition(payload)}
          className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-bold text-white hover:bg-blue-700 disabled:opacity-50 cursor-pointer"
        >
          Apply Governed Transition
        </button>
        <button
          type="button"
          disabled={busyAction === 'emergency-restrict'}
          onClick={() => onEmergencyRestrict(payload)}
          className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2 text-xs font-bold text-rose-800 hover:bg-rose-100 disabled:opacity-50 cursor-pointer"
        >
          <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
          Emergency Restrict
        </button>
      </div>

      {preview && (
        <div className={`rounded-xl border p-4 text-xs ${preview.permitted ? 'border-emerald-200 bg-emerald-50' : 'border-amber-200 bg-amber-50'}`}>
          <p className="font-bold text-slate-900">
            Transition Preview: {preview.currentMode} → {preview.proposedMode} ({preview.permitted ? 'PERMITTED' : 'BLOCKED'})
          </p>
          {preview.blockers.length > 0 && (
            <p className="mt-1 text-rose-800">Blockers: {preview.blockers.join(', ')}</p>
          )}
        </div>
      )}

      {configs.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-600">
                <th className="px-3 py-2">Scope Key</th>
                <th className="px-3 py-2">Mode</th>
                <th className="px-3 py-2">Release</th>
                <th className="px-3 py-2">Updated By</th>
              </tr>
            </thead>
            <tbody>
              {configs.map((cfg) => (
                <tr key={cfg.id} className="border-b border-slate-100">
                  <td className="px-3 py-2 font-mono">{cfg.scopeKey}</td>
                  <td className="px-3 py-2 font-bold">{cfg.currentMode}</td>
                  <td className="px-3 py-2 font-mono text-slate-600">{cfg.releaseId ?? '—'}</td>
                  <td className="px-3 py-2 text-slate-600">{cfg.updatedBy}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
};
