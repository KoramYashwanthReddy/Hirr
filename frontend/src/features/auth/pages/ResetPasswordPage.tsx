import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { ResetPasswordCardSection } from '../sections/ResetPasswordCardSection';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const ResetPasswordPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="reset-password" />

      <main id="main-content" className={authStyles.mainContent}>
        <ResetPasswordCardSection />
      </main>

      <AuthFooter />
    </div>
  );
};
