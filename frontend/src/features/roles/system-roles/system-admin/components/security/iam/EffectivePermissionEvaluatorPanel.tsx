import React, { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import { SCOPE_TYPES } from '../../../../data/iam-governance.data';
import type {
  EffectiveDecision, EffectiveResolution, EvaluationMode, ScopeType,
} from '../../../types/access-governance.types';
import type { EffectiveEvalPayload } from '../../../api/access-governance.api';

interface Props {
  contractVersion: string;
  permissionSuggestions: string[];
  resolution: EffectiveResolution | null;
  decision: EffectiveDecision | null;
  busy: boolean;
  onEvaluate: (mode: 'resolve' | 'evaluate' | 'shadow', payload: EffectiveEvalPayload) => void;
}

const EvaluatorOutput: React.FC<{
  resolution: EffectiveResolution | null;
  decision: EffectiveDecision | null;
}> = ({ resolution, decision }) => (
  <>
    {decision && (
      <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1">
        <p className="font-semibold text-slate-900">Enforced Outcome: <span className="font-mono">{decision.outcome}</span> (Candidate: {decision.candidateOutcome}) · Status: {decision.resolutionStatus}</p>
        <p className="text-slate-600 font-mono">Reason: {decision.reasonCode} · Authority: {decision.authorityReference}</p>
      </div>
    )}
    {resolution && (
      <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1">
        <p className="font-semibold text-slate-900">Resolution Status: {resolution.status} · Direct Roles: [{resolution.directRoles.join(', ') || 'None'}]</p>
        <p className="text-slate-600">Inherited: [{resolution.inheritedRoles.join(', ') || 'None'}] · Allows: {resolution.allows.length} · Denies: {resolution.denies.length}</p>
        {resolution.failures.length > 0 && <p className="text-red-700 font-mono">Failures: {resolution.failures.join(', ')}</p>}
      </div>
    )}
  </>
);

export const EffectivePermissionEvaluatorPanel: React.FC<Props> = ({
  contractVersion, permissionSuggestions, resolution, decision, busy, onEvaluate,
}) => {
  const [principalId, setPrincipalId] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [permission, setPermission] = useState('');
  const [scopeType, setScopeType] = useState<ScopeType>(SCOPE_TYPES[0]);

  const pId = Number(principalId);
  const tId = tenantId.trim() ? Number(tenantId) : undefined;
  const canRun = contractVersion.length > 0 && Number.isInteger(pId) && pId > 0 && permission.trim().length > 0 && (scopeType === 'PLATFORM' || (tId !== undefined && tId > 0));

  const buildPayload = (mode: EvaluationMode): EffectiveEvalPayload => ({
    requestId: globalThis.crypto?.randomUUID?.() ?? `ui-${Date.now()}`,
    principalId: pId,
    tenantId: tId,
    permission: permission.trim(),
    scopeType,
    mode,
    contractVersion,
  });

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <datalist id="iam-eval-perms">{permissionSuggestions.map((p) => <option key={p} value={p} />)}</datalist>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2"><ShieldCheck className="w-4 h-4 text-blue-600" /><h2 className="font-semibold text-sm text-slate-900">Effective Permission Resolver &amp; Shadow Evaluator</h2></div>
        <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-semibold text-slate-700">DIAGNOSTIC_ONLY · FAIL-CLOSED · v{contractVersion}</span>
      </div>
      <div className="grid gap-3 sm:grid-cols-4">
        <input type="number" min={1} value={principalId} onChange={(e) => setPrincipalId(e.target.value)} placeholder="Principal ID" aria-label="Principal ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <input type="number" min={1} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <input type="text" list="iam-eval-perms" value={permission} onChange={(e) => setPermission(e.target.value)} placeholder="Canonical permission key" aria-label="Canonical permission" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
        <select value={scopeType} onChange={(e) => setScopeType(e.target.value as ScopeType)} aria-label="Scope type" className="rounded-xl border border-slate-200 px-3 py-1.5">
          {SCOPE_TYPES.map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
      </div>
      <div className="flex flex-wrap gap-2">
        <button type="button" disabled={busy || !canRun} onClick={() => onEvaluate('resolve', buildPayload('CONTRIBUTION_RESOLUTION'))} className="rounded-xl border border-slate-200 bg-white px-3.5 py-2 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">Resolve Contributions</button>
        <button type="button" disabled={busy || !canRun} onClick={() => onEvaluate('evaluate', buildPayload('PERMISSION_INSPECTION'))} className="rounded-xl bg-slate-900 px-3.5 py-2 font-semibold text-white hover:bg-slate-800 disabled:opacity-50">Evaluate Decision</button>
        <button type="button" disabled={busy || !canRun} onClick={() => onEvaluate('shadow', buildPayload('SHADOW_EVALUATION'))} className="rounded-xl bg-blue-600 px-3.5 py-2 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">Shadow Evaluate</button>
      </div>
      <EvaluatorOutput resolution={resolution} decision={decision} />
    </section>
  );
};
