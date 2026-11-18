import React, { useState, useEffect } from 'react';
import { X, FileUp, Send, Loader2, AlertTriangle, ShieldCheck, CheckCircle2 } from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface StageFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  stage: StageDataModel | null;
  onSubmit: (stageId: string, formValues: Record<string, string>, responseNote: string, file?: File | null) => Promise<void>;
  isUploading?: boolean;
}

export const VerificationStageFormModal: React.FC<StageFormModalProps> = ({
  isOpen,
  onClose,
  stage,
  onSubmit,
  isUploading = false,
}) => {
  const [formFields, setFormFields] = useState<Record<string, string>>({});
  const [responseNote, setResponseNote] = useState('');
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [confirmed, setConfirmed] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  useEffect(() => {
    if (stage) {
      const initial: Record<string, string> = {};
      Object.entries(stage.filledData).forEach(([k, item]) => {
        initial[k] = item.value;
      });
      setFormFields(initial);
      setResponseNote(stage.companyResponse || '');
      setSelectedFile(null);
      setFeedback(null);
    }
  }, [stage, isOpen]);

  if (!isOpen || !stage) return null;

  const handleFieldChange = (key: string, val: string) => {
    setFormFields((prev) => ({ ...prev, [key]: val }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSubmitting(true);
    setFeedback(null);
    try {
      await onSubmit(stage.stageId, formFields, responseNote, selectedFile);
      setFeedback('Modifications saved & submitted to compliance review.');
      setTimeout(() => {
        setIsSubmitting(false);
        onClose();
      }, 900);
    } catch {
      setIsSubmitting(false);
      setFeedback('Failed to submit form. Please retry.');
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl max-w-xl w-full border border-zinc-200/90 shadow-2xl flex flex-col max-h-[90vh] overflow-hidden animate-in fade-in zoom-in-95 duration-150">
        {/* Modal Header */}
        <div className="p-4 sm:p-5 border-b border-zinc-100 flex items-center justify-between bg-zinc-50/70">
          <div className="space-y-0.5 min-w-0">
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-mono font-bold text-blue-700 bg-blue-50 px-2 py-0.5 rounded uppercase">
                Stage 0{stage.stageNumber} &bull; Modifications Form
              </span>
              <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-amber-50 text-amber-700 border border-amber-200 uppercase font-mono">
                Requires Approval
              </span>
            </div>
            <h3 className="text-sm sm:text-base font-bold font-display text-zinc-950 truncate">
              {stage.name} &bull; Edit Stage Data
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="w-7 h-7 rounded-lg hover:bg-zinc-200/70 flex items-center justify-center text-zinc-400 hover:text-zinc-800 transition-colors cursor-pointer shrink-0"
            title="Close"
          >
            <X size={15} />
          </button>
        </div>

        {/* Modal Scrollable Body */}
        <form onSubmit={handleSubmit} className="p-4 sm:p-5 overflow-y-auto space-y-4 text-xs flex-1">
          {/* Approval Notice */}
          <div className="p-3 rounded-xl bg-blue-50/70 border border-blue-200 flex items-start gap-2 text-blue-950">
            <ShieldCheck size={15} className="text-blue-600 shrink-0 mt-0.5" />
            <div className="text-[11px] leading-relaxed">
              <strong>Approval Workflow:</strong> Submitting changes will place Stage 0{stage.stageNumber} into <em>Pending Approval</em>. HirrApp platform compliance will review and verify the modifications.
            </div>
          </div>

          {/* Admin Feedback Box */}
          {stage.reviewNotes && (
            <div className="p-3 rounded-xl bg-amber-50/60 border border-amber-200 space-y-1 text-amber-950">
              <div className="flex items-center gap-1.5 font-bold text-[11px] text-amber-900">
                <AlertTriangle size={13} className="text-amber-600 shrink-0" />
                <span>Hirr Compliance Review Remarks:</span>
              </div>
              <p className="text-[11px] leading-relaxed bg-white p-2.5 rounded-lg border border-amber-200/60 font-normal">
                {stage.reviewNotes}
              </p>
            </div>
          )}

          {feedback && (
            <div className="p-3 rounded-xl bg-emerald-50 text-emerald-800 border border-emerald-200 flex items-center gap-2 font-medium">
              <CheckCircle2 size={15} className="text-emerald-600 shrink-0" />
              <span>{feedback}</span>
            </div>
          )}

          {/* Dynamic Stage Form Fields */}
          <div className="space-y-3">
            <span className="text-[11px] font-bold text-zinc-700 uppercase tracking-wider block">
              Stage Information &bull; Edit Telemetry
            </span>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {Object.entries(stage.filledData).map(([key, item]) => (
                <div key={key} className="space-y-1">
                  <label className="text-[11px] font-semibold text-zinc-700 block truncate">
                    {item.label}
                  </label>
                  <input
                    type="text"
                    value={formFields[key] ?? item.value}
                    onChange={(e) => handleFieldChange(key, e.target.value)}
                    className="w-full text-xs p-2.5 rounded-xl border border-zinc-200 bg-white text-zinc-900 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  />
                </div>
              ))}
            </div>
          </div>

          {/* Response / Clarification Note */}
          <div className="space-y-1 pt-1">
            <label className="text-[11px] font-bold text-zinc-700 block">
              Clarification / Response Note to Compliance Reviewer
            </label>
            <textarea
              value={responseNote}
              onChange={(e) => setResponseNote(e.target.value)}
              placeholder="Explain any amendments made or address the reviewer's specific questions..."
              rows={3}
              className="w-full text-xs p-3 rounded-xl border border-zinc-200 bg-white text-zinc-900 focus:outline-none focus:ring-1 focus:ring-blue-500"
            />
          </div>

          {/* File Upload Dropzone */}
          <div className="space-y-1.5 pt-1 border-t border-zinc-100">
            <span className="text-[11px] font-bold text-zinc-700 block">
              Attach Revised / Supplementary Verification Document (Optional)
            </span>
            <div className="flex flex-wrap items-center gap-2">
              <label className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold text-zinc-700 bg-zinc-100 hover:bg-zinc-200 border border-zinc-200 cursor-pointer transition-all">
                <FileUp size={14} className="text-blue-600" />
                <span>{selectedFile ? selectedFile.name : 'Select PDF / Document (< 10 MB)'}</span>
                <input
                  type="file"
                  accept=".pdf,.png,.jpg,.jpeg"
                  onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
                  className="hidden"
                />
              </label>
              {selectedFile && (
                <button
                  type="button"
                  onClick={() => setSelectedFile(null)}
                  className="text-xs text-red-600 hover:underline cursor-pointer"
                >
                  Clear File
                </button>
              )}
            </div>
          </div>

          {/* Confirmation Checkbox */}
          <label className="flex items-start gap-2 pt-2 text-[11px] text-zinc-600 cursor-pointer">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(e) => setConfirmed(e.target.checked)}
              className="mt-0.5 rounded border-zinc-300 text-blue-600 focus:ring-blue-500"
            />
            <span>I confirm that the modified information and attached documents are accurate and legally authentic.</span>
          </label>

          {/* Modal Footer Controls */}
          <div className="pt-3 border-t border-zinc-100 flex items-center justify-between gap-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-zinc-600 hover:bg-zinc-100 transition-colors cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting || isUploading || !confirmed}
              className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-xl text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 disabled:opacity-50 transition-all cursor-pointer shadow-xs"
            >
              {isSubmitting || isUploading ? <Loader2 size={13} className="animate-spin" /> : <Send size={13} />}
              <span>Save &amp; Submit Modifications</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
