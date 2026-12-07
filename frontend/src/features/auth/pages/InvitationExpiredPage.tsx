import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';
import { InvitationExpiredSection } from '../sections/InvitationExpiredSection';

export const InvitationExpiredPage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="invitation-expired" />

      <main id="main-content" className={authStyles.mainContent}>
        <InvitationExpiredSection />
      </main>

      <AuthFooter />
    </div>
  );
};
