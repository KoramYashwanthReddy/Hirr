/**
 * Public barrel export for the Welcome & First-Login Onboarding feature
 * Following rules/ui/folder-structure.md
 */

export { WelcomePage } from './pages/WelcomePage';
export { WelcomeCardSection } from './sections/WelcomeCardSection';
export { WelcomeHeader } from './components/WelcomeHeader';
export { WelcomeRoleCard } from './components/WelcomeRoleCard';
export { WelcomePreferences } from './components/WelcomePreferences';
export { WelcomeFooter } from './components/WelcomeFooter';
export { useWelcome } from './hooks/useWelcome';
export { welcomeApi } from './api/welcome.api';
export { ROLE_WELCOME_CONFIGS, DEFAULT_WELCOME_CONFIG } from './data/welcome.data';
export type { WelcomeRoleConfig, RoleHighlight, WelcomePreferences as IWelcomePreferences, UserOnboardingStatus } from './types/welcome.types';
