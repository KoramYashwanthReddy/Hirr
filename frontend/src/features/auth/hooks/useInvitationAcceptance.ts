import { useState, useEffect, useCallback, FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { invitationApi } from '../api/invitation.api';
import { InvitationValidationData } from '../types/auth.types';
import { getBrowserAccessToken } from '../../../core/auth/session';

function splitFullName(fullName?: string): { firstName: string; lastName: string } {
  const parts = (fullName || '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return { firstName: '', lastName: '' };
  if (parts.length === 1) return { firstName: parts[0], lastName: '' };
  return { firstName: parts[0], lastName: parts.slice(1).join(' ') };
}

export function useInvitationAcceptance() {
  const navigate = useNavigate();
  const [token, setToken] = useState<string>('');
  const [validation, setValidation] = useState<InvitationValidationData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const isAuthenticated = Boolean(getBrowserAccessToken());

  const validateToken = useCallback(async (inviteToken: string) => {
    setIsLoading(true);
    setLoadError(null);
    try {
      const res = await invitationApi.validateInvitation(inviteToken);
      if (res.success && res.data) {
        setValidation(res.data);
        const parsed = splitFullName(res.data.fullName);
        setFirstName((prev) => prev || parsed.firstName);
        setLastName((prev) => prev || parsed.lastName);
      } else {
        setLoadError(res.message || 'Unable to verify invitation.');
      }
    } catch {
      setLoadError('Network error while verifying your invitation. Please try again.');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlToken = (params.get('token') || params.get('inviteToken') || '').trim();
    setToken(urlToken);
    if (!urlToken) {
      setLoadError('No invitation token was found in this link. Please open the full link from your invitation email.');
      setIsLoading(false);
      return;
    }
    validateToken(urlToken);
  }, [validateToken]);

  const handleAccept = async (e?: FormEvent) => {
    if (e) e.preventDefault();
    if (!token || !validation?.valid || isSubmitting) return;
    setSubmitError(null);

    if (validation.requiresAccountCreation) {
      if (!firstName.trim() || !lastName.trim()) {
        setSubmitError('Please enter your first and last name.');
        return;
      }
      const passwordLength = Array.from(password).length;
      if (passwordLength < 15 || passwordLength > 256) {
        setSubmitError('Password must be between 15 and 256 characters long.');
        return;
      }
      if (password !== confirmPassword) {
        setSubmitError('Passwords do not match.');
        return;
      }
    }

    setIsSubmitting(true);
    try {
      const payload = validation.requiresAccountCreation
        ? { firstName: firstName.trim(), lastName: lastName.trim(), password }
        : undefined;
      const res = await invitationApi.acceptInvitation(token, payload);
      if (res.success && res.data) {
        invitationApi.saveAcceptedSession(res.data);
        navigate(`/onboarding/role-activation?token=${encodeURIComponent(token)}`, { replace: true });
      } else {
        setSubmitError(res.message || 'Could not accept invitation. Please try again.');
      }
    } catch {
      setSubmitError('Network error while accepting invitation. Please retry.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return {
    token,
    validation,
    isLoading,
    isSubmitting,
    loadError,
    submitError,
    isAuthenticated,
    firstName,
    setFirstName,
    lastName,
    setLastName,
    password,
    setPassword,
    confirmPassword,
    setConfirmPassword,
    showPassword,
    setShowPassword,
    retryValidation: () => (token ? validateToken(token) : undefined),
    handleAccept,
  };
}
