import React, { useEffect, useState } from 'react';
import { X, ShieldCheck, ShieldAlert } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureAuditDetail } from '../../../types/system-admin-features-diag.types';

interface Props {
  auditId: number | null;
  onClose: () => void;
}

export const AuditDetailDrawer: React.FC<Props> = ({ auditId, onClose }) => {
  const [detail, setDetail] = useState<FeatureAuditDetail | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!auditId) return;
    setLoading(true);
    systemAdminFeaturesApi.getAuditDetail(auditId)
      .then(setDetail)
      .catch(() => setDetail(null))
      .finally(() => setLoading(false));
  }, [auditId]);

  if (!auditId) return null;

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40 backdrop-blur-[1px]">
      <div className="w-full max-w-xl bg-white h-full shadow-2xl border-l border-slate-200 flex flex-col">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-blue-600">Audit Event Attestation</span>
            <h2 className="text-sm font-bold text-slate-900 mt-0.5">{detail?.action || `Event #${auditId}`}</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>

        <div className="flex-1 overflow-y-auto p-6 space-y-4 text-xs">
          {loading ? (
            <p className="text-center text-slate-400 py-8">Loading cryptographic audit payload...</p>
          ) : !detail ? (
            <p className="text-center text-slate-400 py-8">Audit event details unavailable.</p>
          ) : (
            <>
              <div className={`p-3 rounded-xl border flex items-center gap-2 font-bold ${detail.hashVerified ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-amber-50 border-amber-200 text-amber-800'}`}>
                {detail.hashVerified ? <ShieldCheck className="w-4 h-4" /> : <ShieldAlert className="w-4 h-4" />}
                <span>{detail.hashVerified ? 'SHA-256 Chain Hash Verified' : 'Hash Verification Pending / Unverified'}</span>
              </div>

              <dl className="grid grid-cols-2 gap-3 p-4 rounded-xl bg-slate-50 border border-slate-200">
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Event UUID</dt><dd className="font-mono text-[11px] break-all mt-0.5">{detail.eventId}</dd></div>
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Timestamp</dt><dd className="font-mono text-[11px] mt-0.5">{new Date(detail.timestamp).toLocaleString()}</dd></div>
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Actor</dt><dd className="mt-0.5">{detail.actorEmail || 'System'} ({detail.actorRole || 'N/A'})</dd></div>
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">IP Address</dt><dd className="font-mono mt-0.5">{detail.ipAddress || '—'}</dd></div>
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Resource</dt><dd className="font-mono mt-0.5">{detail.resourceType} #{detail.resourceId || '—'}</dd></div>
                <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Reason Code</dt><dd className="font-mono mt-0.5">{detail.reasonCode || '—'}</dd></div>
              </dl>

              {detail.recordHash && (
                <div className="p-3 rounded-xl bg-slate-900 text-slate-200 font-mono text-[10px] space-y-1 break-all">
                  <div><span className="text-slate-400">RECORD HASH:</span> {detail.recordHash}</div>
                  {detail.previousHash && <div><span className="text-slate-400">PREV HASH:</span> {detail.previousHash}</div>}
                </div>
              )}

              {(detail.beforeState || detail.afterState) && (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                  <div>
                    <div className="text-[10px] font-bold uppercase text-slate-500 mb-1">Before State</div>
                    <pre className="p-3 rounded-xl bg-rose-50/60 border border-rose-200 text-[10px] font-mono overflow-x-auto max-h-52">{detail.beforeState || 'null'}</pre>
                  </div>
                  <div>
                    <div className="text-[10px] font-bold uppercase text-slate-500 mb-1">After State</div>
                    <pre className="p-3 rounded-xl bg-emerald-50/60 border border-emerald-200 text-[10px] font-mono overflow-x-auto max-h-52">{detail.afterState || 'null'}</pre>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
};
