import React, { useState } from 'react';
import { GitFork, Play } from 'lucide-react';
import { RELATIONSHIP_TYPES } from '../../../../data/iam-governance.data';
import type {
  RelationshipType, RoleHierarchyDefinition, RoleHierarchyResolution,
} from '../../../types/access-governance.types';
import type { AddHierarchyEdgePayload, CreateHierarchyPayload } from '../../../api/access-governance.api';

interface Props {
  definition: RoleHierarchyDefinition | null;
  validation: { valid: boolean; errors: string[] } | null;
  resolution: RoleHierarchyResolution | null;
  roleSuggestions: string[];
  busy: boolean;
  onResolve: (tenantId: number, role: string) => void;
  onCreateDraft: (payload: CreateHierarchyPayload) => void;
  onAddEdge: (defId: number, payload: AddHierarchyEdgePayload, tenantId?: number) => void;
  onValidate: (defId: number, tenantId?: number) => void;
  onPublish: (defId: number, tenantId?: number) => void;
}

const ResolverCard: React.FC<{
  tenantId: string; onTenantChange: (v: string) => void;
  resolution: RoleHierarchyResolution | null; busy: boolean;
  onResolve: (tenantId: number, role: string) => void;
}> = ({ tenantId, onTenantChange, resolution, busy, onResolve }) => {
  const [role, setRole] = useState('');
  const parsedTenant = Number(tenantId);
  const canResolve = Number.isInteger(parsedTenant) && parsedTenant > 0 && role.trim().length > 0;

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
      <div className="flex items-center gap-2"><GitFork className="w-4 h-4 text-blue-600" /><h2 className="font-semibold text-slate-900">Role Hierarchy Resolution</h2></div>
      <div className="grid gap-3 sm:grid-cols-2 text-xs">
        <label className="block"><span className="text-slate-600 font-medium">Tenant / Company ID</span><input type="number" min={1} value={tenantId} onChange={(e) => onTenantChange(e.target.value)} placeholder="Enter tenant ID" className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-1.5" /></label>
        <label className="block"><span className="text-slate-600 font-medium">Role Code</span><input type="text" list="iam-role-suggestions" value={role} onChange={(e) => setRole(e.target.value)} placeholder="Select or enter role" className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-1.5 font-mono" /></label>
      </div>
      <button type="button" disabled={busy || !canResolve} onClick={() => onResolve(parsedTenant, role.trim())} className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"><Play size={13} />Resolve Reachable Roles</button>
      {resolution && (
        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs space-y-1.5">
          <p className="font-semibold text-slate-900">{resolution.requestedRole} (Hierarchy v{resolution.hierarchyVersion})</p>
          <p className="text-slate-700">Reachable Roles: <span className="font-mono">{resolution.reachableRoles.join(', ') || 'None'}</span></p>
          {resolution.paths.length > 0 && <div className="text-slate-600 font-mono">{resolution.paths.map((p, idx) => <div key={idx}>{p.join(' -> ')}</div>)}</div>}
        </div>
      )}
    </section>
  );
};

export const RoleHierarchyPanel: React.FC<Props> = ({
  definition, validation, resolution, roleSuggestions, busy,
  onResolve, onCreateDraft, onAddEdge, onValidate, onPublish,
}) => {
  const [tenantId, setTenantId] = useState('');
  const [draftName, setDraftName] = useState('');
  const [inheritingRole, setInheritingRole] = useState('');
  const [inheritedRole, setInheritedRole] = useState('');
  const [relType, setRelType] = useState<RelationshipType>(RELATIONSHIP_TYPES[0]);
  const parsedTenant = Number(tenantId);
  const hasTenant = Number.isInteger(parsedTenant) && parsedTenant > 0;

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      <datalist id="iam-role-suggestions">{roleSuggestions.map((r) => <option key={r} value={r} />)}</datalist>
      <ResolverCard tenantId={tenantId} onTenantChange={setTenantId} resolution={resolution} busy={busy} onResolve={onResolve} />
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
        <h2 className="font-semibold text-sm text-slate-900">Draft &amp; Publish Role Hierarchy</h2>
        <div className="flex flex-wrap gap-2">
          <input type="text" value={draftName} onChange={(e) => setDraftName(e.target.value)} placeholder="Hierarchy draft name" className="flex-1 rounded-xl border border-slate-200 px-3 py-1.5" />
          <button type="button" disabled={busy || !hasTenant || !draftName.trim()} onClick={() => onCreateDraft({ tenantId: parsedTenant, name: draftName.trim() })} className="rounded-xl border border-slate-200 bg-slate-900 px-3 py-1.5 font-semibold text-white disabled:opacity-50">Create Draft</button>
        </div>
        {definition && (
          <div className="rounded-xl border border-slate-200 p-3 space-y-2.5 bg-slate-50">
            <div className="flex items-center justify-between"><span className="font-semibold text-slate-900">#{definition.id} {definition.name} (v{definition.version})</span><span className="rounded-full bg-blue-100 px-2.5 py-0.5 font-bold text-blue-800">{definition.status}</span></div>
            <div className="grid gap-2 sm:grid-cols-3">
              <input type="text" list="iam-role-suggestions" value={inheritingRole} onChange={(e) => setInheritingRole(e.target.value)} placeholder="Inheriting role" className="rounded-lg border border-slate-200 bg-white px-2.5 py-1 font-mono" />
              <input type="text" list="iam-role-suggestions" value={inheritedRole} onChange={(e) => setInheritedRole(e.target.value)} placeholder="Inherited role" className="rounded-lg border border-slate-200 bg-white px-2.5 py-1 font-mono" />
              <select value={relType} onChange={(e) => setRelType(e.target.value as RelationshipType)} className="rounded-lg border border-slate-200 bg-white px-2 py-1">
                {RELATIONSHIP_TYPES.map((rt) => <option key={rt} value={rt}>{rt}</option>)}
              </select>
            </div>
            <div className="flex flex-wrap gap-2">
              <button type="button" disabled={busy || !inheritingRole.trim() || !inheritedRole.trim()} onClick={() => onAddEdge(definition.id, { inheritingRole: inheritingRole.trim(), inheritedRole: inheritedRole.trim(), relationshipType: relType }, hasTenant ? parsedTenant : undefined)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold text-slate-700 disabled:opacity-50">Add Edge</button>
              <button type="button" disabled={busy} onClick={() => onValidate(definition.id, hasTenant ? parsedTenant : undefined)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold text-slate-700">Validate</button>
              <button type="button" disabled={busy} onClick={() => onPublish(definition.id, hasTenant ? parsedTenant : undefined)} className="rounded-lg bg-emerald-600 px-2.5 py-1 font-semibold text-white">Publish</button>
            </div>
            {validation && <p className={validation.valid ? 'text-emerald-700 font-semibold' : 'text-red-700 font-semibold'}>Validation: {validation.valid ? 'VALID' : `INVALID (${validation.errors.join(', ')})`}</p>}
          </div>
        )}
      </section>
    </div>
  );
};
