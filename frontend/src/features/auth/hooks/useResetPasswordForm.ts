import { useState, useMemo, useEffect, useRef, FormEvent } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { passwordResetApi } from '../api/password-reset.api';
import { evaluatePasswordStrength } from '../data/auth.data';
import { authApi } from '../api/auth.api';

export const useResetPasswordForm = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const token = useRef(
    searchParams.get('token')
      || (typeof window !== 'undefined' ? new URLSearchParams(window.location.hash.slice(1)).get('token') : null)
      || '',
  ).current;
  const email = searchParams.get('email') || '';
  useEffect(() => {
    if (!token || typeof window === 'undefined') return;
    const safeUrl = new URL(window.location.href);
    safeUrl.searchParams.delete('token');
    safeUrl.searchParams.delete('email');
    const fragmentParams = new URLSearchParams(safeUrl.hash.slice(1));
    fragmentParams.delete('token');
    safeUrl.hash = fragmentParams.toString() || '';
    window.history.replaceState(window.history.state, '', `${safeUrl.pathname}${safeUrl.search}${safeUrl.hash}`);
  }, [token]);
  const isValidToken = Boolean(token.trim());

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSuccess, setIsSuccess] = useState(false);
  const [countdown, setCountdown] = useState(5);

  const strength = useMemo(() => evaluatePasswordStrength(newPassword), [newPassword]);

  useEffect(() => {
    if (!isSuccess) return;
    const interval = setInterval(() => {
      setCountdown((prev) => {
        if (prev <= 1) {
          clearInterval(interval);
          navigate('/login');
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(interval);
  }, [isSuccess, navigate]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);

    if (!isValidToken) {
      setErrorMessage('Invalid or expired reset link. Please request a new one.');
      return;
    }
    const passwordLength = Array.from(newPassword).length;
    if (passwordLength < 15 || passwordLength > 128) {
      setErrorMessage('Password must be between 15 and 128 characters long.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setErrorMessage('Passwords do not match.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await passwordResetApi.resetPassword({
        email: email.trim() || undefined,
        token: token.trim(),
        newPassword,
      });

      if (!res.success) {
        setErrorMessage(res.message || 'Password reset failed. The link may have expired.');
        return;
      }
      authApi.clearSession();
      setIsSuccess(true);
    } catch {
      setErrorMessage('Network error while resetting password. Please try again.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleProceedToSignIn = () => {
    navigate('/login');
  };

  return {
    email,
    token,
    isValidToken,
    newPassword,
    setNewPassword,
    confirmPassword,
    setConfirmPassword,
    showPassword,
    setShowPassword,
    showConfirmPassword,
    setShowConfirmPassword,
    strength,
    isLoading,
    errorMessage,
    isSuccess,
    countdown,
    handleSubmit,
    handleProceedToSignIn,
  };
};
