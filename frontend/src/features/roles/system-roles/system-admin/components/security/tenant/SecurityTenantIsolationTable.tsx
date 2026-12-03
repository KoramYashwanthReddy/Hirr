import React, { useState } from 'react';
import { TenantSecuritySummary, TenantSecurityPolicy, TenantCrossCompanyAuth } from '../../../types/system-admin-security.types';
import { Layers, ShieldCheck, Plus, Trash2 } from 'lucide-react';

interface Props {
  summary: TenantSecuritySummary | null;
  policies: TenantSecurityPolicy[];
  grants: TenantCrossCompanyAuth[];
  loading: boolean;
  onGrantAccess: (payload: { sourceCompanyId: number; targetCompanyId: number; purpose: string }) => Promise<void>;
  onRevokeAccess: (authId: string) => Promise<void>;
}

export const SecurityTenantIsolationTable: React.FC<Props> = ({
  summary,
  policies,
  grants,
  loading,
  onGrantAccess,
  onRevokeAccess,
}) => {
  const [sourceId, setSourceId] = useState('');
  const [targetId, setTargetId] = useState('');
  const [purpose, setPurpose] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleGrant = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!sourceId || !targetId || !purpose) return;
    setSubmitting(true);
    try {
      await onGrantAccess({ sourceCompanyId: Number(sourceId), targetCompanyId: Number(targetId), purpose });
      setSourceId('');
      setTargetId('');
      setPurpose('');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ISOLATION MODE</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-emerald-600">{summary?.enforcementMode || 'FAIL_CLOSED'}</div>
          <p className="text-xs text-slate-500 mt-1">Zero cross-tenant data leakage</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ACTIVE GRANTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{grants.length}</div>
          <p className="text-xs text-slate-500 mt-1">Dual-control authorized cross-tenant bridges</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">BLOCKED VIOLATIONS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-purple-600">{summary?.blockedViolationAttempts ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">IDOR &amp; cross-tenant attempts blocked</p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <Layers className="w-4 h-4 text-blue-600" />
            Active Cross-Company Access Grants
          </h3>
          <div className="divide-y divide-slate-100">
            {grants.length === 0 ? (
              <p className="py-6 text-center text-xs text-slate-400">No active cross-company grants. Perfect tenant isolation enforced.</p>
            ) : (
              grants.map((g) => (
                <div key={g.authId} className="py-3 flex items-center justify-between">
                  <div>
                    <div className="text-xs font-bold text-slate-900">Tenant #{g.sourceCompanyId} → Tenant #{g.targetCompanyId}</div>
                    <div className="text-[11px] text-slate-500">{g.purpose} • Granted by {g.grantedBy}</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => onRevokeAccess(g.authId)}
                    className="p-1.5 rounded-lg text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <Plus className="w-4 h-4 text-emerald-600" />
            Authorize Cross-Company Bridge
          </h3>
          <form onSubmit={handleGrant} className="space-y-4 text-xs">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Source Company ID</label>
              <input
                type="number"
                required
                value={sourceId}
                onChange={(e) => setSourceId(e.target.value)}
                placeholder="101"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Target Company ID</label>
              <input
                type="number"
                required
                value={targetId}
                onChange={(e) => setTargetId(e.target.value)}
                placeholder="102"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Operational Purpose</label>
              <textarea
                required
                rows={2}
                value={purpose}
                onChange={(e) => setPurpose(e.target.value)}
                placeholder="Auditor joint review..."
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 rounded-xl font-bold bg-blue-600 hover:bg-blue-700 text-white transition-colors cursor-pointer"
            >
              {submitting ? 'Granting...' : 'Grant Cross-Company Access'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};
