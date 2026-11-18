import React from 'react';
import { CheckCircle2, Clock, AlertTriangle, ArrowRight, ShieldCheck, FileText } from 'lucide-react';
import { StatutoryStageItem } from '../types/compliance-admin.types';
import { complianceAdminStyles } from '../styles/compliance-admin.styles';

interface StatutoryVerificationPipelineProps {
  stages: StatutoryStageItem[];
  isAdjudicating: boolean;
  onAdjudicate: (stageId: string, decision: 'APPROVED' | 'REQUEST_MODIFICATION' | 'ESCALATE') => void;
}

export const StatutoryVerificationPipeline: React.FC<StatutoryVerificationPipelineProps> = ({
  stages,
  isAdjudicating,
  onAdjudicate,
}) => {
  return (
    <div className={complianceAdminStyles.card}>
      <div className={complianceAdminStyles.cardHeader}>
        <div>
          <h2 className={complianceAdminStyles.cardTitle}>
            <FileText className="w-4 h-4 text-sky-600" />
            <span>Statutory Workflow Stages &amp; Verification Pipeline</span>
          </h2>
          <p className={complianceAdminStyles.cardSubtitle}>
            Mandatory corporate attestation gates before unlocking enterprise platform recruitment
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
        {stages.map((stage) => {
          const isCleared = stage.status === 'CLEARED';
          const isModReq = stage.status === 'MODIFICATIONS_REQUESTED';
          const isUnderAudit = stage.status === 'UNDER_AUDIT';

          return (
            <div
              key={stage.id}
              className={`p-5 rounded-2xl border flex flex-col justify-between transition-all ${
                isModReq
                  ? 'border-amber-300 bg-amber-50/30'
                  : isCleared
                  ? 'border-emerald-200 bg-emerald-50/20'
                  : 'border-slate-200 bg-slate-50/40 hover:bg-white'
              }`}
            >
              <div>
                <div className="flex items-center justify-between gap-2 mb-2">
                  <span className="text-xs font-mono font-bold text-slate-500">
                    STAGE 0{stage.stageNumber}
                  </span>
                  <span
                    className={
                      isCleared
                        ? complianceAdminStyles.badgeGreen
                        : isModReq
                        ? complianceAdminStyles.badgeAmber
                        : isUnderAudit
                        ? complianceAdminStyles.badgeBlue
                        : complianceAdminStyles.badgeNeutral
                    }
                  >
                    {stage.statusLabel}
                  </span>
                </div>

                <h3 className="text-sm font-bold text-slate-900 leading-snug">{stage.name}</h3>
                <p className="text-xs text-slate-500 mt-2 leading-relaxed">{stage.description}</p>

                <div className="mt-3 p-2.5 rounded-lg bg-white/80 border border-slate-100 text-[11px] space-y-1">
                  <div className="text-slate-700 font-medium">Reviewer: {stage.reviewer}</div>
                  <div className="text-slate-500 italic">{stage.notes}</div>
                </div>
              </div>

              <div className="mt-5 pt-3 border-t border-slate-100 flex items-center justify-between">
                <span className="text-[11px] text-slate-400">{stage.lastReviewDate}</span>
                {isModReq ? (
                  <button
                    type="button"
                    onClick={() => onAdjudicate(stage.id, 'APPROVED')}
                    disabled={isAdjudicating}
                    className={complianceAdminStyles.buttonWarning}
                  >
                    <span>Resolve Modifications</span>
                    <ArrowRight className="w-3.5 h-3.5" />
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => onAdjudicate(stage.id, 'APPROVED')}
                    disabled={isAdjudicating || isCleared}
                    className={
                      isCleared
                        ? 'inline-flex items-center gap-1 text-xs text-emerald-700 font-semibold'
                        : complianceAdminStyles.buttonSecondary
                    }
                  >
                    {isCleared ? (
                      <>
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        <span>Verified</span>
                      </>
                    ) : (
                      <>
                        <span>Review &amp; Approve</span>
                        <ArrowRight className="w-3 h-3 text-slate-400" />
                      </>
                    )}
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
