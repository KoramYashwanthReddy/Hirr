import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { AuthCardSection } from '../sections/AuthCardSection';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const LoginPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="login" />

      <main id="main-content" className={authStyles.mainContent}>
        <AuthCardSection />
      </main>

      <AuthFooter />
    </div>
  );
};
