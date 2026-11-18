import React from 'react';
import { ForgotPasswordForm } from '../components/ForgotPasswordForm';
import { ForgotPasswordSuccess } from '../components/ForgotPasswordSuccess';
import { useForgotPasswordForm } from '../hooks/useForgotPasswordForm';
import { authStyles } from '../styles/auth.styles';

export const ForgotPasswordCardSection: React.FC = () => {
  const {
    email,
    setEmail,
    isLoading,
    errorMessage,
    isSuccess,
    submittedEmail,
    handleSubmit,
    handleTryAgain,
  } = useForgotPasswordForm();

  return (
    <div className={authStyles.card}>
      {isSuccess ? (
        <ForgotPasswordSuccess email={submittedEmail} onTryAgain={handleTryAgain} />
      ) : (
        <ForgotPasswordForm
          email={email}
          setEmail={setEmail}
          isLoading={isLoading}
          errorMessage={errorMessage}
          onSubmit={handleSubmit}
        />
      )}
    </div>
  );
};
