import React, { useEffect, useState } from 'react';
import { X, GitBranch, CheckCircle2, XCircle } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { DependencyEvaluationPreview } from '../../../types/system-admin-features-extra.types';

interface Props {
  featureId: number | null;
  onClose: () => void;
}

export const DependencyPreviewModal: React.FC<Props> = ({ featureId, onClose }) => {
  const [preview, setPreview] = useState<DependencyEvaluationPreview | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!featureId) return;
    setLoading(true);
    systemAdminFeaturesApi.previewDependencyEvaluation(featureId)
      .then(setPreview)
      .catch(() => setPreview(null))
      .finally(() => setLoading(false));
  }, [featureId]);

  if (!featureId) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <GitBranch className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">Prerequisite Chain Evaluation</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <div className="p-6 text-xs space-y-3">
          {loading ? (
            <p className="text-center text-slate-400 py-6">Resolving prerequisite graph...</p>
          ) : !preview ? (
            <p className="text-center text-slate-400 py-6">Unable to evaluate dependency chain.</p>
          ) : (
            <>
              <div className={`p-3.5 rounded-xl border font-bold flex items-center gap-2 ${preview.allPrerequisitesMet ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-rose-50 border-rose-200 text-rose-800'}`}>
                {preview.allPrerequisitesMet ? <CheckCircle2 className="w-4 h-4" /> : <XCircle className="w-4 h-4" />}
                <span>{preview.featureKey}: {preview.allPrerequisitesMet ? 'All Prerequisites Met' : 'Blocked by Prerequisite'}</span>
              </div>
              <div className="space-y-2">
                {(preview.prerequisites || []).map((p) => (
                  <div key={p.flagId} className="p-3 rounded-xl border border-slate-200 bg-slate-50 flex items-center justify-between">
                    <div>
                      <div className="font-mono font-bold text-slate-900">{p.flagKey}</div>
                      {p.flagName && <div className="text-slate-500">{p.flagName}</div>}
                    </div>
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${p.enabled ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-rose-50 text-rose-700 border-rose-200'}`}>
                      {p.enabled ? 'ENABLED' : p.status}
                    </span>
                  </div>
                ))}
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
};
