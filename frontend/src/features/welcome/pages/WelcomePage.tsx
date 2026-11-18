import React from 'react';
import { Loader2 } from 'lucide-react';
import { WelcomeHeader } from '../components/WelcomeHeader';
import { WelcomeCardSection } from '../sections/WelcomeCardSection';
import { WelcomeFooter } from '../components/WelcomeFooter';
import { useWelcome } from '../hooks/useWelcome';
import { authStyles } from '../../auth/styles/auth.styles';

export const WelcomePage: React.FC = () => {
  const {
    user,
    roleConfig,
    isLoading,
    isCompleting,
    preferences,
    setPreferences,
    handleEnterWorkspace,
  } = useWelcome();

  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50">
        <div className="flex flex-col items-center gap-3 text-slate-500 text-sm font-medium">
          <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
          <span>Personalizing your talent workspace...</span>
        </div>
      </div>
    );
  }

  const displayName = user?.firstName
    ? `${user.firstName}${user.lastName ? ' ' + user.lastName : ''}`
    : (user?.email?.split('@')[0] || 'Member');

  return (
    <div className={authStyles.pageWrapper}>
      <WelcomeHeader roleBadge={roleConfig.roleBadge} />

      <main id="main-content" className="flex-1 w-full flex items-center justify-center px-4 py-8 sm:py-12">
        <WelcomeCardSection
          userName={displayName}
          roleConfig={roleConfig}
          isCompleting={isCompleting}
          preferences={preferences}
          setPreferences={setPreferences}
          onEnterWorkspace={handleEnterWorkspace}
        />
      </main>

      <WelcomeFooter />
    </div>
  );
};
