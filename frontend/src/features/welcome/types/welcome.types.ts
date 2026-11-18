/**
 * Welcome Feature TypeScript Contracts
 * Adheres to rules/ui/stack.md and rules/ui/limits.md (Zero `any`)
 */

export interface RoleHighlight {
  title: string;
  description: string;
  iconName: 'shield' | 'zap' | 'users' | 'briefcase' | 'bar-chart' | 'settings' | 'award';
}

export interface WelcomeRoleConfig {
  role: string;
  roleBadge: string;
  headline: string;
  description: string;
  highlights: RoleHighlight[];
  defaultPath: string;
}

export interface WelcomePreferences {
  theme: 'light' | 'dark' | 'system';
  emailAlerts: boolean;
  pushNotifications: boolean;
}

export interface UserOnboardingStatus {
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';
  completedAt?: string | null;
  profileCompletionPercentage?: number;
}
