import React, { useState } from 'react';
import { UserPlus } from 'lucide-react';
import type { CreateJmlCasePayload } from '../../../api/jml-lifecycle.api';
import type { IdentityCategory, JmlCaseType, JmlScopeType } from '../../../types/jml-lifecycle.types';

interface Props {
  busy: boolean;
  readOnly: boolean;
  onCreate: (p: CreateJmlCasePayload) => void;
}

export const JmlCaseCreateForm: React.FC<Props> = ({ busy, readOnly, onCreate }) => {
  const [caseType, setCaseType] = useState<JmlCaseType>('JOINER');
  const [principalId, setPrincipalId] = useState('');
  const [scopeType, setScopeType] = useState<JmlScopeType>('COMPANY');
  const [tenantId, setTenantId] = useState('');
  const [identityCategory, setIdentityCategory] = useState<IdentityCategory>('COMPANY_MEMBER');
  const [department, setDepartment] = useState('');
  const [proposedRoles, setProposedRoles] = useState('');
  const [proposedPerms, setProposedPerms] = useState('');
  const [reassignmentTargetId, setReassignmentTargetId] = useState('');
  const [effectiveAt, setEffectiveAt] = useState(() => new Date().toISOString().slice(0, 16));
  const [justification, setJustification] = useState('');

  if (readOnly) return null;

  const parseCsv = (v: string) => v.split(',').map((s) => s.trim()).filter(Boolean);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!principalId || !justification.trim()) return;
    onCreate({
      caseType,
      principalId: Number(principalId),
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : Number(tenantId),
      identityCategory,
      department: department.trim() || undefined,
      proposedRoles: caseType === 'LEAVER' ? [] : parseCsv(proposedRoles),
      proposedPermissions: caseType === 'LEAVER' ? [] : parseCsv(proposedPerms),
      effectiveAt: new Date(effectiveAt).toISOString(),
      reassignmentTargetId: caseType === 'LEAVER' && reassignmentTargetId ? Number(reassignmentTargetId) : undefined,
      justification: justification.trim(),
    });
  };

  return (
    <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
      <div className="flex items-center gap-2">
        <UserPlus className="h-4 w-4 text-blue-600" />
        <h2 className="text-sm font-semibold text-slate-900">Create Joiner / Mover / Leaver / Rehire Case</h2>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <select value={caseType} onChange={(e) => setCaseType(e.target.value as JmlCaseType)} aria-label="JML Case Type" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="JOINER">JOINER (Onboarding)</option>
          <option value="MOVER">MOVER (Transition)</option>
          <option value="LEAVER">LEAVER (Offboarding)</option>
          <option value="REHIRE">REHIRE (Explicit Approval)</option>
        </select>
        <input type="number" min={1} required value={principalId} onChange={(e) => setPrincipalId(e.target.value)} placeholder="Principal User ID *" aria-label="Principal User ID" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <select value={scopeType} onChange={(e) => setScopeType(e.target.value as JmlScopeType)} aria-label="JML Scope" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="COMPANY">COMPANY</option>
          <option value="PLATFORM">PLATFORM</option>
        </select>
        <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="JML Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
        <select value={identityCategory} onChange={(e) => setIdentityCategory(e.target.value as IdentityCategory)} aria-label="Identity Category" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="COMPANY_MEMBER">COMPANY_MEMBER</option>
          <option value="RECRUITER">RECRUITER</option>
          <option value="EMPLOYEE">EMPLOYEE</option>
          <option value="SUPPORT_PERSONNEL">SUPPORT_PERSONNEL</option>
          <option value="ADMINISTRATOR">ADMINISTRATOR</option>
        </select>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <input type="text" value={department} onChange={(e) => setDepartment(e.target.value)} placeholder="Department / Team (optional)" aria-label="Department" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        {caseType !== 'LEAVER' ? (
          <>
            <input type="text" value={proposedRoles} onChange={(e) => setProposedRoles(e.target.value)} placeholder="Proposed roles (comma-separated)" aria-label="Proposed roles" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
            <input type="text" value={proposedPerms} onChange={(e) => setProposedPerms(e.target.value)} placeholder="Proposed permissions (comma-separated)" aria-label="Proposed permissions" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          </>
        ) : (
          <input type="number" min={1} value={reassignmentTargetId} onChange={(e) => setReassignmentTargetId(e.target.value)} placeholder="Ownership Reassignment User ID" aria-label="Reassignment Target User ID" className="sm:col-span-2 rounded-xl border border-slate-200 px-3 py-1.5" />
        )}
        <input type="datetime-local" required value={effectiveAt} onChange={(e) => setEffectiveAt(e.target.value)} aria-label="Effective UTC time" className="rounded-xl border border-slate-200 px-3 py-1.5" />
      </div>
      <div className="grid gap-3 sm:grid-cols-4">
        <input type="text" required maxLength={500} value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Lifecycle justification *" aria-label="Lifecycle justification" className="sm:col-span-3 rounded-xl border border-slate-200 px-3 py-1.5" />
        <button type="submit" disabled={busy} className="rounded-xl bg-blue-600 px-4 py-2 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">Create Lifecycle Case</button>
      </div>
    </form>
  );
};
