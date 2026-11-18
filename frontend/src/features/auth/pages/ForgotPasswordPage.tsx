import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { ForgotPasswordCardSection } from '../sections/ForgotPasswordCardSection';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const ForgotPasswordPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="forgot-password" />

      <main id="main-content" className={authStyles.mainContent}>
        <ForgotPasswordCardSection />
      </main>

      <AuthFooter />
    </div>
  );
};
