import React from 'react';
import { AuthHeader } from '../components/AuthHeader';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';
import { InvitationAcceptanceSection } from '../sections/InvitationAcceptanceSection';

export const InvitationAcceptancePage: React.FC = () => {
  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader mode="invitation" />

      <main id="main-content" className={authStyles.mainContent}>
        <InvitationAcceptanceSection />
      </main>

      <AuthFooter />
    </div>
  );
};
