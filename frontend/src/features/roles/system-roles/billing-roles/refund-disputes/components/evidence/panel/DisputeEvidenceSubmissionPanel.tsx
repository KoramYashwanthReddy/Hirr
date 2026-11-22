import React from 'react';
import { FileCheck, ShieldCheck, ArrowRight } from 'lucide-react';
import { refundDisputesStyles } from '../../../styles/refund-disputes.styles';

export const DisputeEvidenceSubmissionPanel: React.FC = () => {
  return (
    <div className={refundDisputesStyles.card}>
      <div className={refundDisputesStyles.cardHeader}>
        <div>
          <h2 className={refundDisputesStyles.cardTitle}>
            <FileCheck className="w-4 h-4 text-rose-600" />
            <span>Bank Evidence Compilation &amp; Audit Trail</span>
          </h2>
          <p className={refundDisputesStyles.cardSubtitle}>
            Automated packet generation: contract acceptance, IP login logs, candidate search usage
          </p>
        </div>
        <span className={refundDisputesStyles.badgeGreen}>AI Packet Generation Active</span>
      </div>

      <div className="p-4 rounded-xl border border-slate-200 bg-slate-50 flex flex-col sm:flex-row items-center justify-between gap-4 text-xs">
        <div className="space-y-1">
          <span className="font-bold text-slate-800 block">Dossier DSP-US-2026-0041 Ready For Bank Submission</span>
          <p className="text-slate-500 leading-relaxed">
            Includes cryptographic user login traces, signed Terms of Service timestamp, and candidate search audit export.
          </p>
        </div>
        <button type="button" className={refundDisputesStyles.buttonPrimary}>
          <span>Submit Evidence Packet</span>
          <ArrowRight className="w-3.5 h-3.5" />
        </button>
      </div>
    </div>
  );
};
