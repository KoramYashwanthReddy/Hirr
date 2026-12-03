import React, { useState } from 'react';
import { Flame } from 'lucide-react';
import type { AccessMode, CreatePamSessionPayload, PamEligibility } from '../../../types/privileged-access.types';

interface Props {
  eligibilities: PamEligibility[];
  busy: boolean;
  readOnly: boolean;
  onRequest: (payload: CreatePamSessionPayload) => void;
}

export const PamSessionCreateForm: React.FC<Props> = ({ eligibilities, busy, readOnly, onRequest }) => {
  const activeEligs = eligibilities.filter((e) => e.status === 'ACTIVE');
  const [eligibilityId, setEligibilityId] = useState('');
  const [accessMode, setAccessMode] = useState<AccessMode>('JIT_ELEVATION');
  const [durationMinutes, setDurationMinutes] = useState(60);
  const [incidentReference, setIncidentReference] = useState('');
  const [justification, setJustification] = useState('');

  if (readOnly) return null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!eligibilityId || !justification.trim()) return;
    if (accessMode === 'BREAK_GLASS' && !incidentReference.trim()) return;
    onRequest({
      eligibilityId: Number(eligibilityId),
      accessMode,
      requestedDurationMinutes: Number(durationMinutes),
      justification: justification.trim(),
      incidentReference: accessMode === 'BREAK_GLASS' ? incidentReference.trim() : undefined,
    });
  };

  return (
    <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Flame className="h-4 w-4 text-rose-600" />
          <h2 className="text-sm font-semibold text-slate-900">Request JIT Elevation or Break-Glass Emergency Session</h2>
        </div>
        <span className="text-[11px] font-medium text-slate-500">
          {accessMode === 'BREAK_GLASS' ? 'Break-glass: max 60m + incident reference + post-emergency review' : 'JIT Elevation: max 240m (4h) + quorum approval'}
        </span>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5 items-end">
        <label className="grid gap-1 font-medium text-slate-700">
          Eligibility *
          <select required value={eligibilityId} onChange={(e) => setEligibilityId(e.target.value)} className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="">Select active eligibility...</option>
            {activeEligs.map((el) => (
              <option key={el.id} value={el.id}>#{el.id} User #{el.principalId} · {el.canonicalIdentifier}</option>
            ))}
          </select>
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Access Mode *
          <select value={accessMode} onChange={(e) => {
            const next = e.target.value as AccessMode;
            setAccessMode(next);
            if (next === 'BREAK_GLASS' && durationMinutes > 60) setDurationMinutes(60);
          }} className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="JIT_ELEVATION">JIT_ELEVATION (max 240m)</option>
            <option value="BREAK_GLASS">BREAK_GLASS (max 60m)</option>
          </select>
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Duration (minutes) *
          <input type="number" min={1} max={accessMode === 'BREAK_GLASS' ? 60 : 240} required value={durationMinutes} onChange={(e) => setDurationMinutes(Number(e.target.value))} className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Incident Reference {accessMode === 'BREAK_GLASS' ? '*' : '(optional)'}
          <input type="text" required={accessMode === 'BREAK_GLASS'} value={incidentReference} onChange={(e) => setIncidentReference(e.target.value)} placeholder="INC-2026-0042" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
        <button type="submit" disabled={busy || activeEligs.length === 0} className="rounded-xl bg-blue-600 px-4 py-2 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">
          Request Elevation
        </button>
      </div>

      <input type="text" required maxLength={500} value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Mandatory justification & scope reason *" aria-label="Session justification" className="w-full rounded-xl border border-slate-200 px-3 py-1.5" />
    </form>
  );
};
