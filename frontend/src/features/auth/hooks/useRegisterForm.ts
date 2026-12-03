import { useState, useEffect, useMemo, FormEvent } from 'react';
import { registerApi } from '../api/register.api';
import { authApi } from '../api/auth.api';
import { evaluatePasswordStrength } from '../data/auth.data';
import { RegisterStep, SsoProviderId } from '../types/auth.types';
export const useRegisterForm = () => {
  const [step, setStep] = useState<RegisterStep>('details');
  const [email, setEmail] = useState(() => new URLSearchParams(window.location.search).get('email') ?? '');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [otp, setOtp] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [ssoLoading, setSsoLoading] = useState<SsoProviderId | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [resendNotice, setResendNotice] = useState<string | null>(null);
  const [resendCountdown, setResendCountdown] = useState(0);
  const strength = useMemo(() => evaluatePasswordStrength(password), [password]);
  useEffect(() => {
    if (resendCountdown <= 0) return;
    const timer = setInterval(() => setResendCountdown((c) => c - 1), 1000);
    return () => clearInterval(timer);
  }, [resendCountdown]);
  const handleOtpChange = (val: string) => {
    setOtp(val);
    setErrorMessage(null);
  };
  const handleDetailsSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    const cleanEmail = email.trim().toLowerCase();
    if (!cleanEmail || !cleanEmail.includes('@')) {
      setErrorMessage('Please enter a valid work email address.');
      return;
    }
    const passwordLength = Array.from(password).length;
    if (passwordLength < 15 || passwordLength > 128) {
      setErrorMessage('Password must be between 15 and 128 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMessage('Passwords do not match.');
      return;
    }
    if (!termsAccepted) {
      setErrorMessage('Please accept the Terms of Service and Privacy Policy.');
      return;
    }
    setIsLoading(true);
    try {
      const res = await registerApi.sendOtp(cleanEmail);
      if (!res.success) {
        setErrorMessage(res.message || 'Failed to send verification code.');
        return;
      }
      setStep('otp');
      setResendCountdown(60);
      setOtp('');
      setResendNotice(null);
    } catch {
      setErrorMessage('Network error while requesting verification code.');
    } finally {
      setIsLoading(false);
    }
  };
  const handleVerifyOtp = async (e?: FormEvent, codeOverride?: string) => {
    if (e) e.preventDefault();
    setErrorMessage(null);
    const codeToVerify = (codeOverride !== undefined ? codeOverride : otp).trim();
    if (codeToVerify.length < 6) {
      setErrorMessage('Please enter the complete 6-digit code.');
      return;
    }
    setIsLoading(true);
    try {
      const cleanEmail = email.trim().toLowerCase();
      const verifyRes = await registerApi.verifyOtp(cleanEmail, codeToVerify);
      if (!verifyRes.success) {
        setErrorMessage(verifyRes.message || 'Invalid or expired code.');
        return;
      }
      const proof = verifyRes.data?.verificationToken;
      if (!proof) {
        setErrorMessage('Email verification could not be confirmed. Please request a new code.');
        return;
      }
      const regRes = await registerApi.register({ email: cleanEmail, password, emailVerificationToken: proof });
      if (!regRes.success) {
        setErrorMessage(regRes.message || 'Registration failed.');
        return;
      }
      await authApi.login({ email: cleanEmail, password });
      setStep('profile');
    } catch {
      setErrorMessage('Network error completing registration.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleResendOtp = async () => {
    if (resendCountdown > 0 || isLoading) return;
    setIsLoading(true);
    setErrorMessage(null);
    setResendNotice(null);
    try {
      const cleanEmail = email.trim().toLowerCase();
      const res = await registerApi.sendOtp(cleanEmail);
      if (!res.success) { setErrorMessage(res.message || 'Failed to resend code.'); return; }
      setResendCountdown(60);
      setOtp('');
      setResendNotice('A new 6-digit verification code has been sent to your email.');
    } catch {
      setErrorMessage('Network error while requesting verification code.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleSsoClick = async (provider: SsoProviderId) => {
    if (isLoading || ssoLoading) return;
    setErrorMessage(null);
    if (provider === 'apple') {
      setErrorMessage('Apple Single Sign-On is not currently enabled for this workspace.');
      return;
    }
    setSsoLoading(provider);
    try {
      const res = await authApi.startOAuth(provider);
      if (res.authUrl) window.location.href = res.authUrl;
      else setErrorMessage(`Single Sign-On URL not received for ${provider}.`);
    } catch {
      setErrorMessage(`Failed to initiate ${provider} single sign-on.`);
    } finally {
      setSsoLoading(null);
    }
  };

  return {
    step, setStep, email, setEmail, password, setPassword,
    confirmPassword, setConfirmPassword, termsAccepted, setTermsAccepted,
    showPassword, setShowPassword, otp, setOtp: handleOtpChange, isLoading, ssoLoading,
    errorMessage, resendNotice, resendCountdown, strength,
    handleDetailsSubmit, handleVerifyOtp, handleResendOtp, handleSsoClick,
  };
};
