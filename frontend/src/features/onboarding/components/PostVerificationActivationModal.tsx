import React, { useState, useEffect, useMemo } from 'react';
import { ArrowRight, ArrowLeft } from 'lucide-react';
import { postVerificationApi, DynamicPlan, PostVerificationPayload } from '../api/post-verification.api';
import { ActivationHeader } from './activation/ActivationHeader';
import { ActivationPlanStep } from './activation/ActivationPlanStep';
import { ActivationRoleStep } from './activation/ActivationRoleStep';
import { ActivationSecurityStep } from './activation/ActivationSecurityStep';
import { ActivationCompleteStep } from './activation/ActivationCompleteStep';

interface PostVerificationActivationModalProps {
  isOpen: boolean;
  onClose: () => void;
  companyId: string | number;
  companyName: string;
  caseId: string;
  userEmail?: string;
  userRole?: string;
  onCompleted?: (targetUrl: string) => void;
}

export const PostVerificationActivationModal: React.FC<PostVerificationActivationModalProps> = ({
  isOpen,
  onClose,
  companyId,
  companyName,
  caseId,
  userRole = 'COMPANY_OWNER',
  onCompleted,
}) => {
  const [currentStep, setCurrentStep] = useState<1 | 2 | 3 | 4>(1);

  const [billingInterval, setBillingInterval] = useState<'MONTHLY' | 'ANNUAL'>('ANNUAL');
  const [plans, setPlans] = useState<DynamicPlan[]>([]);
  const [selectedPlanId, setSelectedPlanId] = useState<string | number | null>(null);
  const [isLoadingPlans, setIsLoadingPlans] = useState(true);

  // Step 2: Role State
  const [selectedRole, setSelectedRole] = useState<string>(userRole.toUpperCase() || 'COMPANY_OWNER');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [jobTitle, setJobTitle] = useState('');
  const [department, setDepartment] = useState('');

  // Step 3: Password State
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isChangingPassword, setIsChangingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [passwordSuccess, setPasswordSuccess] = useState<string | null>(null);

  // Step 4: Final Workspace Routing
  const [finalWorkspaceUrl, setFinalWorkspaceUrl] = useState<string>('/app/company-owner/dashboard/dashboard.html');

  useEffect(() => {
    let mounted = true;
    if (isOpen) {
      setIsLoadingPlans(true);
      postVerificationApi.fetchPlans().then((data) => {
        if (!mounted) return;
        setPlans(data);
        if (data.length > 0 && !selectedPlanId) {
          const popular = data.find((p) => p.isPopular) || data[1] || data[0];
          setSelectedPlanId(popular.id);
        }
        setIsLoadingPlans(false);
      });
    }
    return () => { mounted = false; };
  }, [isOpen, selectedPlanId]);

  const selectedPlan = useMemo(() => {
    return plans.find((p) => p.id === selectedPlanId) || plans[0] || null;
  }, [plans, selectedPlanId]);

  const passwordValidation = useMemo(() => {
    const pwd = newPassword || '';
    const hasMinLength = pwd.length >= 15 && pwd.length <= 128;
    const hasUpper = /[A-Z]/.test(pwd);
    const hasLower = /[a-z]/.test(pwd);
    const hasDigit = /[0-9]/.test(pwd);
    const hasSpecial = /[^A-Za-z0-9]/.test(pwd);
    const matchesConfirm = pwd.length > 0 && pwd === confirmPassword;
    const isNotCommon = !['password', 'password123', 'admin123', 'qwerty', '12345678', 'welcome', 'hyrrapp'].includes(pwd.toLowerCase());

    let score = 0;
    if (hasMinLength) score += 35;
    if (hasUpper && hasLower) score += 20;
    if (hasDigit) score += 15;
    if (hasSpecial) score += 15;
    if (isNotCommon && pwd.length >= 16) score += 15;

    return {
      hasMinLength, hasUpper, hasLower, hasDigit, hasSpecial,
      matchesConfirm, isNotCommon, score: Math.min(score, 100),
      isValid: hasMinLength && matchesConfirm && isNotCommon,
    };
  }, [newPassword, confirmPassword]);

  if (!isOpen) return null;

  const handleExecutePasswordChange = async (e: React.FormEvent) => {
    e.preventDefault();
    setPasswordError(null);
    setPasswordSuccess(null);

    if (!passwordValidation.isValid) {
      if (!passwordValidation.hasMinLength) {
        setPasswordError('New password must be between 15 and 128 characters.');
        return;
      }
      if (!passwordValidation.matchesConfirm) {
        setPasswordError('New password and confirmation do not match.');
        return;
      }
    }

    setIsChangingPassword(true);
    try {
      const res = await postVerificationApi.updatePassword(currentPassword, newPassword);
      if (res.success) {
        setPasswordSuccess(res.message);
        setTimeout(() => handleProceedToFinal(), 800);
      } else {
        const errVal = res.errors && typeof res.errors === 'object' ? Object.values(res.errors)[0] : null;
        setPasswordError(typeof errVal === 'string' ? errVal : res.message);
      }
    } catch (err: any) {
      setPasswordError(err?.message || 'Failed to update password.');
    } finally {
      setIsChangingPassword(false);
    }
  };

  const handleProceedToFinal = async () => {
    const payload: PostVerificationPayload = {
      companyId, planId: selectedPlan?.id || 2, planCode: selectedPlan?.code || 'GROWTH',
      billingInterval, role: selectedRole, firstName, lastName, jobTitle, department,
    };
    const res = await postVerificationApi.finalizeActivation(payload);
    setFinalWorkspaceUrl(res.targetWorkspaceUrl);
    setCurrentStep(4);
  };

  const handleCompleteAndNavigate = () => {
    if (onCompleted) onCompleted(finalWorkspaceUrl);
    else window.location.href = finalWorkspaceUrl;
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-5 overflow-y-auto bg-zinc-950/75 backdrop-blur-sm animate-in fade-in duration-200">
      <div className="relative w-full max-w-4xl bg-white rounded-3xl border border-zinc-200/90 shadow-2xl overflow-hidden my-auto flex flex-col max-h-[92vh]">
        <ActivationHeader
          caseId={caseId}
          companyName={companyName}
          currentStep={currentStep}
          onClose={onClose}
        />

        <div className="flex-1 overflow-y-auto p-5 sm:p-7 space-y-6 bg-zinc-50/60">
          {currentStep === 1 && (
            <ActivationPlanStep
              plans={plans}
              selectedPlanId={selectedPlanId}
              onSelectPlanId={setSelectedPlanId}
              billingInterval={billingInterval}
              onToggleBillingInterval={setBillingInterval}
              isLoading={isLoadingPlans}
            />
          )}

          {currentStep === 2 && (
            <ActivationRoleStep
              selectedPlan={selectedPlan}
              selectedRole={selectedRole}
              onSelectRole={setSelectedRole}
              firstName={firstName}
              onFirstNameChange={setFirstName}
              lastName={lastName}
              onLastNameChange={setLastName}
              jobTitle={jobTitle}
              onJobTitleChange={setJobTitle}
              department={department}
              onDepartmentChange={setDepartment}
            />
          )}

          {currentStep === 3 && (
            <ActivationSecurityStep
              currentPassword={currentPassword}
              onCurrentPasswordChange={setCurrentPassword}
              newPassword={newPassword}
              onNewPasswordChange={setNewPassword}
              confirmPassword={confirmPassword}
              onConfirmPasswordChange={setConfirmPassword}
              passwordValidation={passwordValidation}
              passwordError={passwordError}
              passwordSuccess={passwordSuccess}
              isChangingPassword={isChangingPassword}
              onSubmit={handleExecutePasswordChange}
              onBack={() => setCurrentStep(2)}
            />
          )}

          {currentStep === 4 && (
            <ActivationCompleteStep
              caseId={caseId}
              companyName={companyName}
              selectedPlan={selectedPlan}
              billingInterval={billingInterval}
              selectedRole={selectedRole}
              finalWorkspaceUrl={finalWorkspaceUrl}
              onNavigate={handleCompleteAndNavigate}
            />
          )}
        </div>

        {currentStep < 3 && (
          <div className="p-4 sm:p-5 bg-white border-t border-zinc-200 flex items-center justify-between shrink-0">
            {currentStep === 1 ? (
              <div className="text-xs text-zinc-500">Plan selected: <span className="font-bold text-zinc-900">{selectedPlan?.name}</span></div>
            ) : (
              <button type="button" onClick={() => setCurrentStep(1)} className="inline-flex items-center gap-1.5 text-xs font-semibold text-zinc-600 hover:text-zinc-900 cursor-pointer">
                <ArrowLeft size={14} /> <span>Back to Plans</span>
              </button>
            )}

            <button
              type="button"
              onClick={() => setCurrentStep((s) => (s + 1) as 2 | 3)}
              className="inline-flex items-center gap-1.5 px-6 py-2.5 rounded-xl text-xs font-bold text-white bg-zinc-950 hover:bg-zinc-800 shadow-md cursor-pointer"
            >
              <span>{currentStep === 1 ? 'Continue to Role Assignment' : 'Continue to Security & Password'}</span>
              <ArrowRight size={14} />
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
