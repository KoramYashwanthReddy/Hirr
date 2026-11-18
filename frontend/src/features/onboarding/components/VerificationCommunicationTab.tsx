import React, { useState } from 'react';
import { MessageSquare, Send, Plus, Loader2, User, Shield } from 'lucide-react';
import { useVerificationMessaging } from '../hooks/useVerificationMessaging';
import { VerificationDocument, VerificationTabKey } from '../types/onboarding.types';
import { VerificationContextGuide } from './VerificationContextGuide';

interface CommTabProps {
  companyId: string | number | null;
  evidence: VerificationDocument[];
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
}

export const VerificationCommunicationTab: React.FC<CommTabProps> = ({
  companyId,
  evidence,
  onNavigateTab,
  onOpenGuideModal,
}) => {
  const {
    conversations,
    selectedThreadId,
    setSelectedThreadId,
    messages,
    isLoading,
    isSending,
    handleSendMessage,
    handleCreateThread,
  } = useVerificationMessaging(companyId);

  const [newMsg, setNewMsg] = useState('');
  const [msgType, setMsgType] = useState('MESSAGE');
  const [attachmentId, setAttachmentId] = useState('');
  const [showNewModal, setShowNewModal] = useState(false);
  const [modalTopic, setModalTopic] = useState('');
  const [modalInitialMsg, setModalInitialMsg] = useState('');

  const activeThread = conversations.find((c) => c.id === selectedThreadId);

  const onSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newMsg.trim()) return;
    await handleSendMessage(newMsg, msgType, attachmentId || undefined);
    setNewMsg('');
  };

  const onCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!modalTopic.trim() || !modalInitialMsg.trim()) return;
    await handleCreateThread(modalTopic, modalInitialMsg);
    setShowNewModal(false);
    setModalTopic('');
    setModalInitialMsg('');
  };

  return (
    <div className="space-y-6">
      <VerificationContextGuide
        pageTitle="Compliance Communication Channel"
        purpose="Direct, encrypted communication channel with assigned HirrApp compliance officers and Super Admins."
        actionRequired="Start a new conversation thread or reply to ongoing inquiries regarding your workspace verification and document audits."
        tip="Messages are encrypted in flight and permanently timestamped to your organization's compliance audit log."
        onOpenFullGuide={onOpenGuideModal || (onNavigateTab ? () => onNavigateTab('guide') : undefined)}
      />

      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-4">
        <div>
          <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Direct Reviewer Channel</span>
          <h3 className="text-lg font-bold text-zinc-900 font-display flex items-center gap-2">
            <MessageSquare size={18} className="text-blue-600" />
            <span>Compliance Communication Center</span>
          </h3>
          <p className="text-xs text-zinc-500">Secure case messaging directly with assigned Hirr compliance officers.</p>
        </div>
        <button
          type="button"
          onClick={() => setShowNewModal(true)}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold text-white bg-zinc-900 hover:bg-zinc-800 transition-all cursor-pointer"
        >
          <Plus size={14} />
          <span>New Conversation</span>
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4 min-h-[420px]">
        {/* Inbox */}
        <div className="border border-zinc-200 rounded-xl overflow-hidden flex flex-col bg-zinc-50/50">
          <div className="p-3 bg-white border-b border-zinc-200 text-xs font-bold text-zinc-800">
            Conversations ({conversations.length})
          </div>
          <div className="flex-1 overflow-y-auto divide-y divide-zinc-100 p-1">
            {conversations.length === 0 ? (
              <div className="p-6 text-center text-xs text-zinc-400">No conversations open.</div>
            ) : (
              conversations.map((conv) => (
                <button
                  key={conv.id}
                  type="button"
                  onClick={() => setSelectedThreadId(conv.id)}
                  className={`w-full text-left p-3 rounded-lg text-xs transition-colors cursor-pointer ${
                    selectedThreadId === conv.id ? 'bg-blue-50/80 font-semibold text-blue-900' : 'hover:bg-zinc-100 text-zinc-700'
                  }`}
                >
                  <p className="font-bold truncate">{conv.topic}</p>
                  <p className="text-[11px] text-zinc-400 truncate mt-0.5">{conv.lastMessageSnippet || 'No messages'}</p>
                </button>
              ))
            )}
          </div>
        </div>

        {/* Message View */}
        <div className="md:col-span-2 border border-zinc-200 rounded-xl flex flex-col overflow-hidden bg-white">
          <div className="p-3 border-b border-zinc-100 text-xs font-bold text-zinc-800 bg-zinc-50/60">
            {activeThread ? activeThread.topic : 'Select or start a conversation'}
          </div>

          <div className="flex-1 p-4 overflow-y-auto space-y-3 min-h-[260px] max-h-[360px]">
            {isLoading ? (
              <div className="flex items-center justify-center h-full text-xs text-zinc-400 gap-2">
                <Loader2 size={16} className="animate-spin text-blue-600" />
                <span>Loading messages...</span>
              </div>
            ) : messages.length === 0 ? (
              <div className="text-center py-12 text-xs text-zinc-400">
                {activeThread ? 'No messages in this conversation yet.' : 'Choose a conversation on the left.'}
              </div>
            ) : (
              messages.map((m) => {
                const isCompliance = m.senderRole?.includes('ADMIN') || m.senderRole?.includes('REVIEWER');
                return (
                  <div key={m.id} className={`flex gap-2.5 text-xs ${isCompliance ? 'justify-start' : 'justify-end'}`}>
                    <div className={`p-3 rounded-xl max-w-sm space-y-1 ${isCompliance ? 'bg-zinc-100 text-zinc-800' : 'bg-blue-600 text-white'}`}>
                      <div className="flex items-center gap-1.5 text-[10px] opacity-75 font-semibold">
                        {isCompliance ? <Shield size={11} /> : <User size={11} />}
                        <span>{m.senderName || (isCompliance ? 'Compliance Reviewer' : 'You')}</span>
                      </div>
                      <p className="leading-relaxed">{m.content}</p>
                      {m.attachmentName && <p className="text-[10px] underline pt-0.5 opacity-90">Attached: {m.attachmentName}</p>}
                    </div>
                  </div>
                );
              })
            )}
          </div>

          {activeThread && (
            <form onSubmit={onSend} className="p-3 border-t border-zinc-200 bg-zinc-50 space-y-2">
              <textarea
                value={newMsg}
                onChange={(e) => setNewMsg(e.target.value)}
                placeholder="Type your message, response, or clarification..."
                rows={2}
                className="w-full text-xs p-2.5 rounded-lg border border-zinc-200 bg-white focus:outline-none focus:ring-1 focus:ring-blue-500"
              />
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <select value={msgType} onChange={(e) => setMsgType(e.target.value)} className="text-[11px] p-1.5 rounded border border-zinc-200 bg-white text-zinc-800">
                    <option value="MESSAGE">General Message</option>
                    <option value="COMPANY_RESPONSE">Correction Response</option>
                    <option value="CLARIFICATION_REQUEST">Clarification</option>
                  </select>
                  <select value={attachmentId} onChange={(e) => setAttachmentId(e.target.value)} className="text-[11px] p-1.5 rounded border border-zinc-200 bg-white text-zinc-800">
                    <option value="">Attach Document (optional)</option>
                    {evidence.map((d) => (
                      <option key={d.id} value={d.id}>{d.fileName || d.documentType}</option>
                    ))}
                  </select>
                </div>
                <button
                  type="submit"
                  disabled={isSending || !newMsg.trim()}
                  className="inline-flex items-center gap-1.5 px-4 py-1.5 rounded-lg text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 disabled:opacity-50 cursor-pointer"
                >
                  <Send size={12} />
                  <span>Send</span>
                </button>
              </div>
            </form>
          )}
        </div>
      </div>

      {/* New Thread Dialog */}
      {showNewModal && (
        <div className="fixed inset-0 z-50 bg-zinc-950/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <h3 className="text-base font-bold text-zinc-900 font-display">Start Verification Conversation</h3>
            <form onSubmit={onCreate} className="space-y-3 text-xs">
              <div>
                <label className="block font-semibold text-zinc-700 mb-1">Subject / Topic *</label>
                <input
                  value={modalTopic}
                  onChange={(e) => setModalTopic(e.target.value)}
                  placeholder="e.g. Clarification regarding entity registration number"
                  required
                  className="w-full p-2.5 rounded-lg border border-zinc-200"
                />
              </div>
              <div>
                <label className="block font-semibold text-zinc-700 mb-1">Initial Message *</label>
                <textarea
                  value={modalInitialMsg}
                  onChange={(e) => setModalInitialMsg(e.target.value)}
                  placeholder="Describe your question or message for compliance officers..."
                  rows={4}
                  required
                  className="w-full p-2.5 rounded-lg border border-zinc-200"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowNewModal(false)} className="px-3 py-1.5 text-xs text-zinc-500 hover:text-zinc-800 cursor-pointer">
                  Cancel
                </button>
                <button type="submit" className="px-4 py-1.5 rounded-lg text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 cursor-pointer">
                  Create Thread
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  </div>
  );
};
