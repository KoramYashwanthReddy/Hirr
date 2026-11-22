import { useState, useEffect } from 'react';
import { systemAdminBillingSettingsApi } from '../api/system-admin-billing-settings.api';
import { BillingSettingsConfig } from '../types/system-admin-billing.types';
import { DEFAULT_BILLING_SETTINGS } from '../data/system-admin-billing.data';

export const useSystemAdminBillingSettings = () => {
  const [settings, setSettings] = useState<BillingSettingsConfig>(DEFAULT_BILLING_SETTINGS);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const loadSettings = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminBillingSettingsApi.getSettings();
      setSettings(data);
    } catch {
      setError('Unable to load statutory billing settings.');
    } finally {
      setLoading(false);
    }
  };

  const saveSettings = async (updates: Partial<BillingSettingsConfig>) => {
    setSaving(true);
    setError(null);
    setSuccess(null);
    try {
      await systemAdminBillingSettingsApi.saveSettings(updates);
      setSettings((prev) => ({ ...prev, ...updates }));
      setSuccess('Billing and statutory tax configurations successfully saved.');
    } catch {
      setError('Failed to update billing settings.');
    } finally {
      setSaving(false);
    }
  };

  useEffect(() => {
    loadSettings();
  }, []);

  return {
    settings,
    loading,
    saving,
    error,
    success,
    clearSuccess: () => setSuccess(null),
    saveSettings,
    reload: loadSettings,
  };
};
