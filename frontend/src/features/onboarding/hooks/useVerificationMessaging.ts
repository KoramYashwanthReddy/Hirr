import { useState, useEffect, useCallback } from 'react';
import { verificationWorkspaceApi } from '../api/verification.api';
import { VerificationConversation, VerificationMessage } from '../types/onboarding.types';

export function useVerificationMessaging(companyId: string | number | null) {
  const [conversations, setConversations] = useState<VerificationConversation[]>([]);
  const [selectedThreadId, setSelectedThreadId] = useState<string | number | null>(null);
  const [messages, setMessages] = useState<VerificationMessage[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const fetchConversations = useCallback(async () => {
    if (!companyId) return;
    const res = await verificationWorkspaceApi.getConversations(companyId);
    if (res.success && res.data) {
      setConversations(res.data);
      if (res.data.length > 0 && !selectedThreadId) {
        setSelectedThreadId(res.data[0].id);
      }
    }
  }, [companyId, selectedThreadId]);

  useEffect(() => {
    fetchConversations();
  }, [fetchConversations]);

  const fetchMessages = useCallback(async (threadId: string | number) => {
    if (!companyId) return;
    setIsLoading(true);
    const res = await verificationWorkspaceApi.getMessages(companyId, threadId);
    if (res.success && res.data) setMessages(res.data);
    setIsLoading(false);
  }, [companyId]);

  useEffect(() => {
    if (selectedThreadId) fetchMessages(selectedThreadId);
  }, [selectedThreadId, fetchMessages]);

  const handleSendMessage = async (content: string, messageType = 'MESSAGE', attachmentId?: string) => {
    if (!companyId || !selectedThreadId || isSending) return;
    setIsSending(true);
    setFeedback(null);
    const res = await verificationWorkspaceApi.sendMessage(companyId, selectedThreadId, {
      content,
      messageType,
      attachmentDocumentId: attachmentId,
    });
    if (res.success) {
      await fetchMessages(selectedThreadId);
      await fetchConversations();
    } else {
      setFeedback(res.message || 'Failed to send message.');
    }
    setIsSending(false);
  };

  const handleCreateThread = async (topic: string, initialMessage: string, stageType?: string) => {
    if (!companyId) return;
    const res = await verificationWorkspaceApi.createConversation(companyId, { topic, initialMessage, stageType });
    if (res.success && res.data) {
      await fetchConversations();
      setSelectedThreadId(res.data.id);
    }
    return res;
  };

  return {
    conversations,
    selectedThreadId,
    setSelectedThreadId,
    messages,
    isLoading,
    isSending,
    feedback,
    handleSendMessage,
    handleCreateThread,
    refreshConversations: fetchConversations,
  };
}
