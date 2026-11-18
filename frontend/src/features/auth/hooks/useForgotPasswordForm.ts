import { useState, FormEvent } from 'react';
import { passwordResetApi } from '../api/password-reset.api';

export const useForgotPasswordForm = () => {
  const [email, setEmail] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSuccess, setIsSuccess] = useState(false);
  const [submittedEmail, setSubmittedEmail] = useState('');

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);

    const cleanEmail = email.trim().toLowerCase();
    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
    if (!cleanEmail || !emailPattern.test(cleanEmail)) {
      setErrorMessage('Please enter a valid work email address.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await passwordResetApi.forgotPassword(cleanEmail);
      if (!res.success) {
        setErrorMessage(res.message || 'Unable to send reset link. Please try again.');
        return;
      }
      setSubmittedEmail(cleanEmail);
      setIsSuccess(true);
    } catch {
      setErrorMessage('Network error while requesting password reset link.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleTryAgain = () => {
    setIsSuccess(false);
    setEmail('');
    setSubmittedEmail('');
    setErrorMessage(null);
  };

  return {
    email,
    setEmail,
    isLoading,
    errorMessage,
    isSuccess,
    submittedEmail,
    handleSubmit,
    handleTryAgain,
  };
};
