import { useState, useEffect, useCallback } from 'react';
import {
  AdminProfileData,
  UpdateAdminProfilePayload,
  ChangePasswordPayload,
  TwoFactorStatusData,
  DeviceTrustData,
  AdminActivityLogItem,
  ProfileTabId,
} from '../types/system-admin-profile.types';
import { systemAdminProfileApi } from '../api/system-admin-profile.api';

export function useSystemAdminProfile() {
  const [activeTab, setActiveTab] = useState<ProfileTabId>('overview');
  const [profile, setProfile] = useState<AdminProfileData | null>(null);
  const [twoFactor, setTwoFactor] = useState<TwoFactorStatusData | null>(null);
  const [deviceTrust, setDeviceTrust] = useState<DeviceTrustData | null>(null);
  const [activityLogs, setActivityLogs] = useState<AdminActivityLogItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [p, tf, dt, al] = await Promise.all([
        systemAdminProfileApi.getProfile(),
        systemAdminProfileApi.get2FAStatus(),
        systemAdminProfileApi.getDeviceTrust(),
        systemAdminProfileApi.getActivityLogs(),
      ]);
      setProfile(p);
      setTwoFactor(tf);
      setDeviceTrust(dt);
      setActivityLogs(al);
    } catch {
      setFeedback({ type: 'error', message: 'Failed to load system admin profile data.' });
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleUpdateProfile = async (payload: UpdateAdminProfilePayload) => {
    setIsSaving(true);
    setFeedback(null);
    try {
      const updated = await systemAdminProfileApi.updateProfile(payload);
      setProfile(updated);
      setFeedback({ type: 'success', message: 'Admin profile updated and synchronized.' });
    } catch {
      setFeedback({ type: 'error', message: 'Failed to update administrator profile.' });
    } finally {
      setIsSaving(false);
    }
  };

  const handleChangePassword = async (payload: ChangePasswordPayload) => {
    setIsSaving(true);
    setFeedback(null);
    try {
      const res = await systemAdminProfileApi.changePassword(payload);
      setFeedback({ type: res.success ? 'success' : 'error', message: res.message });
      return res.success;
    } catch {
      setFeedback({ type: 'error', message: 'Error updating administrator password.' });
      return false;
    } finally {
      setIsSaving(false);
    }
  };

  const handleStart2FAEnrollment = async (currentPassword: string): Promise<boolean> => {
    setFeedback(null);
    try {
      const ok = await systemAdminProfileApi.start2FAEnrollment(currentPassword);
      if (ok) {
        setFeedback({ type: 'success', message: 'A verification code was sent to your account email.' });
        return true;
      }
      setFeedback({ type: 'error', message: 'Could not start 2FA enrollment. Verify your password and try again.' });
      return false;
    } catch {
      setFeedback({ type: 'error', message: 'Unable to update 2FA configuration.' });
      return false;
    }
  };

  const handleConfirm2FAEnrollment = async (code: string): Promise<boolean> => {
    setFeedback(null);
    try {
      const ok = await systemAdminProfileApi.confirm2FAEnrollment(code);
      if (!ok) {
        setFeedback({ type: 'error', message: 'The verification code was not accepted. Request a new code and try again.' });
        return false;
      }
      setTwoFactor((prev) => (prev ? { ...prev, enabled: true } : null));
      setFeedback({ type: 'success', message: 'Email-code 2FA is enabled. Existing sessions were revoked; sign in again to continue.' });
      return true;
    } catch {
      setFeedback({ type: 'error', message: 'Unable to verify the enrollment code.' });
      return false;
    }
  };

  const handleDisable2FA = async (currentPassword: string): Promise<boolean> => {
    setFeedback(null);
    try {
      const ok = await systemAdminProfileApi.disable2FA(currentPassword);
      if (!ok) {
        setFeedback({ type: 'error', message: 'The security setting was not changed. Verify your current password and try again.' });
        return false;
      }
      setTwoFactor((prev) => (prev ? { ...prev, enabled: false } : null));
      setFeedback({ type: 'success', message: 'Email-code 2FA is disabled. Existing sessions were revoked; sign in again to continue.' });
      return true;
    } catch {
      setFeedback({ type: 'error', message: 'Unable to update 2FA configuration.' });
      return false;
    }
  };

  return {
    activeTab,
    setActiveTab,
    profile,
    twoFactor,
    deviceTrust,
    activityLogs,
    isLoading,
    isSaving,
    feedback,
    setFeedback,
    handleUpdateProfile,
    handleChangePassword,
    handleStart2FAEnrollment,
    handleConfirm2FAEnrollment,
    handleDisable2FA,
    refreshData: loadData,
  };
}
