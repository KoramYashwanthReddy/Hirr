import React from 'react';
import { ResetPasswordForm } from '../components/ResetPasswordForm';
import { ResetPasswordSuccessModal } from '../components/ResetPasswordSuccessModal';
import { InvalidResetToken } from '../components/InvalidResetToken';
import { useResetPasswordForm } from '../hooks/useResetPasswordForm';
import { authStyles } from '../styles/auth.styles';

export const ResetPasswordCardSection: React.FC = () => {
  const {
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
  } = useResetPasswordForm();

  return (
    <div className={authStyles.card}>
      {!isValidToken ? (
        <InvalidResetToken />
      ) : (
        <>
          <ResetPasswordForm
            newPassword={newPassword}
            setNewPassword={setNewPassword}
            confirmPassword={confirmPassword}
            setConfirmPassword={setConfirmPassword}
            showPassword={showPassword}
            setShowPassword={setShowPassword}
            showConfirmPassword={showConfirmPassword}
            setShowConfirmPassword={setShowConfirmPassword}
            strength={strength}
            isLoading={isLoading}
            errorMessage={errorMessage}
            onSubmit={handleSubmit}
          />
          {isSuccess && (
            <ResetPasswordSuccessModal
              countdown={countdown}
              onProceed={handleProceedToSignIn}
            />
          )}
        </>
      )}
    </div>
  );
};
