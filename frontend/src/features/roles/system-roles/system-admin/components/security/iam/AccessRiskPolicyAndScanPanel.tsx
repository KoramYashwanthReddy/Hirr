import React, { useState } from 'react';
import type {
  CreateRiskPolicyPayload,
  RiskCategory,
  RiskPolicyItem,
  RiskScanItem,
  RiskScopeType,
  RiskSeverity,
  RunRiskScanPayload,
} from '../../../types/access-risk.types';

interface Props {
  policies: RiskPolicyItem[];
  scans: RiskScanItem[];
  busy: boolean;
  readOnly: boolean;
  onCreatePolicy: (payload: CreateRiskPolicyPayload) => Promise<void>;
  onRunScan: (payload: RunRiskScanPayload) => Promise<void>;
}

const CATEGORIES: RiskCategory[] = [
  'EXCESSIVE_PRIVILEGE',
  'UNUSED_PERMISSION',
  'INACTIVE_ACCOUNT',
  'ORPHANED_ASSIGNMENT',
  'TERMINATED_MEMBERSHIP',
  'PRIVILEGE_ACCUMULATION',
  'UNNECESSARY_PRIVILEGED',
  'EXPIRED_STALE_AUTHORITY',
];

export const AccessRiskPolicyAndScanPanel: React.FC<Props> = ({
  policies,
  scans,
  busy,
  readOnly,
  onCreatePolicy,
  onRunScan,
}) => {
  const [policyCode, setPolicyCode] = useState('');
  const [riskCategory, setRiskCategory] = useState<RiskCategory>('EXCESSIVE_PRIVILEGE');
  const [severity, setSeverity] = useState<RiskSeverity>('HIGH');
  const [scopeType, setScopeType] = useState<RiskScopeType>('PLATFORM');
  const [tenantIdText, setTenantIdText] = useState('');
  const [maxRolesText, setMaxRolesText] = useState('5');
  const [inactivityDaysText, setInactivityDaysText] = useState('90');
  const [scanScope, setScanScope] = useState<RiskScopeType>('PLATFORM');
  const [scanTenantText, setScanTenantText] = useState('');

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!policyCode.trim()) return;
    await onCreatePolicy({
      policyCode: policyCode.trim().toUpperCase(),
      riskCategory,
      severity,
      scopeType,
      tenantId: scopeType === 'COMPANY' && tenantIdText ? Number(tenantIdText) : undefined,
      maxRolesThreshold: riskCategory === 'EXCESSIVE_PRIVILEGE' ? Number(maxRolesText || '5') : undefined,
      inactivityDays: riskCategory === 'INACTIVE_ACCOUNT' ? Number(inactivityDaysText || '90') : undefined,
      excludeServiceAccounts: true,
      requireIndependentApproval: true,
    });
    setPolicyCode('');
  };

  const handleScan = async () => {
    await onRunScan({
      scopeType: scanScope,
      tenantId: scanScope === 'COMPANY' && scanTenantText ? Number(scanTenantText) : undefined,
      idempotencyKey: `ui-${scanScope}-${scanTenantText || 'platform'}-${Math.floor(Date.now() / 10000)}`,
    });
  };

  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
          Detection Policies ({policies.length})
        </h3>
        {!readOnly && (
          <form onSubmit={(e) => void handleCreate(e)} className="mt-3 grid grid-cols-2 gap-2 text-xs">
            <input
              type="text"
              placeholder="Policy code (e.g. POL_EXCESS_5)"
              value={policyCode}
              onChange={(e) => setPolicyCode(e.target.value)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
              required
            />
            <select
              value={riskCategory}
              onChange={(e) => setRiskCategory(e.target.value as RiskCategory)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            >
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
            <select
              value={severity}
              onChange={(e) => setSeverity(e.target.value as RiskSeverity)}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="LOW">LOW</option>
              <option value="MEDIUM">MEDIUM</option>
              <option value="HIGH">HIGH</option>
              <option value="CRITICAL">CRITICAL</option>
            </select>
            <select
              value={scopeType}
              onChange={(e) => setScopeType(e.target.value as RiskScopeType)}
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
                className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
                required
              />
            )}
            {riskCategory === 'EXCESSIVE_PRIVILEGE' && (
              <input
                type="number"
                placeholder="Max roles threshold"
                value={maxRolesText}
                onChange={(e) => setMaxRolesText(e.target.value)}
                className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
                required
              />
            )}
            {riskCategory === 'INACTIVE_ACCOUNT' && (
              <input
                type="number"
                placeholder="Inactivity days"
                value={inactivityDaysText}
                onChange={(e) => setInactivityDaysText(e.target.value)}
                className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
                required
              />
            )}
            <button
              type="submit"
              disabled={busy}
              className="col-span-2 rounded-lg bg-blue-600 px-3 py-1.5 font-medium text-white hover:bg-blue-700 disabled:opacity-50"
            >
              Add Detection Policy
            </button>
          </form>
        )}
        <ul className="mt-3 max-h-40 space-y-1.5 overflow-y-auto text-xs">
          {policies.map((p) => (
            <li key={p.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-2.5 py-1.5 dark:bg-slate-800/60">
              <span className="font-medium text-slate-800 dark:text-slate-100">
                {p.policyCode} · {p.riskCategory}
              </span>
              <span className="text-slate-500 dark:text-slate-400">
                {p.severity} · {p.scopeType}
              </span>
            </li>
          ))}
        </ul>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
            On-Demand & Scheduled Scans ({scans.length})
          </h3>
          {!readOnly && (
            <div className="flex items-center gap-2 text-xs">
              <select
                value={scanScope}
                onChange={(e) => setScanScope(e.target.value as RiskScopeType)}
                className="rounded-lg border border-slate-300 px-2 py-1 dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="PLATFORM">PLATFORM</option>
                <option value="COMPANY">COMPANY</option>
              </select>
              {scanScope === 'COMPANY' && (
                <input
                  type="number"
                  placeholder="Tenant ID"
                  value={scanTenantText}
                  onChange={(e) => setScanTenantText(e.target.value)}
                  className="w-24 rounded-lg border border-slate-300 px-2 py-1 dark:border-slate-700 dark:bg-slate-950"
                />
              )}
              <button
                type="button"
                disabled={busy}
                onClick={() => void handleScan()}
                className="rounded-lg bg-slate-900 px-3 py-1 font-medium text-white hover:bg-slate-800 disabled:opacity-50 dark:bg-blue-600 dark:hover:bg-blue-700"
              >
                Run Risk Scan
              </button>
            </div>
          )}
        </div>
        <ul className="mt-3 max-h-48 space-y-1.5 overflow-y-auto text-xs">
          {scans.map((s) => (
            <li key={s.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-2.5 py-1.5 dark:bg-slate-800/60">
              <span className="font-medium text-slate-800 dark:text-slate-100">
                {s.scanCode} ({s.scanMode})
              </span>
              <span className="text-slate-500 dark:text-slate-400">
                {s.status} · +{s.findingsDetected} / dedup {s.findingsDeduplicated}
              </span>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
};
