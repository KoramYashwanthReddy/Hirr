import React, { useState } from 'react';
import { PlusCircle } from 'lucide-react';
import type {
  AccessTier,
  CreateTemporalAccessPayload,
  TemporalGrantEffect,
  TemporalScopeType,
  TemporalTargetType,
} from '../../../types/temporal-access.types';

interface Props {
  busy: boolean;
  readOnly: boolean;
  onCreate: (payload: CreateTemporalAccessPayload) => void;
}

const TIER_LIMIT_HINTS: Record<AccessTier, string> = {
  STANDARD: 'Max 7 days (168h)',
  SENSITIVE: 'Max 24 hours',
  JIT_PROTECTED: 'Max 4 hours (explicit authorization required)',
  BREAK_GLASS: 'Max 60 minutes (explicit authorization required)',
};

const TIER_DEFAULT_MINUTES: Record<AccessTier, number> = {
  STANDARD: 24 * 60,
  SENSITIVE: 8 * 60,
  JIT_PROTECTED: 120,
  BREAK_GLASS: 30,
};

function toLocalInput(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export const TemporalAccessCreateForm: React.FC<Props> = ({ busy, readOnly, onCreate }) => {
  const [principalId, setPrincipalId] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [scopeType, setScopeType] = useState<TemporalScopeType>('COMPANY');
  const [resourceType, setResourceType] = useState('');
  const [resourceId, setResourceId] = useState('');
  const [organizationUnit, setOrganizationUnit] = useState('');
  const [targetType, setTargetType] = useState<TemporalTargetType>('ROLE');
  const [canonicalIdentifier, setCanonicalIdentifier] = useState('');
  const [grantEffect, setGrantEffect] = useState<TemporalGrantEffect>('ALLOW');
  const [accessTier, setAccessTier] = useState<AccessTier>('STANDARD');
  const [effectiveFrom, setEffectiveFrom] = useState(() => toLocalInput(new Date(Date.now() + 60_000)));
  const [expiresAt, setExpiresAt] = useState(() => toLocalInput(new Date(Date.now() + 24 * 60 * 60_000)));
  const [justification, setJustification] = useState('');

  if (readOnly) return null;

  const applyDurationPreset = (tier: AccessTier) => {
    setAccessTier(tier);
    const startMs = effectiveFrom ? new Date(effectiveFrom).getTime() : Date.now() + 60_000;
    const endMs = startMs + TIER_DEFAULT_MINUTES[tier] * 60_000;
    setExpiresAt(toLocalInput(new Date(endMs)));
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const pId = Number(principalId);
    const tId = tenantId.trim() ? Number(tenantId) : undefined;
    if (!pId || !canonicalIdentifier.trim() || !justification.trim() || !effectiveFrom || !expiresAt) return;
    onCreate({
      principalId: pId,
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : tId,
      resourceType: scopeType === 'RESOURCE' ? resourceType.trim() : undefined,
      resourceId: scopeType === 'RESOURCE' ? resourceId.trim() : undefined,
      organizationUnit: scopeType === 'ORGANIZATION' ? organizationUnit.trim() : undefined,
      targetType,
      canonicalIdentifier: canonicalIdentifier.trim(),
      grantEffect,
      accessTier,
      effectiveFrom: new Date(effectiveFrom).toISOString(),
      expiresAt: new Date(expiresAt).toISOString(),
      justification: justification.trim(),
      submitImmediately: true,
    });
  };

  return (
    <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <PlusCircle className="h-4 w-4 text-blue-600" />
          <h2 className="text-sm font-semibold text-slate-900">Request Temporary Access</h2>
        </div>
        <span className="text-[11px] font-medium text-slate-500">{TIER_LIMIT_HINTS[accessTier]}</span>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <label className="grid gap-1 font-medium text-slate-700">
          Principal User ID *
          <input type="number" min={1} required value={principalId} onChange={(e) => setPrincipalId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Scope Type *
          <select value={scopeType} onChange={(e) => setScopeType(e.target.value as TemporalScopeType)} className="rounded-xl border border-slate-200 px-3 py-1.5 bg-white">
            <option value="COMPANY">COMPANY</option>
            <option value="RESOURCE">RESOURCE</option>
            <option value="ORGANIZATION">ORGANIZATION</option>
            <option value="PLATFORM">PLATFORM</option>
          </select>
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Tenant ID {scopeType === 'PLATFORM' ? '(N/A)' : '*'}
          <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Access Tier *
          <select value={accessTier} onChange={(e) => applyDurationPreset(e.target.value as AccessTier)} className="rounded-xl border border-slate-200 px-3 py-1.5 bg-white">
            <option value="STANDARD">STANDARD (max 7d)</option>
            <option value="SENSITIVE">SENSITIVE (max 24h)</option>
            <option value="JIT_PROTECTED">JIT_PROTECTED (max 4h)</option>
            <option value="BREAK_GLASS">BREAK_GLASS (max 60m)</option>
          </select>
        </label>
      </div>

      {scopeType === 'RESOURCE' && (
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="grid gap-1 font-medium text-slate-700">
            Resource Type *
            <input type="text" required value={resourceType} onChange={(e) => setResourceType(e.target.value)} placeholder="e.g. JOB_REQUISITION" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          </label>
          <label className="grid gap-1 font-medium text-slate-700">
            Resource ID *
            <input type="text" required value={resourceId} onChange={(e) => setResourceId(e.target.value)} placeholder="e.g. req-1042" className="rounded-xl border border-slate-200 px-3 py-1.5" />
          </label>
        </div>
      )}

      {scopeType === 'ORGANIZATION' && (
        <label className="grid gap-1 font-medium text-slate-700">
          Organization Unit *
          <input type="text" required value={organizationUnit} onChange={(e) => setOrganizationUnit(e.target.value)} placeholder="e.g. talent-acquisition-emea" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
      )}

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <label className="grid gap-1 font-medium text-slate-700">
          Target Type *
          <select value={targetType} onChange={(e) => setTargetType(e.target.value as TemporalTargetType)} className="rounded-xl border border-slate-200 px-3 py-1.5 bg-white">
            <option value="ROLE">ROLE</option>
            <option value="PERMISSION">PERMISSION</option>
          </select>
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Canonical Role / Permission *
          <input type="text" required value={canonicalIdentifier} onChange={(e) => setCanonicalIdentifier(e.target.value)} placeholder={targetType === 'ROLE' ? 'COMPANY:RECRUITER' : 'security.audit.read'} className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Start (Local; sent as UTC) *
          <input type="datetime-local" required value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
        <label className="grid gap-1 font-medium text-slate-700">
          Expires (Local; sent as UTC) *
          <input type="datetime-local" required value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
      </div>

      <div className="grid gap-3 sm:grid-cols-4 items-end">
        <label className="grid gap-1 font-medium text-slate-700">
          Effect
          <select value={grantEffect} onChange={(e) => setGrantEffect(e.target.value as TemporalGrantEffect)} className="rounded-xl border border-slate-200 px-3 py-1.5 bg-white">
            <option value="ALLOW">ALLOW</option>
            <option value="DENY">DENY</option>
          </select>
        </label>
        <label className="sm:col-span-2 grid gap-1 font-medium text-slate-700">
          Business Justification *
          <input type="text" required maxLength={500} value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Incident response, audit coverage, or scheduled rotation" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        </label>
        <button type="submit" disabled={busy} className="rounded-xl bg-blue-600 px-4 py-2 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">
          Submit Request
        </button>
      </div>
    </form>
  );
};
