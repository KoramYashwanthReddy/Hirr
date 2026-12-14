import { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { onboardingApi } from '../api/onboarding.api';
import { RoleActivationSession, RoleActivationPayload } from '../types/onboarding.types';
import { getBrowserAccessToken } from '../../../core/auth/session';

export const useRoleActivation = () => {
  const navigate = useNavigate();
  const [session, setSession] = useState<RoleActivationSession | null>(null);
  const [currentStep, setCurrentStep] = useState(1);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [formData, setFormData] = useState<RoleActivationPayload>({
    step: 1,
    firstName: '',
    lastName: '',
    phone: '',
    jobTitle: '',
    department: '',
    yearsOfExperience: '1-3',
    linkedinUrl: '',
    roleSpecificData: {},
  });

  const initSession = useCallback(async () => {
    const params = new URLSearchParams(window.location.search);
    const token = params.get('token') || params.get('inviteToken');
    const authToken = getBrowserAccessToken();

    if (!authToken) {
      window.location.replace(`/auth/login/?inviteToken=${encodeURIComponent(token || '')}`);
      return;
    }

    if (!token) {
      setErrorMessage('No invitation token provided. Please use the link from your invitation email.');
      setIsLoading(false);
      return;
    }

    try {
      const res = await onboardingApi.initRoleActivation(token);
      if (res.success && res.data) {
        setSession(res.data);
        if (res.data.currentStep && res.data.currentStep > 1) {
          setCurrentStep(Math.min(res.data.currentStep, 4));
        }
      } else {
        setErrorMessage(res.message || 'Unable to initialize role activation.');
      }
    } catch {
      setErrorMessage('Network error while initializing activation session.');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    initSession();
  }, [initSession]);

  const handleNextStep = async () => {
    if (!session?.activationId || isSubmitting) return;
    setIsSubmitting(true);
    setErrorMessage(null);

    try {
      const res = await onboardingApi.updateRoleActivationStep(session.activationId, {
        ...formData,
        step: currentStep,
      });
      if (res.success && res.data) {
        setSession(res.data);
        setCurrentStep((prev) => Math.min(prev + 1, 4));
      } else {
        setErrorMessage(res.message || 'Failed to save progress.');
      }
    } catch {
      setErrorMessage('Network error saving step.');
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleConfirm = async () => {
    if (!session?.activationId || isSubmitting) return;
    setIsSubmitting(true);
    setErrorMessage(null);

    try {
      const saved = await onboardingApi.updateRoleActivationStep(session.activationId, {
        ...formData,
        step: 4,
        isDraft: false,
      });
      if (!saved.success || !saved.data) {
        setErrorMessage(saved.message || 'Failed to save the final activation step.');
        return;
      }
      const res = await onboardingApi.confirmRoleActivation(session.activationId);
      if (res.success) {
        const target = res.targetUrl || '/welcome';
        if (target.startsWith('/app/')) window.location.replace(target);
        else navigate(target, { replace: true });
      } else {
        setErrorMessage(res.message || 'Failed to finalize activation.');
      }
    } catch {
      setErrorMessage('Network error confirming activation.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return {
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
  };
};
