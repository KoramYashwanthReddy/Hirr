/**
 * Public barrel export for the Authentication feature module
 * Following rules/ui/folder-structure.md
 */

// Pages
export { LoginPage } from './pages/LoginPage';
export { RegisterPage } from './pages/RegisterPage';
export { ForgotPasswordPage } from './pages/ForgotPasswordPage';
export { ResetPasswordPage } from './pages/ResetPasswordPage';
export { TwoFactorPage } from './pages/TwoFactorPage';
export { DeviceTrustPage } from './pages/DeviceTrustPage';
export { OAuthCallbackPage } from './pages/OAuthCallbackPage';
export { InvitationAcceptancePage } from './pages/InvitationAcceptancePage';
export { InvitationExpiredPage } from './pages/InvitationExpiredPage';

// Sections
export { AuthCardSection } from './sections/AuthCardSection';
export { RegisterCardSection } from './sections/RegisterCardSection';
export { ForgotPasswordCardSection } from './sections/ForgotPasswordCardSection';
export { ResetPasswordCardSection } from './sections/ResetPasswordCardSection';

// Components
export { AuthHeader } from './components/AuthHeader';
export { LoginForm } from './components/LoginForm';
export { RegisterForm } from './components/RegisterForm';
export { RegisterOtpStep } from './components/RegisterOtpStep';
export { RegisterProfileStep } from './components/RegisterProfileStep';
export { SixDigitOtpInput } from './components/SixDigitOtpInput';
export { RegisterCompleteStep } from './components/RegisterCompleteStep';
export { PasswordStrengthMeter } from './components/PasswordStrengthMeter';
export { SocialLoginButtons } from './components/SocialLoginButtons';
export { TwoFactorChallenge } from './components/TwoFactorChallenge';
export { AuthFooter } from './components/AuthFooter';
export { ForgotPasswordForm } from './components/ForgotPasswordForm';
export { ForgotPasswordSuccess } from './components/ForgotPasswordSuccess';
export { ResetPasswordForm } from './components/ResetPasswordForm';
export { ResetPasswordSuccessModal } from './components/ResetPasswordSuccessModal';
export { InvalidResetToken } from './components/InvalidResetToken';

// Hooks
export { useLoginForm } from './hooks/useLoginForm';
export { useRegisterForm } from './hooks/useRegisterForm';
export { useRegisterProfile } from './hooks/useRegisterProfile';
export { useForgotPasswordForm } from './hooks/useForgotPasswordForm';
export { useResetPasswordForm } from './hooks/useResetPasswordForm';

// API
export { authApi } from './api/auth.api';
export { registerApi } from './api/register.api';
export { passwordResetApi } from './api/password-reset.api';

// Data
export {
  SUPPORTED_LANGUAGES,
  SSO_PROVIDERS,
  ROLE_REDIRECT_MAP,
  AUTH_FOOTER_LINKS,
} from './data/auth.data';

// Styles
export { authStyles } from './styles/auth.styles';

// Types
export type {
  UserSession,
  LoginCredentials,
  LoginResponseData,
  AuthApiResponse,
  TwoFactorChallengeState,
  SsoProviderId,
  SsoProvider,
  LanguageOption,
  InvitationValidationData,
  ForgotPasswordPayload,
  ForgotPasswordResponseData,
  ResetPasswordPayload,
  AuthHeaderMode,
} from './types/auth.types';

export { AuthenticatorManagementPanel } from './components/AuthenticatorManagementPanel';
