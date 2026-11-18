import React from 'react';
import { SocialLoginButtons } from '../components/SocialLoginButtons';
import { RegisterForm } from '../components/RegisterForm';
import { RegisterOtpStep } from '../components/RegisterOtpStep';
import { RegisterProfileStep } from '../components/RegisterProfileStep';
import { RegisterCompleteStep } from '../components/RegisterCompleteStep';
import { authStyles } from '../styles/auth.styles';
import { useRegisterForm } from '../hooks/useRegisterForm';
import { useRegisterProfile } from '../hooks/useRegisterProfile';

export const RegisterCardSection: React.FC = () => {
  const {
    step,
    setStep,
    email,
    setEmail,
    password,
    setPassword,
    confirmPassword,
    setConfirmPassword,
    termsAccepted,
    setTermsAccepted,
    showPassword,
    setShowPassword,
    otp,
    setOtp,
    strength,
    isLoading,
    ssoLoading,
    errorMessage,
    resendNotice,
    resendCountdown,
    handleDetailsSubmit,
    handleVerifyOtp,
    handleResendOtp,
    handleSsoClick,
  } = useRegisterForm();

  const profileHook = useRegisterProfile(() => setStep('complete'));

  const handleNavigateWorkspace = () => {
    window.location.href = '/welcome';
  };

  return (
    <div className={authStyles.card}>
      {step === 'details' && (
        <>
          <div className="text-center mb-6">
            <h1 className={authStyles.title}>Create your account</h1>
            <p className={authStyles.subtitle}>
              Join Hirr and take control of your talent and hiring journey.
            </p>
          </div>

          <SocialLoginButtons
            onSelectProvider={handleSsoClick}
            disabled={isLoading}
            loadingProvider={ssoLoading}
          />

          <div className={authStyles.dividerRow} aria-hidden="true">
            <div className={authStyles.dividerLine}>
              <div className="w-full border-t border-slate-200" />
            </div>
            <span className={authStyles.dividerText}>or with email</span>
          </div>

          <RegisterForm
            email={email}
            setEmail={setEmail}
            password={password}
            setPassword={setPassword}
            confirmPassword={confirmPassword}
            setConfirmPassword={setConfirmPassword}
            termsAccepted={termsAccepted}
            setTermsAccepted={setTermsAccepted}
            showPassword={showPassword}
            setShowPassword={setShowPassword}
            strength={strength}
            isLoading={isLoading}
            errorMessage={errorMessage}
            onSubmit={handleDetailsSubmit}
          />
        </>
      )}

      {step === 'otp' && (
        <RegisterOtpStep
          email={email}
          otp={otp}
          setOtp={setOtp}
          isLoading={isLoading}
          errorMessage={errorMessage}
          resendNotice={resendNotice}
          resendCountdown={resendCountdown}
          onVerify={handleVerifyOtp}
          onResend={handleResendOtp}
          onBack={() => setStep('details')}
        />
      )}

      {step === 'profile' && (
        <RegisterProfileStep
          firstName={profileHook.firstName}
          setFirstName={profileHook.setFirstName}
          lastName={profileHook.lastName}
          setLastName={profileHook.setLastName}
          headline={profileHook.headline}
          setHeadline={profileHook.setHeadline}
          bio={profileHook.bio}
          setBio={profileHook.setBio}
          phone={profileHook.phone}
          setPhone={profileHook.setPhone}
          country={profileHook.country}
          setCountry={profileHook.setCountry}
          city={profileHook.city}
          setCity={profileHook.setCity}
          currentStatus={profileHook.currentStatus}
          setCurrentStatus={profileHook.setCurrentStatus}
          isLoading={profileHook.isLoading}
          errorMessage={profileHook.errorMessage}
          onSubmit={profileHook.handleSubmit}
          onSkip={profileHook.handleSkip}
        />
      )}

      {step === 'complete' && (
        <RegisterCompleteStep
          email={email}
          onContinue={handleNavigateWorkspace}
        />
      )}
    </div>
  );
};
