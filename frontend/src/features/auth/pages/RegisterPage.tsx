import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { RegisterCardSection } from '../sections/RegisterCardSection';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const RegisterPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="register" />

      <main id="main-content" className={authStyles.mainContent}>
        <RegisterCardSection />
      </main>

      <AuthFooter />
    </div>
  );
};
