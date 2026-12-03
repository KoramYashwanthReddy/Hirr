import React, { useState } from 'react';
import type {
  CompliancePolicyItem,
  ComplianceScopeType,
  CreateComplianceControlPayload,
  CreateCompliancePolicyPayload,
  FrameworkCode,
} from '../../../types/compliance-governance.types';

interface Props {
  policies: CompliancePolicyItem[];
  busy: boolean;
  readOnly: boolean;
  onCreatePolicy: (payload: CreateCompliancePolicyPayload) => Promise<void>;
  onApprovePolicy: (id: number, version: number) => Promise<void>;
  onCreateControl: (payload: CreateComplianceControlPayload) => Promise<void>;
}

export const CompliancePoliciesAndControlsPanel: React.FC<Props> = ({
  policies,
  busy,
  readOnly,
  onCreatePolicy,
  onApprovePolicy,
  onCreateControl,
}) => {
  const [policyCode, setPolicyCode] = useState('');
  const [policyTitle, setPolicyTitle] = useState('');
  const [policyVersion, setPolicyVersion] = useState('1.0.0');
  const [controlCode, setControlCode] = useState('');
  const [frameworkCode, setFrameworkCode] = useState<FrameworkCode>('ISO_27001');
  const [requirementRef, setRequirementRef] = useState('A.5.15');
  const [controlTitle, setControlTitle] = useState('');
  const [ownerIdText, setOwnerIdText] = useState('1');
  const [scopeType, setScopeType] = useState<ComplianceScopeType>('PLATFORM');
  const [tenantIdText, setTenantIdText] = useState('');

  const submitPolicy = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!policyCode.trim() || !policyTitle.trim()) return;
    await onCreatePolicy({
      policyCode: policyCode.trim().toUpperCase(),
      title: policyTitle.trim(),
      policyVersion,
      scopeType,
      tenantId: scopeType === 'COMPANY' && tenantIdText ? Number(tenantIdText) : undefined,
      retentionDays: 365,
      reviewFrequencyDays: 90,
    });
    setPolicyCode('');
    setPolicyTitle('');
  };

  const submitControl = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!controlCode.trim() || !controlTitle.trim()) return;
    await onCreateControl({
      controlCode: controlCode.trim().toUpperCase(),
      frameworkCode,
      frameworkVersion: '2022',
      requirementRef: requirementRef.trim(),
      title: controlTitle.trim(),
      description: `${frameworkCode} ${requirementRef.trim()} access governance control`,
      controlDomain: 'IAM_ACCESS_CONTROL',
      scopeType,
      tenantId: scopeType === 'COMPANY' && tenantIdText ? Number(tenantIdText) : undefined,
      ownerId: Number(ownerIdText || '1'),
    });
    setControlCode('');
    setControlTitle('');
  };

  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
          Compliance Policies ({policies.length})
        </h3>
        {!readOnly && (
          <form onSubmit={(e) => void submitPolicy(e)} className="mt-3 grid grid-cols-2 gap-2 text-xs">
            <input
              type="text"
              placeholder="Policy code (e.g. COMP_AC_01)"
              value={policyCode}
              onChange={(e) => setPolicyCode(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <input
              type="text"
              placeholder="Policy title"
              value={policyTitle}
              onChange={(e) => setPolicyTitle(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <input
              type="text"
              placeholder="Version"
              value={policyVersion}
              onChange={(e) => setPolicyVersion(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <select
              value={scopeType}
              onChange={(e) => setScopeType(e.target.value as ComplianceScopeType)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="PLATFORM">PLATFORM</option>
              <option value="COMPANY">COMPANY</option>
            </select>
            <button
              type="submit"
              disabled={busy}
              className="col-span-2 rounded-lg bg-blue-600 px-3 py-1.5 font-medium text-white hover:bg-blue-700 disabled:opacity-50"
            >
              Register Compliance Policy
            </button>
          </form>
        )}
        <ul className="mt-3 max-h-36 space-y-1.5 overflow-y-auto text-xs">
          {policies.map((p) => (
            <li key={p.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-2.5 py-1.5 dark:bg-slate-800/60">
              <span>{p.policyCode} v{p.policyVersion} · {p.status}</span>
              {!readOnly && p.status === 'DRAFT' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => void onApprovePolicy(p.id, p.version)}
                  className="rounded bg-emerald-600 px-2 py-0.5 text-white hover:bg-emerald-700"
                >
                  Approve
                </button>
              )}
            </li>
          ))}
        </ul>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">Map Regulatory Control</h3>
        {!readOnly ? (
          <form onSubmit={(e) => void submitControl(e)} className="mt-3 grid grid-cols-2 gap-2 text-xs">
            <input
              type="text"
              placeholder="Control code (e.g. CTRL-IAM-01)"
              value={controlCode}
              onChange={(e) => setControlCode(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <select
              value={frameworkCode}
              onChange={(e) => setFrameworkCode(e.target.value as FrameworkCode)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="ISO_27001">ISO_27001</option>
              <option value="SOC_2">SOC_2</option>
              <option value="GDPR">GDPR</option>
              <option value="DPDP_ACT">DPDP_ACT</option>
              <option value="CUSTOM">CUSTOM</option>
            </select>
            <input
              type="text"
              placeholder="Requirement ref (e.g. A.5.15)"
              value={requirementRef}
              onChange={(e) => setRequirementRef(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <input
              type="text"
              placeholder="Control title"
              value={controlTitle}
              onChange={(e) => setControlTitle(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <input
              type="number"
              placeholder="Owner User ID"
              value={ownerIdText}
              onChange={(e) => setOwnerIdText(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            {scopeType === 'COMPANY' && (
              <input
                type="number"
                placeholder="Tenant ID"
                value={tenantIdText}
                onChange={(e) => setTenantIdText(e.target.value)}
                className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
                required
              />
            )}
            <button
              type="submit"
              disabled={busy}
              className="col-span-2 rounded-lg bg-slate-900 px-3 py-1.5 font-medium text-white hover:bg-slate-800 dark:bg-blue-600"
            >
              Map Framework Control
            </button>
          </form>
        ) : (
          <p className="mt-3 text-xs text-slate-500">Read-only audit mode: control mapping disabled.</p>
        )}
      </div>
    </div>
  );
};
