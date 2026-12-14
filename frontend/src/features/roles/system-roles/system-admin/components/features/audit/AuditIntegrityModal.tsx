import React from 'react';
import { X, ShieldCheck, ShieldAlert } from 'lucide-react';
import type { FeatureAuditVerifyIntegrity } from '../../../types/system-admin-features-diag.types';

interface Props {
  report: FeatureAuditVerifyIntegrity | null;
  onClose: () => void;
}

export const AuditIntegrityModal: React.FC<Props> = ({ report, onClose }) => {
  if (!report) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">SHA-256 Chain Integrity Report</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <div className="p-6 space-y-4 text-xs">
          <div className={`p-4 rounded-xl border flex items-center gap-3 ${report.valid ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-rose-50 border-rose-200 text-rose-800'}`}>
            {report.valid ? <ShieldCheck className="w-6 h-6 shrink-0" /> : <ShieldAlert className="w-6 h-6 shrink-0" />}
            <div>
              <div className="font-bold text-sm">{report.status}</div>
              <div>Records Checked: <strong className="font-mono">{report.totalRecordsChecked}</strong></div>
            </div>
          </div>
          {report.details && <p className="text-slate-600 leading-relaxed">{report.details}</p>}
          {report.firstCorruptedEventId && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 font-mono">
              First Corrupted Event: {report.firstCorruptedEventId} (Seq #{report.firstCorruptedSequenceNumber})
            </div>
          )}
          <div className="flex justify-end">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl bg-slate-900 text-white font-semibold cursor-pointer">Close</button>
          </div>
        </div>
      </div>
    </div>
  );
};
