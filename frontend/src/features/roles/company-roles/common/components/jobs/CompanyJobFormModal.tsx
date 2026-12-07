import React, { useEffect, useMemo, useRef, useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningFormDto, ScreeningQuestionField } from '../../api/company-job-forms.api';
import { CompanyJobDto, JobFormConfigDto, JobFormFieldConfigDto } from '../../types/company-jobs.types';
import { buildInitialJobValues, groupJobFormStages, isJobFieldVisible, validateJobSections } from '../../utils/job-form.utils';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { JobFormReviewPanel } from './JobFormReviewPanel';
import { ScreeningQuestionsEditor } from './ScreeningQuestionsEditor';

export interface CompanyJobFormModalProps {
  open: boolean;
  initialJob: CompanyJobDto | null;
  formConfig: JobFormConfigDto | null;
  initialQuestions?: ScreeningQuestionField[];
  templates?: ScreeningFormDto[];
  departments: string[];
  submitting: boolean;
  errorMessage: string | null;
  onClose: () => void;
  onSubmit: (payload: Partial<CompanyJobDto>, screeningQuestions: ScreeningQuestionField[]) => Promise<void>;
}

const EMPTY_QUESTIONS: ScreeningQuestionField[] = [];
const EMPTY_TEMPLATES: ScreeningFormDto[] = [];

export const CompanyJobFormModal: React.FC<CompanyJobFormModalProps> = ({
  open, initialJob, formConfig, initialQuestions = EMPTY_QUESTIONS, templates = EMPTY_TEMPLATES, departments, submitting, errorMessage, onClose, onSubmit,
}) => {
  const [values, setValues] = useState<Record<string, unknown>>({});
  const [questions, setQuestions] = useState<ScreeningQuestionField[]>([]);
  const [stepIndex, setStepIndex] = useState(0);
  const [maxVisitedStep, setMaxVisitedStep] = useState(0);
  const [validationError, setValidationError] = useState<string | null>(null);
  const wasOpenRef = useRef(false);

  const stages = useMemo(() => groupJobFormStages(formConfig?.sections || []), [formConfig]);
  const totalSteps = stages.length + 2;
  const isScreeningStep = stepIndex === stages.length;
  const isReviewStep = stepIndex === stages.length + 1;

  useEffect(() => {
    const justOpened = open && !wasOpenRef.current;
    wasOpenRef.current = open;
    if (!open) return;
    if (justOpened) {
      setStepIndex(0);
      setMaxVisitedStep(initialJob ? Math.max(0, totalSteps - 1) : 0);
      setValidationError(null);
      setValues(buildInitialJobValues(formConfig, initialJob));
      setQuestions(initialQuestions);
    } else if (formConfig && Object.keys(values).length === 0) {
      setValues(buildInitialJobValues(formConfig, initialJob));
    }
  }, [open, initialJob, formConfig, initialQuestions, totalSteps, values]);

  if (!open) return null;

  const currentStage = stages[stepIndex];
  const isLastStep = stepIndex >= totalSteps - 1;
  const setField = (key: string, value: unknown) => setValues((prev) => ({ ...prev, [key]: value }));

  const validateCurrent = () => {
    if (isScreeningStep) {
      const blank = questions.find((q) => !q.label.trim());
      return blank ? 'All screening questions must have a question prompt.' : null;
    }
    if (isReviewStep) return null;
    return currentStage ? validateJobSections(currentStage.sections, values) : null;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const err = validateCurrent();
    if (err) return setValidationError(err);
    setValidationError(null);
    if (!isLastStep) {
      const next = Math.min(stepIndex + 1, totalSteps - 1);
      setStepIndex(next);
      setMaxVisitedStep((prev) => Math.max(prev, next));
      return;
    }
    await onSubmit({
      ...values,
      requirements: (values.requirements as string) || (values.skills as string) || undefined,
    } as Partial<CompanyJobDto>, questions);
  };

  const renderControl = (field: JobFormFieldConfigDto) => {
    const val = values[field.fieldKey];
    const opts = field.fieldKey === 'department' && departments.length > 0
      ? Array.from(new Set([...departments, ...(field.options || [])]))
      : (field.options || []);
    if (field.fieldType === 'SELECT') {
      return (
        <select value={String(val ?? '')} onChange={(e) => setField(field.fieldKey, e.target.value)} className={`${companyRoleStyles.input} h-10`}>
          <option value="">{field.placeholder || `Select ${field.label}`}</option>
          {opts.map((o) => <option key={o} value={o}>{o}</option>)}
        </select>
      );
    }
    if (field.fieldType === 'TEXTAREA') {
      return <textarea rows={3} value={String(val ?? '')} placeholder={field.placeholder} onChange={(e) => setField(field.fieldKey, e.target.value)} className={companyRoleStyles.input} />;
    }
    const inputType = field.fieldType === 'NUMBER' ? 'number' : field.fieldType === 'DATE' ? 'date' : field.fieldType === 'EMAIL' ? 'email' : 'text';
    return <input type={inputType} value={val == null ? '' : String(val)} placeholder={field.placeholder} onChange={(e) => setField(field.fieldKey, inputType === 'number' ? (e.target.value === '' ? undefined : Number(e.target.value)) : e.target.value)} className={`${companyRoleStyles.input} h-10`} />;
  };

  const allStepLabels = [
    ...stages.map((s) => ({ key: s.key, title: s.title })),
    { key: 'screening', title: 'Screening Questions' },
    { key: 'review', title: 'Review & Submit' },
  ];
  const visibleSteps = allStepLabels.slice(0, Math.min(maxVisitedStep + 1, allStepLabels.length));
  const progressPct = totalSteps > 0 ? Math.round(((stepIndex + 1) / totalSteps) * 100) : 0;
  const activeError = validationError || errorMessage;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 backdrop-blur-[2px] p-2 sm:p-4" role="dialog" aria-modal="true" aria-labelledby="job-modal-title">
      <div className="w-full h-full flex flex-col rounded-2xl bg-[#FFFFFF] dark:bg-[#111113] border border-[#E4E4E7] dark:border-[#27272A] shadow-2xl overflow-hidden">
        <div className="flex items-center justify-between px-6 py-3.5 border-b border-[#E4E4E7] dark:border-[#27272A]">
          <h2 id="job-modal-title" className="text-base font-medium tracking-tight">{initialJob ? `Edit Job: ${initialJob.title}` : 'Create Job Posting'}</h2>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} disabled={submitting}>Close</button>
        </div>

        <nav aria-label="Completed and Active Stages" className="px-6 py-2.5 border-b border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#09090B]/60 flex flex-wrap items-center gap-2">
          {visibleSteps.map((st, idx) => {
            const active = idx === stepIndex;
            const completed = idx < stepIndex;
            return (
              <React.Fragment key={st.key}>
                {idx > 0 && <span className="text-xs text-[#A1A1AA]">›</span>}
                <button type="button" onClick={() => { setValidationError(null); setStepIndex(idx); }} className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs transition-colors ${active ? 'bg-[#2563EB] text-white font-medium' : 'text-[#52525B] dark:text-[#D4D4D8] hover:bg-[#E4E4E7]/60 dark:hover:bg-[#27272A]/60'}`}>
                  <span>{completed ? '✓' : '•'}</span>
                  <span>{st.title}</span>
                </button>
              </React.Fragment>
            );
          })}
        </nav>
        <div className="h-0.5 w-full bg-[#F4F4F5] dark:bg-[#27272A]"><div className="h-full bg-[#2563EB] transition-all duration-200" style={{ width: `${progressPct}%` }} /></div>

        {!formConfig || stages.length === 0 ? (
          <div className="p-6 flex-1"><CompanyStateBanner variant="loading" title="Loading Job Form Configuration" /></div>
        ) : (
          <form onSubmit={handleSubmit} className="flex-1 min-h-0 flex flex-col">
            <div className="flex-1 min-h-0 overflow-y-auto px-6 sm:px-10 py-6 space-y-5">
              {activeError && <div className="p-2.5 rounded-lg bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-xs text-[#DC2626] dark:text-[#F87171]">{activeError}</div>}
              {isReviewStep ? (
                <JobFormReviewPanel stages={stages} values={values} questions={questions} />
              ) : isScreeningStep ? (
                <div className="space-y-4">
                  <div className="pb-3 border-b border-[#E4E4E7] dark:border-[#27272A]">
                    <h3 className="text-base font-medium">Screening Questions</h3>
                    <p className="text-xs text-[#71717A] mt-0.5">Configure questions and expected answers to filter applicants.</p>
                  </div>
                  <ScreeningQuestionsEditor questions={questions} templates={templates} onChange={setQuestions} />
                </div>
              ) : currentStage && (
                <div className="space-y-4">
                  <div className="pb-3 border-b border-[#E4E4E7] dark:border-[#27272A]">
                    <h3 className="text-base font-medium">{currentStage.title}</h3>
                    <p className="text-xs text-[#71717A] mt-0.5">{currentStage.description}</p>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-x-6 gap-y-4 items-start">
                    {currentStage.sections.flatMap((s) => [...s.fields].sort((a, b) => (a.displayOrder ?? 0) - (b.displayOrder ?? 0))).filter((f) => isJobFieldVisible(f, values)).map((field) => {
                      if (field.fieldType === 'CHECKBOX') {
                        return (
                          <label key={field.fieldKey} className="sm:col-span-2 lg:col-span-3 flex items-start gap-3 p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] cursor-pointer">
                            <input type="checkbox" checked={Boolean(values[field.fieldKey])} onChange={(e) => setField(field.fieldKey, e.target.checked)} className="mt-0.5" />
                            <span className="text-xs"><span className="block text-[#18181B] dark:text-[#F4F4F5]">{field.label}</span>{field.helpText && <span className="text-[#71717A]">{field.helpText}</span>}</span>
                          </label>
                        );
                      }
                      return (
                        <label key={field.fieldKey} className={`block space-y-1.5 ${field.fieldType === 'TEXTAREA' ? 'sm:col-span-2 lg:col-span-3' : ''}`}>
                          <span className="block text-[13px] font-normal text-[#3F3F46] dark:text-[#D4D4D8]">{field.label}{field.required ? <span className="text-[#DC2626] ml-0.5">*</span> : ''}</span>
                          {renderControl(field)}
                          {field.helpText && <span className="block text-[11px] text-[#71717A] leading-tight">{field.helpText}</span>}
                        </label>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>

            <div className="flex items-center justify-between px-6 py-3.5 border-t border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#09090B]/60">
              <button type="button" onClick={() => { setValidationError(null); setStepIndex((i) => Math.max(0, i - 1)); }} disabled={stepIndex === 0 || submitting} className={companyRoleStyles.secondaryBtn}>← Previous</button>
              <div className="flex items-center gap-2">
                <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} disabled={submitting}>Close</button>
                <button type="submit" className={companyRoleStyles.primaryBtn} disabled={submitting}>
                  {isLastStep ? (submitting ? 'Saving...' : initialJob ? 'Save Changes' : 'Create Job') : 'Continue →'}
                </button>
              </div>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
