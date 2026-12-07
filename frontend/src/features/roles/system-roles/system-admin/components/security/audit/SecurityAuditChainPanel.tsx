import React from 'react';
import { AuditSummary, AuditEventItem, AuditIntegrityResult } from '../../../types/system-admin-security.types';
import { ShieldCheck, CheckCircle2, RefreshCw } from 'lucide-react';

interface Props {
  summary: AuditSummary | null;
  events: AuditEventItem[];
  verifying: boolean;
  verifyResult: AuditIntegrityResult | null;
  loading: boolean;
  onVerifyIntegrity: () => Promise<void>;
}

export const SecurityAuditChainPanel: React.FC<Props> = ({
  summary,
  events,
  verifying,
  verifyResult,
  loading,
  onVerifyIntegrity,
}) => {
  const status = verifyResult?.status ?? 'UNVERIFIED';

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">HASH CHAIN STATUS</span>
          <div className={`mt-2 text-2xl font-bold font-space-grotesk ${status === 'VERIFIED' ? 'text-emerald-600' : 'text-amber-700'}`}>
            {status}
          </div>
          <p className="text-xs text-slate-500 mt-1">{verifyResult ? `${verifyResult.recordsChecked} records checked` : 'Run verification to check the chain'}</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">TOTAL AUDIT EVENTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{summary?.totalEvents ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">{summary?.eventsLast24h ?? 0} in last 24 hours</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">CURRENT SEQUENCE</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-blue-600">{summary?.globalCurrentSequence ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Strict monotonic order</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">LEGAL HOLDS ACTIVE</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-purple-600">{summary?.activeLegalHolds ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Immutability holds enforced</p>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 pb-4 border-b border-slate-100">
          <div>
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-emerald-600" />
              Cryptographic Audit Chain Integrity Verifier
            </h3>
            <p className="text-xs text-slate-500 mt-0.5 font-mono truncate max-w-xl">
              Latest stored hash: {summary?.globalLatestHash || 'Unavailable'}
            </p>
          </div>
          <button
            type="button"
            onClick={onVerifyIntegrity}
            disabled={verifying}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl bg-emerald-600 text-white hover:bg-emerald-700 transition-colors inline-flex items-center gap-1.5 cursor-pointer shadow-xs"
          >
            <CheckCircle2 className={`w-3.5 h-3.5 ${verifying ? 'animate-spin' : ''}`} />
            {verifying ? 'Verifying Chain...' : 'Verify Cryptographic Chain'}
          </button>
        </div>

        {verifyResult?.mismatchDetails && <p role="alert" className="mt-3 text-sm text-red-700">{verifyResult.mismatchDetails}</p>}

        <div className="mt-4 divide-y divide-slate-100 text-xs">
          {loading ? (
            <div className="py-6 text-center text-slate-400">Loading audit stream...</div>
          ) : (
            events.map((e) => (
              <div key={e.eventId} className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                <div>
                  <div className="font-bold text-slate-900">
                    Seq #{e.sequenceNumber}: {e.eventType}
                  </div>
                  <div className="text-[11px] text-slate-500 font-mono">
                    Actor: {e.actorEmail} • Entity: {e.entityType} ({e.entityId})
                  </div>
                </div>
                <div className="text-right">
                  <div className="font-mono text-[10px] text-slate-400 truncate max-w-xs">{e.currentHash}</div>
                  <div className="text-[10px] text-slate-500">{new Date(e.recordedAt).toLocaleString()}</div>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
