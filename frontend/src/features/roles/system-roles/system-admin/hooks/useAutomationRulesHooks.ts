import { useState, useEffect, useCallback } from 'react';
import { systemAdminAutomationsApi } from '../api/system-admin-automations.api';
import {
  AutomationRuleItem,
  AutomationStats,
  CreateAutomationRulePayload,
  EmergencyControlStatus,
  AutomationCatalogItem,
} from '../types/system-admin-automations.types';

export const useAutomationRules = () => {
  const [rules, setRules] = useState<AutomationRuleItem[]>([]);
  const [stats, setStats] = useState<AutomationStats | null>(null);
  const [emergencyStatus, setEmergencyStatus] = useState<EmergencyControlStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [rulesRes, statsRes, emergencyRes] = await Promise.all([
        systemAdminAutomationsApi.getRules(),
        systemAdminAutomationsApi.getStats(),
        systemAdminAutomationsApi.getEmergencyStatus(),
      ]);
      setRules(rulesRes);
      setStats(statsRes);
      setEmergencyStatus(emergencyRes);
    } catch {
      setError('Failed to load automation rules.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const toggle = async (id: number) => {
    const ok = await systemAdminAutomationsApi.toggleRule(id);
    if (ok) await load();
    return ok;
  };

  const remove = async (id: number) => {
    const ok = await systemAdminAutomationsApi.deleteRule(id);
    if (ok) await load();
    return ok;
  };

  const create = async (payload: CreateAutomationRulePayload) => {
    const res = await systemAdminAutomationsApi.createRule(payload);
    if (res) await load();
    return res;
  };

  const filteredRules = rules.filter((r) => {
    const matchSearch = !search || r.name.toLowerCase().includes(search.toLowerCase()) || (r.ruleCode && r.ruleCode.toLowerCase().includes(search.toLowerCase()));
    const matchStatus = status === 'ALL' || (status === 'ACTIVE' && r.enabled) || (status === 'PAUSED' && !r.enabled);
    return matchSearch && matchStatus;
  });

  return {
    rules: filteredRules,
    totalCount: rules.length,
    stats,
    emergencyStatus,
    loading,
    error,
    search,
    setSearch,
    status,
    setStatus,
    refresh: load,
    toggle,
    remove,
    create,
  };
};

export const useAutomationBuilder = () => {
  const [catalog, setCatalog] = useState<AutomationCatalogItem | null>(null);
  const [validating, setValidating] = useState(false);
  const [validationResult, setValidationResult] = useState<{ valid: boolean; errors?: string[] } | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    systemAdminAutomationsApi.getCatalog().then(setCatalog).catch(() => {});
  }, []);

  const validate = async (payload: Record<string, unknown>) => {
    setValidating(true);
    try {
      const res = await systemAdminAutomationsApi.validateDefinition(payload);
      setValidationResult(res);
      return res.valid;
    } finally {
      setValidating(false);
    }
  };

  const save = async (payload: CreateAutomationRulePayload) => {
    setSaving(true);
    try {
      return await systemAdminAutomationsApi.createRule(payload);
    } finally {
      setSaving(false);
    }
  };

  return { catalog, validating, validationResult, saving, validate, save };
};
