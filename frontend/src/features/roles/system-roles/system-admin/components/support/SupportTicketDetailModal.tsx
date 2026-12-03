import React, { useState, useEffect } from 'react';
import { Send, Lock, BookOpen, Sparkles } from 'lucide-react';
import {
  SupportTicket,
  TicketMessage,
  SupportAgent,
  KnowledgeMacro,
  TicketStatus,
} from '../../types/system-admin-support.types';
import { systemAdminSupportApi } from '../../api/system-admin-support.api';
import { SupportTicketDetailHeader } from './SupportTicketDetailHeader';
import { SupportTicketMetadataPanel } from './SupportTicketMetadataPanel';

export interface SupportTicketDetailModalProps {
  ticket: SupportTicket | null;
  agents: SupportAgent[];
  macros: KnowledgeMacro[];
  onClose: () => void;
  onUpdateStatus: (id: string, status: TicketStatus) => void;
  onAssignTicket: (id: string, agentName: string, team: string) => void;
}

export const SupportTicketDetailModal: React.FC<SupportTicketDetailModalProps> = ({
  ticket,
  agents,
  macros,
  onClose,
  onUpdateStatus,
  onAssignTicket,
}) => {
  const [messages, setMessages] = useState<TicketMessage[]>([]);
  const [activeMessageTab, setActiveMessageTab] = useState<'PUBLIC_REPLY' | 'INTERNAL_NOTE'>('PUBLIC_REPLY');
  const [replyText, setReplyText] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [showMacros, setShowMacros] = useState(false);

  useEffect(() => {
    if (ticket) {
      void systemAdminSupportApi.getTicketMessages(ticket.referenceNumber).then(setMessages);
    }
  }, [ticket]);

  if (!ticket) return null;

  const handleSendReply = async () => {
    if (!replyText.trim()) return;
    setIsSubmitting(true);
    try {
      const isNote = activeMessageTab === 'INTERNAL_NOTE';
      const msg = await systemAdminSupportApi.addTicketMessage(ticket.id, replyText, isNote);
      setMessages((prev) => [...prev, msg]);
      setReplyText('');
    } catch {
      // error handled
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleApplyMacro = (m: KnowledgeMacro) => {
    const populated = m.content
      .replace(/{{customerName}}/g, ticket.customerName)
      .replace(/{{agentName}}/g, ticket.assignedAgent || 'System Administrator')
      .replace(/{{serviceName}}/g, ticket.category)
      .replace(/{{incidentSeverity}}/g, ticket.priority);
    setReplyText(populated);
    setShowMacros(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-150">
      <div className="bg-white rounded-3xl border border-slate-200 shadow-2xl w-full max-w-4xl max-h-[92vh] flex flex-col overflow-hidden animate-in zoom-in-95 duration-200">
        <SupportTicketDetailHeader ticket={ticket} onClose={onClose} />

        {/* Modal Body: Two column split */}
        <div className="flex-1 overflow-y-auto grid grid-cols-1 md:grid-cols-3 divide-y md:divide-y-0 md:divide-x divide-slate-200">
          {/* Main Conversation Thread & Response Studio */}
          <div className="md:col-span-2 p-6 flex flex-col justify-between space-y-6">
            {/* Conversation Messages */}
            <div className="space-y-4">
              <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200 text-xs text-slate-700">
                <div className="flex items-center justify-between font-semibold text-slate-800 mb-1">
                  <span>Initial Customer Description</span>
                  <span className="text-[11px] font-mono text-slate-400">
                    {new Date(ticket.createdAt).toLocaleTimeString()}
                  </span>
                </div>
                <p className="leading-relaxed">{ticket.description}</p>
              </div>

              {messages.map((m) => (
                <div
                  key={m.id}
                  className={`p-3.5 rounded-2xl border text-xs ${
                    m.isInternalNote
                      ? 'bg-amber-50/70 border-amber-200/80 text-amber-950'
                      : m.senderRole === 'AI_COPILOT'
                      ? 'bg-indigo-50/60 border-indigo-200 text-indigo-950'
                      : m.senderRole === 'CUSTOMER'
                      ? 'bg-slate-50 border-slate-200 text-slate-800'
                      : 'bg-blue-50/60 border-blue-200 text-blue-950'
                  }`}
                >
                  <div className="flex items-center justify-between mb-1.5 font-semibold">
                    <div className="flex items-center gap-1.5">
                      {m.isInternalNote && <Lock className="w-3.5 h-3.5 text-amber-600" />}
                      {m.senderRole === 'AI_COPILOT' && <Sparkles className="w-3.5 h-3.5 text-indigo-600" />}
                      <span>{m.senderName}</span>
                      <span className="text-[10px] uppercase font-mono px-1.5 py-0.2 rounded bg-white/70 border border-black/5">
                        {m.isInternalNote ? 'INTERNAL NOTE' : m.senderRole}
                      </span>
                    </div>
                    <span className="text-[10px] font-mono text-slate-400">
                      {new Date(m.timestamp).toLocaleTimeString()}
                    </span>
                  </div>
                  <p className="whitespace-pre-wrap leading-relaxed">{m.content}</p>
                </div>
              ))}
            </div>

            {/* Response Composer */}
            <div className="pt-4 border-t border-slate-200 space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-1 bg-slate-100 p-1 rounded-xl">
                  <button
                    type="button"
                    onClick={() => setActiveMessageTab('PUBLIC_REPLY')}
                    className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                      activeMessageTab === 'PUBLIC_REPLY'
                        ? 'bg-white text-blue-700 shadow-xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Public Reply
                  </button>
                  <button
                    type="button"
                    onClick={() => setActiveMessageTab('INTERNAL_NOTE')}
                    className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all flex items-center gap-1 ${
                      activeMessageTab === 'INTERNAL_NOTE'
                        ? 'bg-amber-100 text-amber-900 shadow-xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    <Lock className="w-3 h-3 text-amber-600" />
                    <span>Internal Note</span>
                  </button>
                </div>

                <button
                  type="button"
                  onClick={() => setShowMacros((prev) => !prev)}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition-colors"
                >
                  <BookOpen className="w-3.5 h-3.5 text-blue-600" />
                  <span>Insert Macro</span>
                </button>
              </div>

              {showMacros && (
                <div className="p-3 bg-slate-50 rounded-2xl border border-slate-200 space-y-2">
                  <div className="text-[11px] font-bold text-slate-500 uppercase">
                    Available Enterprise Canned Macros
                  </div>
                  <div className="space-y-1.5">
                    {macros.map((m) => (
                      <button
                        key={m.id}
                        type="button"
                        onClick={() => handleApplyMacro(m)}
                        className="w-full text-left p-2 rounded-xl bg-white hover:bg-blue-50 border border-slate-200 text-xs transition-colors flex items-center justify-between"
                      >
                        <span className="font-semibold text-slate-800">{m.title}</span>
                        <span className="font-mono text-[10px] text-blue-600 bg-blue-50 px-1.5 py-0.5 rounded">
                          {m.shortcut}
                        </span>
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="relative">
                <textarea
                  rows={3}
                  value={replyText}
                  onChange={(e) => setReplyText(e.target.value)}
                  placeholder={
                    activeMessageTab === 'INTERNAL_NOTE'
                      ? 'Add an internal note visible only to engineering and support specialists...'
                      : 'Type response to customer contact...'
                  }
                  className={`w-full p-3 rounded-2xl text-xs border focus:outline-hidden focus:ring-2 transition-all ${
                    activeMessageTab === 'INTERNAL_NOTE'
                      ? 'bg-amber-50/30 border-amber-200 focus:ring-amber-500/20 focus:border-amber-500 text-amber-950'
                      : 'bg-slate-50 border-slate-200 focus:ring-blue-500/20 focus:border-blue-500 text-slate-900'
                  }`}
                />
              </div>

              <div className="flex items-center justify-between">
                <span className="text-[11px] text-slate-400">
                  {activeMessageTab === 'INTERNAL_NOTE'
                    ? 'Private audit-logged note'
                    : 'Customer notification will be dispatched via email'}
                </span>
                <button
                  type="button"
                  onClick={handleSendReply}
                  disabled={isSubmitting || !replyText.trim()}
                  className={`inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold transition-all shadow-xs ${
                    activeMessageTab === 'INTERNAL_NOTE'
                      ? 'bg-amber-600 hover:bg-amber-700 text-white'
                      : 'bg-blue-600 hover:bg-blue-700 text-white'
                  }`}
                >
                  <Send className="w-3.5 h-3.5" />
                  <span>{activeMessageTab === 'INTERNAL_NOTE' ? 'Post Internal Note' : 'Dispatch Reply'}</span>
                </button>
              </div>
            </div>
          </div>

          <SupportTicketMetadataPanel
            ticket={ticket}
            agents={agents}
            onUpdateStatus={onUpdateStatus}
            onAssignTicket={onAssignTicket}
          />
        </div>
      </div>
    </div>
  );
};




