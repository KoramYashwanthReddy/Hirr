import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { TwoFactorChallenge } from '../components/TwoFactorChallenge';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const TwoFactorPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="2fa" />

      <main id="main-content" className={authStyles.mainContent}>
        <div className={`${authStyles.card} max-w-[460px] shadow-sm`}>
          <TwoFactorChallenge />
        </div>
      </main>

      <AuthFooter />
    </div>
  );
};
