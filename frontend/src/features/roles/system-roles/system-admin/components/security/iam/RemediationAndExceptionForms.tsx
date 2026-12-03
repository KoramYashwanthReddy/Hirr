import React, { useState } from 'react';
import type {
  CreateRemediationCasePayload,
  GovernanceScopeType,
  RemediationSourceType,
  RequestExceptionPayload,
  SeverityLevel,
  TargetType,
} from '../../../types/remediation-governance.types';

interface Props {
  busy: boolean;
  readOnly: boolean;
  onCreateCase: (payload: CreateRemediationCasePayload) => Promise<void>;
  onRequestException: (payload: RequestExceptionPayload) => Promise<void>;
}

export const RemediationAndExceptionForms: React.FC<Props> = ({
  busy,
  readOnly,
  onCreateCase,
  onRequestException,
}) => {
  const [principalIdText, setPrincipalIdText] = useState('10');
  const [canonicalId, setCanonicalId] = useState('COMPANY:RECRUITER');
  const [severity, setSeverity] = useState<SeverityLevel>('HIGH');
  const [scopeType, setScopeType] = useState<GovernanceScopeType>('PLATFORM');
  const [tenantIdText, setTenantIdText] = useState('');
  const [policyRef, setPolicyRef] = useState('POL_SOD_01');
  const [justification, setJustification] = useState('');
  const [compensatingControl, setCompensatingControl] = useState('');

  if (readOnly) return null;

  const submitCase = async (e: React.FormEvent) => {
    e.preventDefault();
    const due = new Date(Date.now() + 7 * 86400_000).toISOString();
    await onCreateCase({
      sourceType: 'MANUAL' as RemediationSourceType,
      principalId: Number(principalIdText || '10'),
      scopeType,
      tenantId: scopeType === 'COMPANY' && tenantIdText ? Number(tenantIdText) : undefined,
      targetType: 'ROLE_ASSIGNMENT' as TargetType,
      canonicalIdentifier: canonicalId.trim(),
      severity,
      dueAt: due,
    });
  };

  const submitException = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!justification.trim() || !compensatingControl.trim()) return;
    const now = new Date();
    const exp = new Date(now.getTime() + 14 * 86400_000);
    await onRequestException({
      policyReference: policyRef.trim(),
      principalId: Number(principalIdText || '10'),
      scopeType,
      tenantId: scopeType === 'COMPANY' && tenantIdText ? Number(tenantIdText) : undefined,
      targetType: 'ROLE_ASSIGNMENT',
      canonicalIdentifier: canonicalId.trim(),
      resourceScope: 'GLOBAL',
      businessJustification: justification.trim(),
      compensatingControl: compensatingControl.trim(),
      evidenceReference: 'evd://manual-review',
      riskLevel: severity,
      effectiveFrom: now.toISOString(),
      expiresAt: exp.toISOString(),
    });
    setJustification('');
    setCompensatingControl('');
  };

  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <form onSubmit={(e) => void submitCase(e)} className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">Create Remediation Case</h3>
        <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
          <input
            type="number"
            placeholder="Principal ID"
            value={principalIdText}
            onChange={(e) => setPrincipalIdText(e.target.value)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            required
          />
          <input
            type="text"
            placeholder="Canonical identifier"
            value={canonicalId}
            onChange={(e) => setCanonicalId(e.target.value)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            required
          />
          <select
            value={severity}
            onChange={(e) => setSeverity(e.target.value as SeverityLevel)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="LOW">LOW</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="HIGH">HIGH</option>
            <option value="CRITICAL">CRITICAL</option>
          </select>
          <select
            value={scopeType}
            onChange={(e) => setScopeType(e.target.value as GovernanceScopeType)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="PLATFORM">PLATFORM</option>
            <option value="COMPANY">COMPANY</option>
          </select>
          {scopeType === 'COMPANY' && (
            <input
              type="number"
              placeholder="Tenant ID"
              value={tenantIdText}
              onChange={(e) => setTenantIdText(e.target.value)}
              className="col-span-2 rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
          )}
          <button type="submit" disabled={busy} className="col-span-2 rounded-lg bg-blue-600 px-3 py-1.5 font-medium text-white hover:bg-blue-700">
            Open Remediation Case
          </button>
        </div>
      </form>

      <form onSubmit={(e) => void submitException(e)} className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">Request Policy Exception</h3>
        <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
          <input
            type="text"
            placeholder="Policy reference"
            value={policyRef}
            onChange={(e) => setPolicyRef(e.target.value)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            required
          />
          <input
            type="text"
            placeholder="Business justification"
            value={justification}
            onChange={(e) => setJustification(e.target.value)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            required
          />
          <input
            type="text"
            placeholder="Compensating security control"
            value={compensatingControl}
            onChange={(e) => setCompensatingControl(e.target.value)}
            className="col-span-2 rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            required
          />
          <button type="submit" disabled={busy} className="col-span-2 rounded-lg bg-slate-900 px-3 py-1.5 font-medium text-white hover:bg-slate-800 dark:bg-blue-600">
            Submit Exception Request
          </button>
        </div>
      </form>
    </div>
  );
};
