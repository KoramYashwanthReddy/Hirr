import React, { useState } from 'react';
import { X, ArrowRight, ArrowLeft, Check, Sparkles } from 'lucide-react';
import { PlanDefinition } from '../../types/system-admin-billing.types';
import { PlanWizardStep1Basic } from './PlanWizardStep1Basic';
import { PlanWizardStep2Pricing } from './PlanWizardStep2Pricing';
import { PlanWizardStep3Quotas } from './PlanWizardStep3Quotas';
import { PlanWizardStep4Review } from './PlanWizardStep4Review';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (planData: Partial<PlanDefinition>) => Promise<void>;
}

export const CreatePlanModal: React.FC<Props> = ({ isOpen, onClose, onSubmit }) => {
  if (!isOpen) return null;

  const [step, setStep] = useState<number>(1);
  const [submitting, setSubmitting] = useState(false);
  const [formData, setFormData] = useState({
    name: '',
    code: '',
    audience: 'COMPANY',
    description: '',
    durationType: 'Recurring',
    monthlyPrice: 19999,
    annualPrice: 199990,
    billingInterval: 'MONTHLY',
    trialDays: 14,
    currency: 'INR',
    quotas: {
      jobPostings: 25,
      recruiterSeats: 5,
      resumeViews: 500,
      unlimitedJobs: false,
      unlimitedSeats: false,
      unlimitedViews: false,
    },
    features: ['jobs.create', 'applications.review', 'interviews.scheduling'],
  });

  const handleUpdate = (fields: any) => setFormData((prev) => ({ ...prev, ...fields }));
  const handleToggleFeature = (key: string) => {
    setFormData((prev) => ({
      ...prev,
      features: prev.features.includes(key)
        ? prev.features.filter((f) => f !== key)
        : [...prev.features, key],
    }));
  };

  const handleFinish = async () => {
    setSubmitting(true);
    try {
      await onSubmit({
        name: formData.name.trim(),
        code: formData.code.trim().toUpperCase(),
        description: formData.description.trim(),
        audience: formData.audience,
        billingInterval: formData.billingInterval,
        currency: formData.currency,
        price: formData.monthlyPrice,
        annualPrice: formData.annualPrice,
        trialPeriodDays: formData.trialDays,
        status: 'ACTIVE',
        quotas: formData.quotas,
        features: formData.features.map((f) => ({
          featureKey: f,
          displayName: f.replace('.', ' ').toUpperCase(),
          category: 'CORE',
        })),
      });
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  const steps = [
    { num: 1, label: 'Basic Info' },
    { num: 2, label: 'Pricing & Billing' },
    { num: 3, label: 'Features & Limits' },
    { num: 4, label: 'Review & Create' },
  ];

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xl w-full max-w-3xl overflow-hidden animate-in fade-in zoom-in-95">
        <div className="p-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center">
              <Sparkles className="w-4 h-4" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">Create Subscription Plan</h2>
              <p className="text-xs text-slate-500">Configure new enterprise tier or candidate booster pass.</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1 rounded-lg text-slate-400 hover:text-slate-700 cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="px-6 pt-3 pb-2 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center justify-between">
            {steps.map((s, idx) => (
              <div key={s.num} className="flex items-center gap-2">
                <div
                  className={`w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold ${
                    step === s.num
                      ? 'bg-blue-600 text-white shadow-xs'
                      : step > s.num
                      ? 'bg-emerald-500 text-white'
                      : 'bg-slate-200 text-slate-600'
                  }`}
                >
                  {step > s.num ? <Check className="w-3.5 h-3.5" /> : s.num}
                </div>
                <span className={`text-xs font-semibold ${step === s.num ? 'text-blue-900' : 'text-slate-500'}`}>
                  {s.label}
                </span>
                {idx < steps.length - 1 && <div className="w-6 sm:w-12 h-0.5 bg-slate-200 mx-2" />}
              </div>
            ))}
          </div>
        </div>

        <div className="p-6 max-h-[60vh] overflow-y-auto">
          {step === 1 && (
            <PlanWizardStep1Basic
              name={formData.name} code={formData.code} audience={formData.audience}
              description={formData.description} durationType={formData.durationType} onUpdate={handleUpdate}
            />
          )}
          {step === 2 && (
            <PlanWizardStep2Pricing
              monthlyPrice={formData.monthlyPrice} annualPrice={formData.annualPrice}
              billingInterval={formData.billingInterval} trialDays={formData.trialDays}
              currency={formData.currency} onUpdate={handleUpdate}
            />
          )}
          {step === 3 && (
            <PlanWizardStep3Quotas
              audience={formData.audience} quotas={formData.quotas} features={formData.features}
              onUpdateQuotas={(q) => handleUpdate({ quotas: q })} onToggleFeature={handleToggleFeature}
            />
          )}
          {step === 4 && <PlanWizardStep4Review planData={formData} />}
        </div>

        <div className="p-4 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between">
          <button
            type="button"
            disabled={step === 1 || submitting}
            onClick={() => setStep((s) => s - 1)}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 disabled:opacity-40 cursor-pointer flex items-center gap-1.5"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Previous
          </button>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-3.5 py-2 rounded-xl text-xs font-semibold text-slate-500 hover:bg-slate-100 cursor-pointer"
            >
              Cancel
            </button>
            {step < 4 ? (
              <button
                type="button"
                disabled={step === 1 && (!formData.name.trim() || !formData.code.trim())}
                onClick={() => setStep((s) => s + 1)}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 shadow-xs disabled:opacity-50"
              >
                Next Step
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            ) : (
              <button
                type="button"
                disabled={submitting || !formData.name.trim() || !formData.code.trim()}
                onClick={handleFinish}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-emerald-600 text-white hover:bg-emerald-700 cursor-pointer flex items-center gap-1.5 shadow-xs disabled:opacity-50"
              >
                {submitting ? 'Publishing Plan...' : 'Confirm & Publish Plan'}
                <Check className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
