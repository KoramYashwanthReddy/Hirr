import React, { useState } from 'react';
import { GitCompare } from 'lucide-react';
import type { CreateSodRulePayload } from '../../../api/sod-governance.api';
import type { ConflictStatus, EnforcementMode, SodConflict, SodRule, SodRuleType, SodScopeType } from '../../../types/sod-governance.types';

interface Props {
  rules: SodRule[];
  conflicts: SodConflict[];
  busy: boolean;
  readOnly: boolean;
  onCreateRule: (p: CreateSodRulePayload) => void;
  onRemediate: (id: number, status: ConflictStatus, notes: string, version: number) => void;
}

export const SodConflictMatrixPanel: React.FC<Props> = ({
  rules, conflicts, busy, readOnly, onCreateRule, onRemediate,
}) => {
  const [ruleCode, setRuleCode] = useState('');
  const [ruleType, setRuleType] = useState<SodRuleType>('STATIC_ROLE');
  const [subjectA, setSubjectA] = useState('');
  const [subjectB, setSubjectB] = useState('');
  const [scopeType, setScopeType] = useState<SodScopeType>('COMPANY');
  const [tenantId, setTenantId] = useState('');
  const [enforcementMode, setEnforcementMode] = useState<EnforcementMode>('BLOCK');
  const [notes, setNotes] = useState('');

  const handleRule = (e: React.FormEvent) => {
    e.preventDefault();
    if (!ruleCode.trim() || !subjectA.trim() || !subjectB.trim()) return;
    onCreateRule({
      ruleCode: ruleCode.trim(),
      ruleType,
      subjectA: subjectA.trim(),
      subjectB: subjectB.trim(),
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : Number(tenantId),
      enforcementMode,
      policyVersion: 'V1.0.0',
      approvalReference: 'CHG-SOD-RULE',
    });
  };

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4 text-xs">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <GitCompare className="h-4 w-4 text-rose-600" />
          <h2 className="text-sm font-semibold text-slate-900">Separation of Duties Conflict Matrix &amp; Remediation</h2>
        </div>
        <span className="text-[11px] text-slate-500">{rules.length} rules · {conflicts.length} conflicts</span>
      </div>

      {!readOnly && (
        <form onSubmit={handleRule} className="grid gap-2.5 sm:grid-cols-4 border-b border-slate-100 pb-4">
          <input type="text" required value={ruleCode} onChange={(e) => setRuleCode(e.target.value)} placeholder="Rule Code (e.g. SOD-001)" aria-label="Rule Code" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          <select value={ruleType} onChange={(e) => setRuleType(e.target.value as SodRuleType)} aria-label="Rule Type" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="STATIC_ROLE">STATIC_ROLE</option>
            <option value="STATIC_PERMISSION">STATIC_PERMISSION</option>
            <option value="DYNAMIC_SESSION">DYNAMIC_SESSION</option>
            <option value="HISTORICAL_TRANSACTION">HISTORICAL_TRANSACTION</option>
          </select>
          <input type="text" required value={subjectA} onChange={(e) => setSubjectA(e.target.value)} placeholder="Subject A (Role/Perm/Action)" aria-label="Subject A" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          <input type="text" required value={subjectB} onChange={(e) => setSubjectB(e.target.value)} placeholder="Subject B (Conflicting)" aria-label="Subject B" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
          <select value={scopeType} onChange={(e) => setScopeType(e.target.value as SodScopeType)} aria-label="Rule Scope" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="COMPANY">COMPANY</option>
            <option value="PLATFORM">PLATFORM</option>
          </select>
          <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="Rule Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
          <select value={enforcementMode} onChange={(e) => setEnforcementMode(e.target.value as EnforcementMode)} aria-label="Enforcement Mode" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
            <option value="BLOCK">BLOCK</option>
            <option value="INVESTIGATE">INVESTIGATE</option>
          </select>
          <button type="submit" disabled={busy} className="rounded-xl bg-slate-900 px-3 py-1.5 font-semibold text-white hover:bg-slate-800 disabled:opacity-50">Add SoD Rule</button>
        </form>
      )}

      {conflicts.length > 0 && (
        <div className="space-y-2">
          {!readOnly && (
            <input type="text" value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Conflict investigation / remediation notes" aria-label="Remediation notes" className="w-full rounded-xl border border-slate-200 px-3 py-1.5" />
          )}
          <div className="overflow-x-auto">
            <table className="w-full text-left">
              <thead><tr className="border-b text-slate-500"><th className="py-1.5 pr-3">Conflict</th><th className="py-1.5 pr-3">Type</th><th className="py-1.5 pr-3">Principal</th><th className="py-1.5 pr-3">Status</th><th className="py-1.5">Action</th></tr></thead>
              <tbody>
                {conflicts.map((c) => (
                  <tr key={c.id} className="border-b border-slate-100">
                    <td className="py-1.5 pr-3 font-mono">{c.subjectA} &lt;-&gt; {c.subjectB}</td>
                    <td className="py-1.5 pr-3">{c.conflictType}</td>
                    <td className="py-1.5 pr-3">User #{c.principalId}</td>
                    <td className="py-1.5 pr-3 font-semibold">{c.status}</td>
                    <td className="py-1.5 space-x-2">
                      {!readOnly && ['OPEN', 'UNDER_INVESTIGATION'].includes(c.status) && (
                        <>
                          <button type="button" disabled={busy} onClick={() => onRemediate(c.id, 'UNDER_INVESTIGATION', notes.trim() || 'Investigating conflict', c.version)} className="text-amber-700 font-semibold hover:underline">Investigate</button>
                          <button type="button" disabled={busy} onClick={() => onRemediate(c.id, 'REMEDIATED', notes.trim() || 'Conflict remediated', c.version)} className="text-emerald-700 font-semibold hover:underline">Remediate</button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </section>
  );
};
