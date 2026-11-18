import React from 'react';
import { ArrowLeft, ArrowRight, CheckCircle2, Loader2 } from 'lucide-react';
import { RoleActivationHeader } from '../components/RoleActivationHeader';
import { RoleActivationStep1 } from '../components/RoleActivationStep1';
import { RoleActivationStep2 } from '../components/RoleActivationStep2';
import { RoleActivationStep3 } from '../components/RoleActivationStep3';
import { RoleActivationStep4 } from '../components/RoleActivationStep4';
import { useRoleActivation } from '../hooks/useRoleActivation';

export const RoleActivationPage: React.FC = () => {
  const {
    session,
    currentStep,
    setCurrentStep,
    isLoading,
    isSubmitting,
    errorMessage,
    formData,
    setFormData,
    handleNextStep,
    handleConfirm,
  } = useRoleActivation();

  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50 text-slate-500 text-sm gap-2">
        <Loader2 className="w-5 h-5 animate-spin text-blue-600" />
        <span>Initializing role activation session...</span>
      </div>
    );
  }

  const patchData = (patch: Record<string, unknown>) => setFormData((prev) => ({ ...prev, ...patch }));

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      <RoleActivationHeader
        companyName={session?.companyName}
        targetRole={session?.targetRoleDisplayName || session?.targetRole}
        currentStep={currentStep}
      />

      <main className="flex-1 w-full max-w-2xl mx-auto px-4 py-8 flex items-center">
        <div className="w-full bg-white rounded-2xl border border-slate-200/90 shadow-sm p-6 sm:p-8 space-y-6">
          {errorMessage && (
            <div className="p-3 text-xs rounded-lg bg-red-50 border border-red-200 text-red-700">
              {errorMessage}
            </div>
          )}

          {currentStep === 1 && <RoleActivationStep1 formData={formData} onChange={patchData} />}
          {currentStep === 2 && <RoleActivationStep2 formData={formData} onChange={patchData} />}
          {currentStep === 3 && <RoleActivationStep3 targetRole={session?.targetRole} formData={formData} onChange={patchData} />}
          {currentStep === 4 && <RoleActivationStep4 formData={formData} targetRole={session?.targetRole} companyName={session?.companyName} />}

          <div className="flex items-center justify-between pt-4 border-t border-slate-100">
            {currentStep > 1 ? (
              <button
                type="button"
                onClick={() => setCurrentStep((s) => s - 1)}
                className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-slate-600 hover:text-slate-900"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Back</span>
              </button>
            ) : <div />}

            {currentStep < 4 ? (
              <button
                type="button"
                onClick={handleNextStep}
                disabled={isSubmitting}
                className="inline-flex items-center gap-1.5 px-6 py-2.5 rounded-lg text-xs font-bold text-white bg-slate-900 hover:bg-slate-800 disabled:opacity-50"
              >
                <span>Continue</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            ) : (
              <button
                type="button"
                onClick={handleConfirm}
                disabled={isSubmitting}
                className="inline-flex items-center gap-1.5 px-6 py-2.5 rounded-lg text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50"
              >
                <CheckCircle2 className="w-3.5 h-3.5" />
                <span>Activate &amp; Enter Workspace</span>
              </button>
            )}
          </div>
        </div>
      </main>
    </div>
  );
};
