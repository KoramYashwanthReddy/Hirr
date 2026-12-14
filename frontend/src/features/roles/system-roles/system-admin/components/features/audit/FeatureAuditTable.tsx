import React, { useState } from 'react';
import { Shield, Search, ShieldCheck, ShieldAlert, Eye, Download, CheckCircle2 } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureAuditItem } from '../../../types/system-admin-features.types';
import type { FeatureAuditStats, FeatureAuditVerifyIntegrity } from '../../../types/system-admin-features-diag.types';
import { AuditDetailDrawer } from './AuditDetailDrawer';
import { AuditIntegrityModal } from './AuditIntegrityModal';

interface Props {
  auditLogs: FeatureAuditItem[];
  stats: FeatureAuditStats | null;
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  category: string;
  onCategoryChange: (v: string) => void;
  outcome: string;
  onOutcomeChange: (v: string) => void;
  resourceType: string;
  onResourceTypeChange: (v: string) => void;
  securityOnly: boolean;
  onSecurityOnlyChange: (v: boolean) => void;
  page: number;
  total: number;
  onPageChange: (p: number) => void;
}

export const FeatureAuditTable: React.FC<Props> = ({
  auditLogs, stats, loading, search, onSearchChange, category, onCategoryChange,
  outcome, onOutcomeChange, resourceType, onResourceTypeChange, securityOnly,
  onSecurityOnlyChange, page, total, onPageChange,
}) => {
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [integrityReport, setIntegrityReport] = useState<FeatureAuditVerifyIntegrity | null>(null);
  const [verifying, setVerifying] = useState(false);

  const totalPages = Math.max(1, Math.ceil(total / 15));

  const handleVerify = async () => {
    setVerifying(true);
    try {
      const report = await systemAdminFeaturesApi.verifyAuditIntegrity();
      setIntegrityReport(report);
    } finally {
      setVerifying(false);
    }
  };

  const handleExport = async () => {
    const csv = await systemAdminFeaturesApi.exportAuditCsv({ search, category, outcome });
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `feature-audit-export.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'TOTAL AUDIT RECORDS', val: String(stats?.totalEvents ?? 0), tone: 'text-slate-900' },
          { label: 'SUCCESSFUL OPS', val: String(stats?.successCount ?? 0), tone: 'text-emerald-700' },
          { label: 'SECURITY EVENTS', val: String(stats?.securityEventsCount ?? 0), tone: 'text-amber-700' },
          { label: 'CHAIN INTEGRITY', val: stats?.integrityStatus || '—', tone: stats?.integrityStatus === 'TAMPER_DETECTED' ? 'text-rose-700' : 'text-emerald-700' },
        ].map((k) => (
          <div key={k.label} className="p-4 rounded-2xl border border-slate-200/90 bg-white shadow-xs">
            <div className="text-[10px] font-bold text-slate-400 uppercase tracking-wider">{k.label}</div>
            <div className={`text-2xl font-bold font-space-grotesk mt-1 ${k.tone}`}>{loading ? '…' : k.val}</div>
          </div>
        ))}
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap flex-1 items-center gap-2">
            <div className="relative flex-1 min-w-[180px] max-w-xs">
              <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
              <input value={search} onChange={(e) => onSearchChange(e.target.value)} placeholder="Search actor, flag key, action..." className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50" />
            </div>
            <select value={category} onChange={(e) => onCategoryChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'CONFIGURATION', 'SECURITY', 'LIFECYCLE', 'INTEGRITY', 'OPERATIONAL'].map((c) => <option key={c} value={c}>{c === 'ALL' ? 'All Categories' : c}</option>)}
            </select>
            <select value={resourceType} onChange={(e) => onResourceTypeChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'FEATURE_FLAG', 'ENVIRONMENT', 'TARGETING_RULE', 'ROLLOUT', 'SCHEDULE', 'COMPANY_OVERRIDE', 'DEPENDENCY'].map((r) => <option key={r} value={r}>{r === 'ALL' ? 'All Resources' : r}</option>)}
            </select>
            <select value={outcome} onChange={(e) => onOutcomeChange(e.target.value)} className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50">
              {['ALL', 'SUCCESS', 'FAILURE', 'DENIED'].map((o) => <option key={o} value={o}>{o === 'ALL' ? 'All Outcomes' : o}</option>)}
            </select>
            <button type="button" onClick={() => onSecurityOnlyChange(!securityOnly)} className={`px-2.5 py-1.5 rounded-xl text-xs font-semibold border cursor-pointer ${securityOnly ? 'bg-amber-50 border-amber-300 text-amber-800' : 'bg-white border-slate-200 text-slate-600'}`}>
              Security Only
            </button>
          </div>

          <div className="flex items-center gap-2">
            <button type="button" disabled={verifying} onClick={handleVerify} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer">
              <CheckCircle2 className="w-3.5 h-3.5" /> {verifying ? 'Verifying...' : 'Verify Integrity'}
            </button>
            <button type="button" onClick={() => { void handleExport(); }} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 cursor-pointer">
              <Download className="w-3.5 h-3.5" /> Export CSV
            </button>
          </div>
        </div>

        {loading ? (
          <div className="p-12 text-center text-slate-400 text-xs">Loading audit ledger...</div>
        ) : auditLogs.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            <Shield className="w-10 h-10 text-slate-300 mx-auto mb-3" />
            <p className="font-semibold text-slate-700">No feature audit events recorded.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                  <th className="py-3 px-4">Timestamp</th>
                  <th className="py-3 px-4">Action &amp; Target</th>
                  <th className="py-3 px-4">Actor</th>
                  <th className="py-3 px-4">Summary</th>
                  <th className="py-3 px-4">Outcome</th>
                  <th className="py-3 px-4 text-right">Inspect</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {auditLogs.map((a) => (
                  <tr key={a.id} className="hover:bg-slate-50/70">
                    <td className="py-3 px-4 font-mono text-[11px] text-slate-500 whitespace-nowrap">{new Date(a.timestamp).toLocaleString()}</td>
                    <td className="py-3 px-4">
                      <span className="font-bold text-slate-900">{a.action}</span>
                      {a.featureKey && <div className="font-mono text-[11px] text-blue-600 mt-0.5">{a.featureKey}</div>}
                    </td>
                    <td className="py-3 px-4">
                      <div className="font-semibold text-slate-700">{a.actorEmail || 'System'}</div>
                      {a.actorRole && <div className="text-[10px] text-slate-400">{a.actorRole}</div>}
                    </td>
                    <td className="py-3 px-4 text-slate-600 max-w-xs truncate">{a.changeSummary || a.category}</td>
                    <td className="py-3 px-4">
                      <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold border ${a.outcome === 'SUCCESS' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-rose-50 text-rose-700 border-rose-200'}`}>
                        {a.outcome === 'SUCCESS' ? <ShieldCheck className="w-3 h-3" /> : <ShieldAlert className="w-3 h-3" />}
                        {a.outcome}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-right">
                      <button type="button" onClick={() => setSelectedId(a.id)} className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-blue-50 cursor-pointer" title="View Event Diff"><Eye className="w-4 h-4" /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="px-5 py-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
          <span>Showing {auditLogs.length} of {total} audit events</span>
          <div className="flex items-center gap-2">
            <button type="button" disabled={page <= 0} onClick={() => onPageChange(page - 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Prev</button>
            <span className="font-mono">{page + 1} / {totalPages}</span>
            <button type="button" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} className="px-2.5 py-1 rounded-lg border border-slate-200 disabled:opacity-40 cursor-pointer">Next</button>
          </div>
        </div>
      </div>

      <AuditDetailDrawer auditId={selectedId} onClose={() => setSelectedId(null)} />
      <AuditIntegrityModal report={integrityReport} onClose={() => setIntegrityReport(null)} />
    </div>
  );
};
