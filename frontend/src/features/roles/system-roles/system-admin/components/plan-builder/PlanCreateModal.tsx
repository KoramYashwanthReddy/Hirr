import React, { useEffect, useState } from 'react';
import { X, Check, ChevronLeft, ChevronRight } from 'lucide-react';
import { CreatePlanBuilderRequest, PlanFeatureConfigItem } from '../../types/system-admin-plan-builder.types';
import { systemAdminPlanBuilderApi } from '../../api/system-admin-plan-builder.api';
import { WizardFormState, WizardStepBasic, WizardStepPricing } from './PlanCreateWizardSteps';
import { INITIAL_CANDIDATE_QUOTAS, INITIAL_COMPANY_QUOTAS, PlanCreateQuotaSection, QuotaEntry } from './PlanCreateQuotaSection';
import { PlanCreateDynamicFeaturesSection } from './PlanCreateDynamicFeaturesSection';

export interface PlanCreateModalProps {
  isOpen: boolean;
  saving: boolean;
  onClose: () => void;
  onSubmit: (payload: CreatePlanBuilderRequest, features?: PlanFeatureConfigItem[]) => Promise<boolean>;
}

const STEPS = [
  { id: 1, title: 'Basic Information', desc: 'Plan details and type', nextLabel: 'Next: Pricing & Billing' },
  { id: 2, title: 'Pricing & Billing', desc: 'Set price and billing cycle', nextLabel: 'Next: Features & Limits' },
  { id: 3, title: 'Features & Limits', desc: "Define what's included", nextLabel: 'Next: Review & Create' },
  { id: 4, title: 'Review & Create', desc: 'Confirm and create plan', nextLabel: 'Create Plan' },
];

export const PlanCreateModal: React.FC<PlanCreateModalProps> = ({ isOpen, saving, onClose, onSubmit }) => {
  const [step, setStep] = useState(1);
  const [form, setForm] = useState<WizardFormState>({
    name: '', code: '', audience: 'COMPANY', targetSegment: 'All Companies', durationType: 'Recurring',
    description: '', price: '', annualPrice: '', currency: 'INR', billingInterval: 'MONTHLY', trialPeriodDays: '0',
  });
  const [features, setFeatures] = useState<PlanFeatureConfigItem[]>([]);
  const [loadingFeatures, setLoadingFeatures] = useState(false);
  const [showAllCatalog, setShowAllCatalog] = useState(false);
  const [quotas, setQuotas] = useState<QuotaEntry[]>(INITIAL_COMPANY_QUOTAS);
  const [highlights, setHighlights] = useState<string[]>([]);

  useEffect(() => {
    setQuotas(form.audience === 'COMPANY' ? INITIAL_COMPANY_QUOTAS : INITIAL_CANDIDATE_QUOTAS);
  }, [form.audience]);

  useEffect(() => {
    if (!isOpen) return;
    let active = true;
    setLoadingFeatures(true);
    systemAdminPlanBuilderApi.getCatalogFeatures(showAllCatalog ? undefined : form.audience)
      .then((list) => { if (active) setFeatures(list); })
      .catch(() => { if (active) setFeatures([]); })
      .finally(() => { if (active) setLoadingFeatures(false); });
    return () => { active = false; };
  }, [isOpen, form.audience, showAllCatalog]);

  if (!isOpen) return null;

  const numericPrice = form.price === '' ? 0 : Number(form.price);
  const numericTrial = form.trialPeriodDays === '' ? 0 : Number(form.trialPeriodDays);
  const enabledFeatures = features.filter((f) => f.enabled);
  const activeQuotas = quotas.filter((q) => q.unlimited || q.value > 0);
  const patchForm = (patch: Partial<WizardFormState>) => setForm((prev) => ({ ...prev, ...patch }));
  const updateFeature = (key: string, patch: Partial<PlanFeatureConfigItem>) =>
    setFeatures((prev) => prev.map((f) => (f.featureKey === key ? { ...f, ...patch } : f)));
  const batchSetFeatures = (keys: string[], enabled: boolean) => {
    const set = new Set(keys);
    setFeatures((prev) => prev.map((f) => (set.has(f.featureKey) && !f.isMandatory ? { ...f, enabled } : f)));
  };
  const updateQuota = (key: string, patch: Partial<QuotaEntry>) =>
    setQuotas((prev) => prev.map((q) => (q.key === key ? { ...q, ...patch } : q)));
  const autoFillHighlights = () => {
    const quotaLines = activeQuotas.map((q) => `${q.unlimited ? 'Unlimited' : q.value} ${q.label}`);
    const featLines = enabledFeatures.slice(0, 4).map((f) => f.displayName);
    setHighlights([...quotaLines.slice(0, 3), ...featLines].slice(0, 6));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!form.code.trim() || !form.name.trim() || form.price === '') return;
    const quotaByKey = new Map(quotas.map((q) => [q.key, q]));
    const mergedFeatures = features.map((f) => {
      const match = f.usageMetricKey ? quotaByKey.get(f.usageMetricKey) : undefined;
      if (!match || (!match.unlimited && match.value <= 0)) return f;
      return { ...f, enabled: true, isUnlimited: match.unlimited, numericLimit: match.unlimited ? null : match.value };
    });
    const ok = await onSubmit(
      {
        code: form.code.trim(), name: form.name.trim(), audience: form.audience,
        billingInterval: form.billingInterval, price: numericPrice, currency: form.currency,
        trialPeriodDays: numericTrial, description: form.description.trim() || undefined,
      },
      mergedFeatures,
    );
    if (ok) {
      setStep(1);
      setHighlights([]);
      setForm({
        name: '', code: '', audience: 'COMPANY', targetSegment: 'All Companies', durationType: 'Recurring',
        description: '', price: '', annualPrice: '', currency: 'INR', billingInterval: 'MONTHLY', trialPeriodDays: '0',
      });
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs p-0 sm:p-2 flex items-center justify-center" role="dialog" aria-modal="true" aria-labelledby="create-plan-wizard-title">
      <form onSubmit={handleSubmit} className="w-full h-full max-w-none sm:rounded-2xl bg-white border border-slate-200 shadow-2xl overflow-hidden flex flex-col">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200 bg-white shrink-0">
          <div>
            <h2 id="create-plan-wizard-title" className="text-base font-bold text-slate-900">Create Subscription Plan</h2>
            <p className="text-xs text-slate-500">Add a new subscription plan for companies or individual users.</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="flex-1 min-h-0 flex flex-col lg:flex-row">
          <aside className="w-full lg:w-56 shrink-0 border-b lg:border-b-0 lg:border-r border-slate-200 bg-slate-50/70 p-3 space-y-1.5 overflow-y-auto">
            {STEPS.map((s) => (
              <button key={s.id} type="button" onClick={() => setStep(s.id)} className={`w-full p-2.5 rounded-xl border text-left transition-all cursor-pointer flex items-center gap-2.5 ${step === s.id ? 'bg-blue-50/70 border-blue-300 shadow-2xs' : 'border-transparent hover:bg-blue-50/30 hover:border-blue-200'}`}>
                <span className={`w-6 h-6 rounded-full flex items-center justify-center text-[11px] font-bold shrink-0 ${step === s.id ? 'bg-blue-600 text-white' : step > s.id ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-600'}`}>
                  {step > s.id ? <Check className="w-3 h-3" /> : s.id}
                </span>
                <div className="min-w-0">
                  <p className={`text-xs font-bold truncate ${step === s.id ? 'text-blue-700' : 'text-slate-900'}`}>{s.title}</p>
                  <p className="text-[10px] text-slate-500 truncate">{s.desc}</p>
                </div>
              </button>
            ))}
          </aside>

          <div className="flex-1 min-w-0 p-6 overflow-y-auto text-xs space-y-5">
            {step === 1 && <WizardStepBasic form={form} onChange={patchForm} />}
            {step === 2 && <WizardStepPricing form={form} onChange={patchForm} />}
            {step === 3 && (
              <div className="space-y-5">
                <PlanCreateQuotaSection audience={form.audience} quotas={quotas} onChangeQuota={updateQuota} />
                <PlanCreateDynamicFeaturesSection
                  features={features} loading={loadingFeatures} showAll={showAllCatalog}
                  onToggleShowAll={() => setShowAllCatalog((v) => !v)}
                  onUpdateFeature={updateFeature} onBatchSet={batchSetFeatures}
                  highlights={highlights} onChangeHighlights={setHighlights} onAutoFillHighlights={autoFillHighlights}
                />
              </div>
            )}
            {step === 4 && (
              <div className="space-y-4">
                <div>
                  <h3 className="text-base font-bold text-slate-900">Review &amp; Create Plan</h3>
                  <p className="text-xs text-slate-500">Verify all commercial settings, resource quotas, and catalog entitlements before creating.</p>
                </div>
                <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 grid grid-cols-2 sm:grid-cols-3 gap-4">
                  <div><span className="text-slate-400">Plan Name</span><p className="font-bold text-slate-900">{form.name || '—'}</p></div>
                  <div><span className="text-slate-400">Plan Code</span><p className="font-mono font-bold text-slate-900">{form.code || '—'}</p></div>
                  <div><span className="text-slate-400">Audience</span><p className="font-semibold text-slate-900">{form.audience}</p></div>
                  <div><span className="text-slate-400">Price</span><p className="font-mono font-bold text-slate-900">{form.currency} {numericPrice.toLocaleString('en-IN')} / {form.billingInterval}</p></div>
                  <div><span className="text-slate-400">Trial Period</span><p className="font-semibold text-slate-900">{numericTrial} days</p></div>
                  <div><span className="text-slate-400">Duration Model</span><p className="font-semibold text-slate-900">{form.durationType} · {form.targetSegment}</p></div>
                </div>
                {activeQuotas.length > 0 && (
                  <div className="p-4 rounded-2xl border border-slate-200 bg-white space-y-2">
                    <h4 className="font-bold text-slate-800">Configured Quotas ({activeQuotas.length})</h4>
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                      {activeQuotas.map((q) => (
                        <div key={q.key} className="p-2.5 rounded-xl bg-slate-50 border border-slate-100">
                          <p className="text-[11px] text-slate-500">{q.label}</p>
                          <p className="font-mono font-bold text-slate-900">{q.unlimited ? 'Unlimited' : q.value}</p>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
                <div className="p-4 rounded-2xl border border-slate-200 bg-white space-y-2">
                  <h4 className="font-bold text-slate-800">Selected Catalog Features ({enabledFeatures.length} / {features.length})</h4>
                  {enabledFeatures.length === 0 ? (
                    <p className="text-slate-400">No catalog features selected.</p>
                  ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                      {enabledFeatures.map((f) => (
                        <div key={f.featureKey} className="p-2.5 rounded-xl bg-blue-50/40 border border-blue-100 flex items-center justify-between gap-2">
                          <span className="font-semibold text-slate-800 truncate">{f.displayName}</span>
                          <span className="font-mono text-[11px] text-blue-700 shrink-0">{f.entitlementType === 'NUMERIC_LIMIT' ? (f.isUnlimited ? '∞' : f.numericLimit ?? 0) : 'Included'}</span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>

        <div className="px-6 py-3.5 border-t border-slate-200 bg-white flex items-center justify-between shrink-0">
          <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">
            Cancel
          </button>
          <div className="flex items-center gap-2">
            {step > 1 && (
              <button type="button" onClick={() => setStep(step - 1)} className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer flex items-center gap-1">
                <ChevronLeft className="w-3.5 h-3.5" /> Back
              </button>
            )}
            {step < 4 ? (
              <button type="button" onClick={() => setStep(step + 1)} className="px-5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1 shadow-xs">
                {STEPS[step - 1].nextLabel} <ChevronRight className="w-3.5 h-3.5" />
              </button>
            ) : (
              <button type="submit" disabled={saving || !form.code.trim() || !form.name.trim() || form.price === ''} className="px-5 py-2 rounded-xl bg-emerald-600 text-white text-xs font-bold hover:bg-emerald-700 disabled:opacity-50 cursor-pointer shadow-xs">
                {saving ? 'Creating…' : 'Create Subscription Plan'}
              </button>
            )}
          </div>
        </div>
      </form>
    </div>
  );
};
