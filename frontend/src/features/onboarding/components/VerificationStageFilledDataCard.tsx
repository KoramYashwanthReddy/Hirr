import React, { useState } from 'react';
import { FileText, ExternalLink, CheckCircle, Shield, FileCheck, Pencil, Loader2 } from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface FilledDataCardProps {
  stage: StageDataModel;
  onOpenEditModal?: () => void;
}

export const VerificationStageFilledDataCard: React.FC<FilledDataCardProps> = ({
  stage,
  onOpenEditModal,
}) => {
  const fields = Object.entries(stage.filledData);
  const [isEditing, setIsEditing] = useState(false);

  const handleEditClick = () => {
    if (isEditing || !onOpenEditModal) return;
    setIsEditing(true);
    onOpenEditModal();
    setTimeout(() => setIsEditing(false), 400);
  };

  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-5">
      <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
        <div>
          <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">
            Applicant Telemetry
          </span>
          <h3 className="text-sm font-bold text-zinc-900 font-display flex items-center gap-2">
            <FileText size={16} className="text-blue-600" />
            <span>Data Submitted for Stage 0{stage.stageNumber}</span>
          </h3>
        </div>

        {onOpenEditModal && (
          <button
            type="button"
            disabled={isEditing}
            onClick={handleEditClick}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-bold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-all duration-150 active:scale-95 cursor-pointer shadow-2xs disabled:cursor-not-allowed"
          >
            {isEditing ? <Loader2 size={12} className="animate-spin text-blue-600" /> : <Pencil size={12} className="text-blue-600" />}
            <span>Edit Stage Data</span>
          </button>
        )}
      </div>

      {/* Notice if edits were submitted and are awaiting approval */}
      {stage.companyResponseAt && (
        <div className="p-3 rounded-xl bg-blue-50/60 border border-blue-200 flex flex-wrap items-center justify-between gap-2 text-xs text-blue-900">
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-blue-600 animate-pulse shrink-0" />
            <span className="font-medium">
              Modifications submitted on <strong className="font-mono">{stage.companyResponseAt}</strong> &bull; Awaiting HirrApp Compliance Approval
            </span>
          </div>
          <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-blue-100 text-blue-700 border border-blue-200 uppercase font-mono">
            Pending Approval
          </span>
        </div>
      )}

      {/* Definition List for Submitted Data (No inner cards) */}
      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-y-4 gap-x-8 text-xs">
        {fields.map(([key, item]) => {
          const isFullWidth = (item.value && item.value.length > 50) || key.includes('mission') || key.includes('description');
          return (
            <div
              key={key}
              className={`min-w-0 ${isFullWidth ? 'sm:col-span-2 pt-2 border-t border-zinc-100' : ''}`}
            >
              <dt className="text-zinc-500 text-[11px] font-medium flex items-center gap-1.5">
                <span>{item.label}</span>
                {item.badge && (
                  <span className="text-[9px] font-bold font-mono px-1.5 py-0.2 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 inline-flex items-center gap-0.5">
                    <CheckCircle size={9} />
                    <span>{item.badge}</span>
                  </span>
                )}
              </dt>

              <dd className="mt-1 text-xs font-semibold text-zinc-900 break-words">
                {item.isLink && item.linkUrl ? (
                  <a
                    href={item.linkUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="text-blue-600 hover:text-blue-700 inline-flex items-center gap-1 hover:underline font-medium"
                  >
                    <span>{item.value}</span>
                    <ExternalLink size={11} className="shrink-0" />
                  </a>
                ) : item.isSensitive ? (
                  <span className="font-mono tracking-wider text-zinc-800">{item.value}</span>
                ) : isFullWidth ? (
                  <p className="text-xs text-zinc-600 italic font-normal leading-relaxed">
                    &ldquo;{item.value.replace(/^["']|["']$/g, '')}&rdquo;
                  </p>
                ) : (
                  <span>{item.value}</span>
                )}
              </dd>
            </div>
          );
        })}
      </dl>

      {/* Attached evidence files list without inner cards */}
      {stage.attachedDocuments && stage.attachedDocuments.length > 0 && (
        <div className="pt-3 border-t border-zinc-100 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-zinc-700 uppercase tracking-wider flex items-center gap-1.5">
              <FileCheck size={14} className="text-emerald-600" />
              <span>Attached Verification Evidence</span>
            </span>
            <span className="text-[10px] text-zinc-400 font-mono">
              {stage.attachedDocuments.length} document{stage.attachedDocuments.length > 1 ? 's' : ''} on file
            </span>
          </div>

          <div className="divide-y divide-zinc-100">
            {stage.attachedDocuments.map((doc) => {
              const isRevision = doc.status === 'REQUIRES_REVISION';
              const isVerified = doc.status === 'VERIFIED';
              return (
                <div
                  key={doc.id}
                  className="py-2.5 first:pt-1 last:pb-1 flex items-center justify-between gap-3"
                >
                  <div className="flex items-center gap-2.5 min-w-0">
                    <div className="w-8 h-8 rounded-lg bg-zinc-100 text-zinc-600 flex items-center justify-center shrink-0">
                      <FileText size={15} />
                    </div>
                    <div className="min-w-0">
                      <p className="text-xs font-semibold text-zinc-900 truncate" title={doc.name}>
                        {doc.name}
                      </p>
                      <div className="flex items-center gap-2 text-[10px] text-zinc-500">
                        <span className="font-mono">{doc.size}</span>
                        <span>&bull;</span>
                        <span>Uploaded {doc.uploadedAt}</span>
                      </div>
                    </div>
                  </div>

                  <span
                    className={`text-[9px] font-bold px-2 py-0.5 rounded-full uppercase shrink-0 border ${
                      isRevision
                        ? 'bg-amber-50 text-amber-700 border-amber-300'
                        : isVerified
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-300'
                        : 'bg-blue-50 text-blue-700 border-blue-200'
                    }`}
                  >
                    {doc.status.replace(/_/g, ' ')}
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Security badge footer */}
      <div className="pt-2 text-[11px] text-zinc-400 flex items-center justify-between border-t border-zinc-100">
        <span className="flex items-center gap-1">
          <Shield size={12} className="text-emerald-600" />
          <span>Encrypted with SHA-256 Platform Attestation</span>
        </span>
        <span className="font-mono">Audit Hash: {stage.auditHash || 'SHA-256 Platform Attested'}</span>
      </div>
    </div>
  );
};
