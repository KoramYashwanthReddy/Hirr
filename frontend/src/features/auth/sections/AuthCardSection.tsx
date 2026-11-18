import React from 'react';
import { SocialLoginButtons } from '../components/SocialLoginButtons';
import { LoginForm } from '../components/LoginForm';
import { TwoFactorChallenge } from '../components/TwoFactorChallenge';
import { authStyles } from '../styles/auth.styles';
import { useLoginForm } from '../hooks/useLoginForm';

export const AuthCardSection: React.FC = () => {
  const {
    email,
    setEmail,
    password,
    setPassword,
    rememberMe,
    setRememberMe,
    showPassword,
    setShowPassword,
    isLoading,
    ssoLoading,
    errorMessage,
    twoFactorState,
    setTwoFactorState,
    handleSubmit,
    handleOAuth,
    handlePostLoginRedirect,
  } = useLoginForm();

  return (
    <div className={authStyles.card}>
      {twoFactorState ? (
        <TwoFactorChallenge
          challenge={twoFactorState}
          onSuccess={handlePostLoginRedirect}
          onCancel={() => setTwoFactorState(null)}
        />
      ) : (
        <>
          <div className="text-center mb-6">
            <h1 className={authStyles.title}>Sign in to Hirr</h1>
            <p className={authStyles.subtitle}>
              Welcome back. Enter your credentials to access your talent workspace.
            </p>
          </div>

          <SocialLoginButtons
            onSelectProvider={handleOAuth}
            disabled={isLoading}
            loadingProvider={ssoLoading}
          />

          <div className={authStyles.dividerRow} aria-hidden="true">
            <div className={authStyles.dividerLine}>
              <div className="w-full border-t border-slate-200" />
            </div>
            <span className={authStyles.dividerText}>or with email</span>
          </div>

          <LoginForm
            email={email}
            setEmail={setEmail}
            password={password}
            setPassword={setPassword}
            rememberMe={rememberMe}
            setRememberMe={setRememberMe}
            showPassword={showPassword}
            setShowPassword={setShowPassword}
            isLoading={isLoading}
            errorMessage={errorMessage}
            onSubmit={handleSubmit}
          />
        </>
      )}
    </div>
  );
};
