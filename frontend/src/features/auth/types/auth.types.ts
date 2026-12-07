/**
 * Authentication Feature TypeScript Contracts
 * Adheres to rules/ui/stack.md and rules/ui/limits.md (Zero `any`)
 */

export interface UserSession {
  id?: number | string;
  email: string;
  firstName?: string;
  lastName?: string;
  role: string;
  companyId?: number | string;
  avatarUrl?: string;
}

export interface LoginCredentials {
  email: string;
  password: string;
  rememberMe?: boolean;
}

export interface LoginResponseData {
  accessToken?: string;
  tokenType?: string;
  expiresIn?: number;
  requiresTwoFactor?: boolean;
  tempToken?: string;
  twoFactorEmail?: string;
  user?: UserSession;
}

export interface AuthApiResponse<T = unknown> {
  success: boolean;
  message?: string;
  data?: T;
  correlationId?: string;
  errorCode?: string;
}

export interface TwoFactorChallengeState {
  requiresTwoFactor: boolean;
  tempToken: string;
  twoFactorEmail: string;
}

export interface TwoFactorVerifyPayload {
  tempToken: string;
  code: string;
  rememberDevice?: boolean;
}

export type SsoProviderId = 'google' | 'apple' | 'microsoft';

export interface SsoProvider {
  id: SsoProviderId;
  name: string;
  title: string;
  ariaLabel: string;
}

export interface LanguageOption {
  code: string;
  label: string;
}

export interface InvitationValidationData {
  valid: boolean;
  invitationToken?: string;
  companyId?: number | string;
  companyName?: string;
  companyDomain?: string;
  companyLogoUrl?: string | null;
  companyDescription?: string | null;
  companyIndustry?: string | null;
  jobsCount?: number;
  invitedEmail: string;
  fullName?: string;
  department?: string;
  role?: string;
  roleDisplayName?: string;
  invitedByName?: string;
  expiresAtFormatted?: string;
  expiresAt?: string;
  requiresAccountCreation?: boolean;
  isAlreadyMember?: boolean;
  statusMessage?: string;
}

export interface AcceptInvitationPayload {
  firstName?: string;
  lastName?: string;
  password?: string;
}

export interface AcceptInvitationResponse {
  token?: string;
  user?: string;
  companyId?: number | string;
  companyName?: string;
  role?: string;
  message?: string;
}

export interface RegisterPayload {
  firstName?: string;
  lastName?: string;
  email: string;
  password: string;
  emailVerificationToken: string;
  referralToken?: string;
}

export interface SendOtpPayload {
  email: string;
}

export interface VerifyOtpPayload {
  email: string;
  otpCode: string;
}

export interface EmailVerificationResponse {
  verified?: boolean;
  verificationToken?: string;
}

export type RegisterStep = 'details' | 'otp' | 'profile' | 'complete';

export interface InitialProfilePayload {
  firstName: string;
  lastName: string;
  headline?: string;
  bio?: string;
  phone?: string;
  country?: string;
  city?: string;
  currentStatus?: string;
}

export interface PasswordRuleChecks {
  length: boolean;
  upper: boolean;
  lower: boolean;
  number: boolean;
  special: boolean;
}

export interface PasswordStrengthResult {
  score: number;
  label: string;
  color: string;
  segments: number;
  checks: PasswordRuleChecks;
}

export interface ForgotPasswordPayload {
  email: string;
}

export interface ForgotPasswordResponseData {
  message: string;
}

export interface ResetPasswordPayload {
  email?: string;
  token: string;
  newPassword: string;
}

export type AuthHeaderMode =
  | 'login'
  | 'register'
  | 'forgot-password'
  | 'reset-password'
  | '2fa'
  | 'invitation'
  | 'invitation-expired';

