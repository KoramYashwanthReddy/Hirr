import React, { useState } from 'react';
import { KeyRound } from 'lucide-react';
import type {
  AllowedMode,
  CreateEligibilityPayload,
  PamEligibility,
  PamScopeType,
  PamTargetType,
} from '../../../types/privileged-access.types';

interface Props {
  eligibilities: PamEligibility[];
  busy: boolean;
  readOnly: boolean;
  onCreate: (payload: CreateEligibilityPayload) => void;
  onRevoke: (id: number, reason: string, version: number) => void;
}

export const PamEligibilityPanel: React.FC<Props> = ({ eligibilities, busy, readOnly, onCreate, onRevoke }) => {
  const [principalId, setPrincipalId] = useState('');
  const [scopeType, setScopeType] = useState<PamScopeType>('COMPANY');
  const [tenantId, setTenantId] = useState('');
  const [targetType, setTargetType] = useState<PamTargetType>('ROLE');
  const [canonicalIdentifier, setCanonicalIdentifier] = useState('');
  const [allowedMode, setAllowedMode] = useState<AllowedMode>('JIT_ELEVATION');
  const [maxDurationMinutes, setMaxDurationMinutes] = useState(120);
  const [approvalReference, setApprovalReference] = useState('CHG-PAM-ELIG');
  const [justification, setJustification] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!principalId || !canonicalIdentifier.trim() || !justification.trim()) return;
    onCreate({
      principalId: Number(principalId),
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : Number(tenantId),
      targetType,
      canonicalIdentifier: canonicalIdentifier.trim(),
      allowedMode,
      maxDurationMinutes: Number(maxDurationMinutes),
      requiresStepUp: true,
      requiredApprovers: 2,
      requiresSecurityGovernance: true,
      validFrom: new Date().toISOString(),
      validUntil: new Date(Date.now() + 30 * 86400_000).toISOString(),
      approvalReference: approvalReference.trim(),
      justification: justification.trim(),
    });
  };

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-indigo-600" />
          <h2 className="text-sm font-semibold text-slate-900">Privileged Access Eligibility (Standing Privileges Prohibited)</h2>
        </div>
        <span className="text-[11px] text-slate-500">{eligibilities.length} records</span>
      </div>

      {!readOnly && (
        <form onSubmit={handleSubmit} className="grid gap-2.5 sm:grid-cols-3 lg:grid-cols-5 border-b border-slate-100 pb-4">
          <input type="number" min={1} required value={principalId} onChange={(e) => setPrincipalId(e.target.value)} placeholder="Principal ID *" aria-label="Eligibility Principal ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <select value={scopeType} onChange={(e) => setScopeType(e.target.value as PamScopeType)} aria-label="Eligibility Scope" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="COMPANY">COMPANY</option>
            <option value="RESOURCE">RESOURCE</option>
            <option value="PLATFORM">PLATFORM</option>
          </select>
          <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="Eligibility Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
          <select value={targetType} onChange={(e) => setTargetType(e.target.value as PamTargetType)} aria-label="Eligibility Target Type" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="ROLE">ROLE</option>
            <option value="PERMISSION">PERMISSION</option>
          </select>
          <input type="text" required value={canonicalIdentifier} onChange={(e) => setCanonicalIdentifier(e.target.value)} placeholder="Canonical Role / Perm *" aria-label="Canonical Target" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          <select value={allowedMode} onChange={(e) => setAllowedMode(e.target.value as AllowedMode)} aria-label="Allowed Mode" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="JIT_ELEVATION">JIT_ELEVATION (max 240m)</option>
            <option value="BREAK_GLASS">BREAK_GLASS (max 60m)</option>
            <option value="BOTH">BOTH</option>
          </select>
          <input type="number" min={1} max={allowedMode === 'BREAK_GLASS' ? 60 : 240} required value={maxDurationMinutes} onChange={(e) => setMaxDurationMinutes(Number(e.target.value))} aria-label="Max Duration Minutes" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="text" required value={approvalReference} onChange={(e) => setApprovalReference(e.target.value)} placeholder="Approval Ref *" aria-label="Eligibility Approval Ref" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="text" required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Eligibility justification *" aria-label="Eligibility Justification" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <button type="submit" disabled={busy} className="rounded-xl bg-slate-900 px-3 py-1.5 font-semibold text-white hover:bg-slate-800 disabled:opacity-50">Grant Eligibility</button>
        </form>
      )}

      {eligibilities.length === 0 ? (
        <p className="text-slate-500 py-2">No privileged eligibilities configured.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead><tr className="border-b text-slate-500"><th className="py-1.5 pr-3">ID / Target</th><th className="py-1.5 pr-3">Principal</th><th className="py-1.5 pr-3">Mode &amp; Cap</th><th className="py-1.5 pr-3">Status</th><th className="py-1.5">Action</th></tr></thead>
            <tbody>
              {eligibilities.map((el) => (
                <tr key={el.id} className="border-b border-slate-100">
                  <td className="py-1.5 pr-3 font-mono font-semibold">#{el.id} {el.canonicalIdentifier}</td>
                  <td className="py-1.5 pr-3">User #{el.principalId} ({el.scopeType}{el.tenantId ? ` #${el.tenantId}` : ''})</td>
                  <td className="py-1.5 pr-3">{el.allowedMode} · max {el.maxDurationMinutes}m · quorum {el.requiredApprovers}</td>
                  <td className="py-1.5 pr-3 font-semibold">{el.status}</td>
                  <td className="py-1.5">
                    {!readOnly && el.status === 'ACTIVE' && (
                      <button type="button" disabled={busy} onClick={() => onRevoke(el.id, 'Administrative eligibility revocation', el.version)} className="text-red-700 font-semibold hover:underline">Revoke</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
};
