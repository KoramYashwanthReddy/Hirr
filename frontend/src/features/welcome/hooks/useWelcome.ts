import { useState, useEffect, useCallback } from 'react';
import { welcomeApi } from '../api/welcome.api';
import { ROLE_WELCOME_CONFIGS, DEFAULT_WELCOME_CONFIG } from '../data/welcome.data';
import { ROLE_REDIRECT_MAP } from '../../auth/data/auth.data';
import { UserSession } from '../../auth/types/auth.types';
import { WelcomeRoleConfig, WelcomePreferences } from '../types/welcome.types';
import { getBrowserAccessToken } from '../../../core/auth/session';

export const useWelcome = () => {
  const [user, setUser] = useState<UserSession | null>(null);
  const [roleConfig, setRoleConfig] = useState<WelcomeRoleConfig>(DEFAULT_WELCOME_CONFIG);
  const [isLoading, setIsLoading] = useState(true);
  const [isCompleting, setIsCompleting] = useState(false);
  const [preferences, setPreferences] = useState<WelcomePreferences>({
    theme: 'system',
    emailAlerts: true,
    pushNotifications: false,
  });

  const getTargetUrl = useCallback((role?: string) => {
    if (role === 'COMPANY_OWNER') {
      const coStatus = (localStorage.getItem('hyrr_company_status') || '').toUpperCase();
      if (!coStatus || (coStatus !== 'APPROVED' && coStatus !== 'VERIFIED')) {
        return '/onboarding/verification';
      }
    }
    return ROLE_REDIRECT_MAP[role || 'USER'] || '/app/user/';
  }, []);

  const checkWelcomeEligibility = useCallback(async () => {
    const token = getBrowserAccessToken();
    if (!token) {
      window.location.replace('/auth/login/');
      return;
    }

    try {
      const userRes = await welcomeApi.getCurrentUser();
      const currentUser = userRes.data || null;

      if (!currentUser) {
        window.location.replace('/auth/login/');
        return;
      }
      setUser(currentUser);

      const userIdKey = currentUser.id ? `hyrr_welcome_completed_${currentUser.id}` : null;
      const emailKey = `hyrr_welcome_completed_email_${currentUser.email}`;
      const localCompleted = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
        localStorage.getItem(emailKey) === 'true';

      const statusRes = await welcomeApi.getStatus();
      const isBackendCompleted = statusRes.data?.status === 'COMPLETED';

      // One-time only invariant: If already completed, skip directly to workspace
      if (localCompleted || isBackendCompleted) {
        window.location.replace(getTargetUrl(currentUser.role));
        return;
      }

      const isSupport = currentUser.role && (currentUser.role.includes('SUPPORT') || currentUser.role.includes('SPECIALIST') || currentUser.role.includes('ESCALATION') || currentUser.role.includes('SUCCESS') || currentUser.role.includes('AUDITOR'));
      const isAdminRole = currentUser.role && (currentUser.role.includes('ADMIN'));
      const matchedConfig = ROLE_WELCOME_CONFIGS[currentUser.role] || (isSupport && ROLE_WELCOME_CONFIGS.SUPPORT_AGENT ? {
        ...ROLE_WELCOME_CONFIGS.SUPPORT_AGENT,
        role: currentUser.role,
        roleBadge: currentUser.role.replace(/_/g, ' '),
        defaultPath: getTargetUrl(currentUser.role),
      } : isAdminRole && ROLE_WELCOME_CONFIGS.ADMIN ? {
        ...ROLE_WELCOME_CONFIGS.ADMIN,
        role: currentUser.role,
        roleBadge: currentUser.role.replace(/_/g, ' '),
        defaultPath: getTargetUrl(currentUser.role),
      } : DEFAULT_WELCOME_CONFIG);
      setRoleConfig(matchedConfig);
    } catch {
      // In case of network check failure, gracefully allow onboarding or fallback to login
    } finally {
      setIsLoading(false);
    }
  }, [getTargetUrl]);

  useEffect(() => {
    checkWelcomeEligibility();
  }, [checkWelcomeEligibility]);

  const handleEnterWorkspace = async () => {
    if (isCompleting || !user) return;
    setIsCompleting(true);

    try {
      await welcomeApi.completeOnboarding();
    } catch {
      // Non-blocking completion
    } finally {
      if (user.id) localStorage.setItem(`hyrr_welcome_completed_${user.id}`, 'true');
      localStorage.setItem(`hyrr_welcome_completed_email_${user.email}`, 'true');
      localStorage.setItem('hyrr_welcome_preferences', JSON.stringify(preferences));

      const target = getTargetUrl(user.role);
      window.location.replace(target);
    }
  };

  return {
    user,
    roleConfig,
    isLoading,
    isCompleting,
    preferences,
    setPreferences,
    handleEnterWorkspace,
  };
};
