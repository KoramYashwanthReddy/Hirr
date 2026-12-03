import { useState, useEffect, useCallback } from 'react';
import { systemAdminAutomationsApi } from '../api/system-admin-automations.api';
import {
  EmergencyControlStatus,
  UpdateEmergencyControlPayload,
  EmergencyAuditItem,
  AutomationInvestigationItem,
} from '../types/system-admin-automations.types';

export const useAutomationEmergency = () => {
  const [status, setStatus] = useState<EmergencyControlStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminAutomationsApi.getEmergencyStatus();
      setStatus(res);
    } catch {
      setError('Failed to load emergency controls.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const updateControl = async (payload: UpdateEmergencyControlPayload) => {
    setUpdating(true);
    try {
      const res = await systemAdminAutomationsApi.updateEmergencyControl(payload);
      if (res) setStatus(res);
      return res;
    } finally {
      setUpdating(false);
    }
  };

  return { status, loading, updating, error, refresh: load, updateControl };
};

export const useAutomationAudit = () => {
  const [auditLogs, setAuditLogs] = useState<EmergencyAuditItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await systemAdminAutomationsApi.getEmergencyAudit();
      setAuditLogs(res);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const filtered = auditLogs.filter((l) => {
    if (!search) return true;
    return (l.reason && l.reason.toLowerCase().includes(search.toLowerCase())) ||
      (l.controlType && l.controlType.toLowerCase().includes(search.toLowerCase())) ||
      (l.updatedBy && l.updatedBy.toLowerCase().includes(search.toLowerCase()));
  });

  return { auditLogs: filtered, loading, search, setSearch, refresh: load };
};

export const useAutomationInvestigations = () => {
  const [investigations, setInvestigations] = useState<AutomationInvestigationItem[]>([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await systemAdminAutomationsApi.getInvestigations();
      setInvestigations(res);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  return { investigations, loading, refresh: load };
};
