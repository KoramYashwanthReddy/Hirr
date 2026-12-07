import React, { useState } from 'react';
import { Clock, MessageSquare, Paperclip, Send, Star, Upload, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import {
  SupportAttachmentItem,
  SupportFeedbackEligibility,
  SupportMessageItem,
  SupportTicketSummary,
  SupportTicketTimeline,
} from '../../types/company-support.types';

export interface SupportTicketDetailModalProps {
  ticket: SupportTicketSummary | null;
  timeline: SupportTicketTimeline | null;
  messages: SupportMessageItem[];
  attachments: SupportAttachmentItem[];
  feedbackEligibility: SupportFeedbackEligibility | null;
  loading: boolean;
  onClose: () => void;
  onPostMessage: (ref: string, content: string) => Promise<void>;
  onUploadAttachment: (ref: string, file: File) => Promise<void>;
  onSubmitFeedback: (ref: string, rating: number, comment?: string) => Promise<void>;
}

export const SupportTicketDetailModal: React.FC<SupportTicketDetailModalProps> = ({
  ticket,
  timeline,
  messages,
  attachments,
  feedbackEligibility,
  loading,
  onClose,
  onPostMessage,
  onUploadAttachment,
  onSubmitFeedback,
}) => {
  const [tab, setTab] = useState<'conversation' | 'timeline' | 'attachments'>('conversation');
  const [reply, setReply] = useState('');
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [feedbackMsg, setFeedbackMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!ticket) return null;

  const handleSendReply = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reply.trim()) return;
    setBusy(true);
    setError(null);
    try {
      await onPostMessage(ticket.publicReference, reply.trim());
      setReply('');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to send reply.');
    } finally {
      setBusy(false);
    }
  };

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    setError(null);
    try {
      await onUploadAttachment(ticket.publicReference, file);
    } catch (err) {
      setError((err as { message?: string })?.message || 'Attachment upload failed.');
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  const handleFeedback = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSubmitFeedback(ticket.publicReference, rating, comment.trim() || undefined);
      setFeedbackMsg('Thank you! Your feedback has been recorded.');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Failed to submit feedback.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-4xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-2 flex-wrap">
              <span className="font-mono text-xs text-[#2563EB]">{ticket.publicReference}</span>
              <span className={companyRoleStyles.badge}>{ticket.status}</span>
              {ticket.priority && <span className={companyRoleStyles.badge}>{ticket.priority}</span>}
            </div>
            <h2 className="font-display text-lg font-semibold tracking-tight mt-1">{ticket.subject}</h2>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} aria-label="Close ticket">
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <div className="px-6 pt-3 border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-6 text-xs font-medium">
          <button type="button" onClick={() => setTab('conversation')} className={`pb-2.5 border-b-2 flex items-center gap-1.5 cursor-pointer ${tab === 'conversation' ? 'border-[#2563EB] text-[#2563EB]' : 'border-transparent text-[#52525B]'}`}>
            <MessageSquare className="w-3.5 h-3.5" /> Conversation ({messages.length})
          </button>
          <button type="button" onClick={() => setTab('timeline')} className={`pb-2.5 border-b-2 flex items-center gap-1.5 cursor-pointer ${tab === 'timeline' ? 'border-[#2563EB] text-[#2563EB]' : 'border-transparent text-[#52525B]'}`}>
            <Clock className="w-3.5 h-3.5" /> Timeline
          </button>
          <button type="button" onClick={() => setTab('attachments')} className={`pb-2.5 border-b-2 flex items-center gap-1.5 cursor-pointer ${tab === 'attachments' ? 'border-[#2563EB] text-[#2563EB]' : 'border-transparent text-[#52525B]'}`}>
            <Paperclip className="w-3.5 h-3.5" /> Attachments ({attachments.length}) & Feedback
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {loading && <CompanyStateBanner variant="loading" title="Loading Ticket Details" />}
          {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}
          {feedbackMsg && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{feedbackMsg}</div>}

          {ticket.hasResolution && ticket.resolutionSummary && (
            <div className="p-4 rounded-xl border border-emerald-200 dark:border-emerald-900 bg-emerald-50/70 dark:bg-emerald-950/20 text-xs">
              <div className="font-semibold text-emerald-800 dark:text-emerald-300 mb-1">Resolution Summary</div>
              <div>{ticket.resolutionSummary}</div>
            </div>
          )}

          {!loading && tab === 'conversation' && (
            <div className="space-y-4">
              {ticket.description && (
                <div className="p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] text-xs">
                  <div className="font-semibold mb-1 text-[#52525B] dark:text-[#A1A1AA]">Initial Request</div>
                  <p className="whitespace-pre-wrap">{ticket.description}</p>
                </div>
              )}
              <div className="space-y-3">
                {messages.map((m) => (
                  <div key={m.id} className={`p-3.5 rounded-xl border text-xs ${m.senderType === 'AGENT' ? 'border-blue-200 bg-blue-50/50 dark:border-blue-900 dark:bg-blue-950/20' : 'border-[#E4E4E7] dark:border-[#27272A]'}`}>
                    <div className="flex items-center justify-between gap-2 mb-1">
                      <span className="font-semibold">{m.senderName || m.senderEmail || 'User'} <span className="text-[#71717A] font-normal">({m.senderType || 'USER'})</span></span>
                      <span className="text-[#71717A] font-mono text-[11px]">{m.createdAt ? new Date(m.createdAt).toLocaleString() : ''}</span>
                    </div>
                    <p className="whitespace-pre-wrap">{m.content}</p>
                  </div>
                ))}
              </div>
              <form onSubmit={handleSendReply} className="space-y-2 pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
                <textarea rows={3} required value={reply} onChange={(e) => setReply(e.target.value)} placeholder="Write a reply to support..." className={companyRoleStyles.input} />
                <div className="flex justify-end">
                  <button type="submit" disabled={busy || !reply.trim()} className={companyRoleStyles.primaryBtn}>
                    <Send className="w-3.5 h-3.5" /> Send Reply
                  </button>
                </div>
              </form>
            </div>
          )}

          {!loading && tab === 'timeline' && (
            <div className="space-y-2">
              {(timeline?.events || []).length === 0 ? (
                <p className="text-xs text-[#71717A]">No timeline events recorded yet.</p>
              ) : (
                timeline!.events.map((ev, idx) => (
                  <div key={ev.id ?? idx} className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs flex justify-between gap-3">
                    <div>
                      <span className="font-semibold">{ev.eventType || 'EVENT'}</span> — {ev.description || 'Updated'}
                      {ev.actorName && <span className="text-[#71717A]"> by {ev.actorName}</span>}
                    </div>
                    <span className="font-mono text-[#71717A] text-[11px]">{ev.createdAt ? new Date(ev.createdAt).toLocaleString() : ''}</span>
                  </div>
                ))
              )}
            </div>
          )}

          {!loading && tab === 'attachments' && (
            <div className="space-y-5">
              <div className={companyRoleStyles.card}>
                <div className="flex items-center justify-between mb-3">
                  <h3 className="font-display text-sm font-semibold">Attachments</h3>
                  <label className={`${companyRoleStyles.secondaryBtn} cursor-pointer`}>
                    <Upload className="w-3.5 h-3.5" /> Upload File
                    <input type="file" onChange={handleFile} className="hidden" />
                  </label>
                </div>
                {attachments.length === 0 ? (
                  <p className="text-xs text-[#71717A]">No files attached to this ticket.</p>
                ) : (
                  <ul className="space-y-2 text-xs">
                    {attachments.map((att) => (
                      <li key={att.id} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
                        <span className="font-medium">{att.fileName}</span>
                        <span className="font-mono text-[#71717A]">{att.fileSize ? `${Math.round(att.fileSize / 1024)} KB` : ''}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              {feedbackEligibility?.eligible && !feedbackEligibility.alreadySubmitted && (
                <form onSubmit={handleFeedback} className={`${companyRoleStyles.card} space-y-3`}>
                  <div className="flex items-center gap-2 text-xs font-semibold">
                    <Star className="w-4 h-4 text-amber-500" /> Rate Support Experience
                  </div>
                  <div className="flex gap-2">
                    {[1, 2, 3, 4, 5].map((n) => (
                      <button key={n} type="button" onClick={() => setRating(n)} className={`px-3 py-1.5 rounded-lg text-xs border cursor-pointer ${rating === n ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'border-[#E4E4E7] dark:border-[#27272A]'}`}>
                        {n} ★
                      </button>
                    ))}
                  </div>
                  <textarea rows={2} value={comment} onChange={(e) => setComment(e.target.value)} placeholder="Optional feedback..." className={companyRoleStyles.input} />
                  <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Submit Feedback</button>
                </form>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
