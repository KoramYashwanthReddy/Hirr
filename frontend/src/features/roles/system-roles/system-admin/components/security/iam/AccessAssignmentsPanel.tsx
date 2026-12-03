import React, { useState } from 'react';
import { Search, UserCheck } from 'lucide-react';
import { ASSIGNMENT_SOURCES, GRANT_EFFECTS, SCOPE_TYPES } from '../../../../data/iam-governance.data';
import type { AssignmentSource, GrantEffect, PrincipalAccessResponse, ScopeType } from '../../../types/access-governance.types';
import type { CreatePermissionGrantPayload, CreateRoleAssignmentPayload } from '../../../api/access-governance.api';

interface Props {
  principalAccess: PrincipalAccessResponse | null;
  roleSuggestions: string[];
  permissionSuggestions: string[];
  busy: boolean;
  onInspect: (principalId: number, tenantId?: number | null) => void;
  onAssignRole: (payload: CreateRoleAssignmentPayload) => void;
  onGrantPermission: (payload: CreatePermissionGrantPayload) => void;
  onMutate: (kind: 'suspendRole' | 'revokeRole' | 'suspendPermission' | 'revokePermission', id: number, expectedVersion: number, reason: string, principalId: number, tenantId?: number | null) => void;
}

const AssignmentMutations: React.FC<{
  principalId: number | null; tenantId: number | null; scopeType: ScopeType;
  source: AssignmentSource; reason: string; busy: boolean;
  onAssignRole: (p: CreateRoleAssignmentPayload) => void;
  onGrantPermission: (p: CreatePermissionGrantPayload) => void;
}> = ({ principalId, tenantId, scopeType, source, reason, busy, onAssignRole, onGrantPermission }) => {
  const [canonicalRole, setCanonicalRole] = useState('');
  const [canonicalPerm, setCanonicalPerm] = useState('');
  const [effect, setEffect] = useState<GrantEffect>(GRANT_EFFECTS[0]);
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const baseValid = principalId !== null && reason.trim().length > 0 && (scopeType === 'PLATFORM' || tenantId !== null);
  const temporalValid = !expiresAt || (!!effectiveFrom && new Date(expiresAt).getTime() > new Date(effectiveFrom).getTime());
  const toUtc = (value: string) => value ? new Date(value).toISOString() : undefined;

  return (
    <div className="grid gap-3 lg:grid-cols-2 border-t border-slate-100 pt-4 text-xs">
      <div className="rounded-xl bg-slate-50 p-3 space-y-2">
        <p className="font-semibold text-slate-900">Create Scoped Role Assignment</p>
        <input type="text" list="iam-assign-roles" value={canonicalRole} onChange={(e) => setCanonicalRole(e.target.value)} placeholder="Canonical role code" className="w-full rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 font-mono" />
        <button type="button" disabled={busy || !baseValid || !temporalValid || !canonicalRole.trim()} onClick={() => principalId && onAssignRole({ principalId, canonicalRole: canonicalRole.trim(), scopeType, tenantId: tenantId ?? undefined, source, justification: reason.trim(), effectiveFrom: toUtc(effectiveFrom), expiresAt: toUtc(expiresAt) })} className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">Assign Role</button>
      </div>
      <div className="rounded-xl bg-slate-50 p-3 space-y-2">
        <p className="font-semibold text-slate-900">Create Direct Permission Grant / Deny</p>
        <div className="grid gap-2 sm:grid-cols-2">
          <input type="text" list="iam-assign-perms" value={canonicalPerm} onChange={(e) => setCanonicalPerm(e.target.value)} placeholder="Canonical permission key" className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 font-mono" />
          <select value={effect} onChange={(e) => setEffect(e.target.value as GrantEffect)} className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5">
            {GRANT_EFFECTS.map((ef) => <option key={ef} value={ef}>{ef}</option>)}
          </select>
        </div>
        <button type="button" disabled={busy || !baseValid || !temporalValid || !canonicalPerm.trim()} onClick={() => principalId && onGrantPermission({ principalId, canonicalPermission: canonicalPerm.trim(), scopeType, tenantId: tenantId ?? undefined, source, effect, justification: reason.trim(), effectiveFrom: toUtc(effectiveFrom), expiresAt: toUtc(expiresAt) })} className="rounded-lg bg-indigo-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">Create Grant / Deny</button>
      </div>
      <div className="lg:col-span-2 grid gap-2 sm:grid-cols-2">
        <label className="grid gap-1">Start (local time; submitted as UTC)<input type="datetime-local" value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5" /></label>
        <label className="grid gap-1">Expires (local time; submitted as UTC)<input type="datetime-local" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5" /></label>
      </div>
    </div>
  );
};

const PrincipalAssignmentsTable: React.FC<{
  principalAccess: PrincipalAccessResponse; tenantId: number | null; reason: string; busy: boolean;
  onMutate: Props['onMutate'];
}> = ({ principalAccess, tenantId, reason, busy, onMutate }) => (
  <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
    <h3 className="font-semibold text-sm text-slate-900">Assignments for Principal #{principalAccess.principalId}</h3>
    <div className="overflow-x-auto">
      <table className="w-full text-left">
        <thead><tr className="border-b text-slate-500"><th className="py-1.5 pr-3">Role / Permission</th><th className="py-1.5 pr-3">Scope</th><th className="py-1.5 pr-3">Status</th><th className="py-1.5">Actions</th></tr></thead>
        <tbody>
          {principalAccess.roleAssignments.map((r) => (
            <tr key={`r-${r.id}`} className="border-b border-slate-100">
              <td className="py-1.5 pr-3 font-mono font-semibold text-slate-900">{r.canonicalRole}</td>
              <td className="py-1.5 pr-3">{r.scopeType} {r.tenantId ? `#${r.tenantId}` : ''}</td>
              <td className="py-1.5 pr-3">{r.status} (v{r.version}) {r.expiresAt ? `until ${new Date(r.expiresAt).toLocaleString()}` : ''}</td>
              <td className="py-1.5 space-x-2">
                <button type="button" disabled={busy || !reason.trim()} onClick={() => onMutate('suspendRole', r.id, r.version, reason.trim(), principalAccess.principalId, tenantId)} className="text-amber-700 font-semibold hover:underline disabled:opacity-40">Suspend</button>
                <button type="button" disabled={busy || !reason.trim()} onClick={() => onMutate('revokeRole', r.id, r.version, reason.trim(), principalAccess.principalId, tenantId)} className="text-red-700 font-semibold hover:underline disabled:opacity-40">Revoke</button>
              </td>
            </tr>
          ))}
          {principalAccess.permissionGrants.map((g) => (
            <tr key={`g-${g.id}`} className="border-b border-slate-100">
              <td className="py-1.5 pr-3 font-mono text-slate-800">{g.canonicalPermission} ({g.effect})</td>
              <td className="py-1.5 pr-3">{g.scopeType} {g.tenantId ? `#${g.tenantId}` : ''}</td>
              <td className="py-1.5 pr-3">{g.status} (v{g.version}) {g.expiresAt ? `until ${new Date(g.expiresAt).toLocaleString()}` : ''}</td>
              <td className="py-1.5 space-x-2">
                <button type="button" disabled={busy || !reason.trim()} onClick={() => onMutate('suspendPermission', g.id, g.version, reason.trim(), principalAccess.principalId, tenantId)} className="text-amber-700 font-semibold hover:underline disabled:opacity-40">Suspend</button>
                <button type="button" disabled={busy || !reason.trim()} onClick={() => onMutate('revokePermission', g.id, g.version, reason.trim(), principalAccess.principalId, tenantId)} className="text-red-700 font-semibold hover:underline disabled:opacity-40">Revoke</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </section>
);

export const AccessAssignmentsPanel: React.FC<Props> = ({
  principalAccess, roleSuggestions, permissionSuggestions, busy, onInspect, onAssignRole, onGrantPermission, onMutate,
}) => {
  const [principalId, setPrincipalId] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [scopeType, setScopeType] = useState<ScopeType>(SCOPE_TYPES[0]);
  const [source, setSource] = useState<AssignmentSource>(ASSIGNMENT_SOURCES[0]);
  const [reason, setReason] = useState('');
  const pId = Number(principalId) > 0 ? Number(principalId) : null;
  const tId = tenantId.trim() && Number(tenantId) > 0 ? Number(tenantId) : null;

  return (
    <div className="space-y-5">
      <datalist id="iam-assign-roles">{roleSuggestions.map((r) => <option key={r} value={r} />)}</datalist>
      <datalist id="iam-assign-perms">{permissionSuggestions.map((p) => <option key={p} value={p} />)}</datalist>
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
        <div className="flex items-center gap-2"><UserCheck className="w-4 h-4 text-blue-600" /><h2 className="font-semibold text-slate-900">Principal Access Assignment Inspector</h2></div>
        <div className="grid gap-3 sm:grid-cols-5 text-xs">
          <input type="number" min={1} value={principalId} onChange={(e) => setPrincipalId(e.target.value)} placeholder="Principal User ID" aria-label="Principal User ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <input type="number" min={1} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID (optional)" aria-label="Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          <select aria-label="Scope type" value={scopeType} onChange={(e) => setScopeType(e.target.value as ScopeType)} className="rounded-xl border border-slate-200 px-3 py-1.5">{SCOPE_TYPES.map((s) => <option key={s} value={s}>{s}</option>)}</select>
          <select aria-label="Assignment source" value={source} onChange={(e) => setSource(e.target.value as AssignmentSource)} className="rounded-xl border border-slate-200 px-3 py-1.5">{ASSIGNMENT_SOURCES.map((src) => <option key={src} value={src}>{src}</option>)}</select>
          <button type="button" disabled={busy || pId === null} onClick={() => pId && onInspect(pId, tId)} className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2 font-semibold text-white hover:bg-slate-800 disabled:opacity-50"><Search size={13} />Inspect</button>
        </div>
        <input type="text" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Audit justification / reason (required for create, suspend, or revoke)" aria-label="Audit justification" className="w-full rounded-xl border border-slate-200 px-3 py-1.5 text-xs" />
        <AssignmentMutations principalId={pId} tenantId={tId} scopeType={scopeType} source={source} reason={reason} busy={busy} onAssignRole={onAssignRole} onGrantPermission={onGrantPermission} />
      </section>
      {principalAccess && <PrincipalAssignmentsTable principalAccess={principalAccess} tenantId={tId} reason={reason} busy={busy} onMutate={onMutate} />}
    </div>
  );
};
