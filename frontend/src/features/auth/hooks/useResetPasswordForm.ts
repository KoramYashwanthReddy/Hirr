import { useState, useMemo, useEffect, FormEvent } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { passwordResetApi } from '../api/password-reset.api';
import { evaluatePasswordStrength } from '../data/auth.data';

export const useResetPasswordForm = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const token = searchParams.get('token') || '';
  const email = searchParams.get('email') || '';
  const isValidToken = Boolean(token.trim() && email.trim());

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
    if (newPassword.length < 8) {
      setErrorMessage('Password must be at least 8 characters long.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setErrorMessage('Passwords do not match.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await passwordResetApi.resetPassword({
        email: email.trim(),
        token: token.trim(),
        newPassword,
      });

      if (!res.success) {
        setErrorMessage(res.message || 'Password reset failed. The link may have expired.');
        return;
      }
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
