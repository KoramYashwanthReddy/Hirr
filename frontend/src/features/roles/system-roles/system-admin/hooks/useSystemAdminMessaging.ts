import { useState, useEffect, useCallback } from 'react';
import { MessagingDlqItem } from '../types/system-admin-billing.types';
import { systemAdminMessagingApi } from '../api/system-admin-messaging.api';

export const useSystemAdminMessaging = () => {
  const [messages, setMessages] = useState<MessagingDlqItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadDlq = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminMessagingApi.getDlqMessages();
      setMessages(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load DLQ messages');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDlq();
  }, [loadDlq]);

  const retryMessage = async (id: string) => {
    const ok = await systemAdminMessagingApi.retryDlqMessage(id);
    if (ok) {
      setActionSuccess(`Message ${id} scheduled for redelivery.`);
      await loadDlq();
    } else {
      setError(`Failed to redeliver message ${id}.`);
    }
  };

  return {
    messages,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    refresh: loadDlq,
    retryMessage,
  };
};
