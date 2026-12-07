import React, { useEffect, useState } from 'react';
import { supportAgentApi } from '../api/support-agent.api';
import {
  AgentInternalNote,
  AgentTicketMessage,
  SavedReplyItem,
  SupportAgentTicket,
  TicketAttachmentItem,
} from '../types/support-agent.types';
import { SupportStatusBadge } from '../../common';

interface DrawerProps {
  ticket: SupportAgentTicket | null;
  onClose: () => void;
  onUpdated: () => void;
}

type DrawerTab = 'conversation' | 'notes' | 'attachments' | 'reroute';

export const AgentTicketDrawer: React.FC<DrawerProps> = ({ ticket, onClose, onUpdated }) => {
  const [tab, setTab] = useState<DrawerTab>('conversation');
  const [transitions, setTransitions] = useState<string[]>([]);
  const [messages, setMessages] = useState<AgentTicketMessage[]>([]);
  const [notes, setNotes] = useState<AgentInternalNote[]>([]);
  const [attachments, setAttachments] = useState<TicketAttachmentItem[]>([]);
  const [savedReplies, setSavedReplies] = useState<SavedReplyItem[]>([]);
  const [replyText, setReplyText] = useState('');
  const [noteText, setNoteText] = useState('');
  const [rerouteQueue, setRerouteQueue] = useState('TECHNICAL_SUPPORT');
  const [rerouteReason, setRerouteReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!ticket) return;
    const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);
    Promise.all([
      supportAgentApi.getTransitions(ref),
      supportAgentApi.getMessages(ref),
      supportAgentApi.getInternalNotes(ref),
      supportAgentApi.getAttachments(ref),
      supportAgentApi.getSavedReplies(),
    ]).then(([tr, msg, nt, att, sr]) => {
      if (tr.ok && Array.isArray(tr.data)) setTransitions(tr.data);
      if (msg.ok) setMessages(msg.data || []);
      if (nt.ok && Array.isArray(nt.data)) setNotes(nt.data);
      if (att.ok && Array.isArray(att.data)) setAttachments(att.data);
      if (sr.ok && Array.isArray(sr.data)) setSavedReplies(sr.data);
    });
  }, [ticket]);

  if (!ticket) return null;
  const ref = ticket.referenceCode || ticket.ticketNumber || String(ticket.id);

  const handleTransition = async (target: string) => {
    setSubmitting(true);
    const res = await supportAgentApi.transitionStatus(ref, target);
    setSubmitting(false);
    if (res.ok) onUpdated();
  };

  const handleSendReply = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!replyText.trim()) return;
    setSubmitting(true);
    const res = await supportAgentApi.postMessage(ref, replyText);
    setSubmitting(false);
    if (res.ok) {
      setReplyText('');
      const refreshed = await supportAgentApi.getMessages(ref);
      if (refreshed.ok) setMessages(refreshed.data || []);
    }
  };

  const handlePostNote = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!noteText.trim()) return;
    setSubmitting(true);
    const res = await supportAgentApi.postInternalNote(ref, noteText);
    setSubmitting(false);
    if (res.ok) {
      setNoteText('');
      const refreshed = await supportAgentApi.getInternalNotes(ref);
      if (refreshed.ok && Array.isArray(refreshed.data)) setNotes(refreshed.data);
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Ticket Detail Drawer">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '1px solid #334155', paddingBottom: 12, marginBottom: 14 }}>
          <div>
            <span className="ref-code">{ref}</span>
            <h2 style={{ margin: '6px 0 4px 0', fontSize: 18, color: '#f8fafc' }}>{ticket.subject}</h2>
            <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
              <SupportStatusBadge value={ticket.status} />
              <SupportStatusBadge value={ticket.priority || 'NORMAL'} />
            </div>
          </div>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 14 }}>
          {transitions.map((st) => (
            <button key={st} type="button" className="ticket-btn ticket-btn-secondary" disabled={submitting} onClick={() => void handleTransition(st)}>
              Move to {st.replace(/_/g, ' ')}
            </button>
          ))}
        </div>

        <div className="ticket-tabs">
          {(['conversation', 'notes', 'attachments', 'reroute'] as DrawerTab[]).map((t) => (
            <button key={t} type="button" className={`ticket-tab-btn${tab === t ? ' active' : ''}`} onClick={() => setTab(t)}>
              {t.charAt(0).toUpperCase() + t.slice(1)}
            </button>
          ))}
        </div>

        {tab === 'conversation' && (
          <div>
            <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, maxHeight: 260, overflowY: 'auto', marginBottom: 12 }}>
              {messages.length === 0 ? <span style={{ color: '#64748b', fontSize: 12 }}>No messages yet.</span> : messages.map((m, i) => (
                <div key={String(m.id ?? i)} style={{ marginBottom: 8, fontSize: 12 }}>
                  <strong style={{ color: '#38bdf8' }}>{m.senderName || m.senderRole || 'User'}: </strong>{m.content}
                </div>
              ))}
            </div>
            {savedReplies.length > 0 && (
              <select className="ticket-select" style={{ width: '100%', marginBottom: 8 }} onChange={(e) => e.target.value && setReplyText(e.target.value)} defaultValue="">
                <option value="">Insert Saved Reply...</option>
                {savedReplies.map((sr) => <option key={String(sr.id)} value={sr.content}>{sr.title}</option>)}
              </select>
            )}
            <form onSubmit={(e) => void handleSendReply(e)}>
              <textarea className="ticket-textarea" rows={3} style={{ width: '100%', marginBottom: 8 }} value={replyText} onChange={(e) => setReplyText(e.target.value)} placeholder="Write customer reply..." />
              <button type="submit" className="ticket-btn ticket-btn-primary" disabled={submitting}>Send Customer Reply</button>
            </form>
          </div>
        )}

        {tab === 'notes' && (
          <div>
            <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, maxHeight: 240, overflowY: 'auto', marginBottom: 12 }}>
              {notes.length === 0 ? <span style={{ color: '#64748b', fontSize: 12 }}>No internal notes.</span> : notes.map((n, i) => (
                <div key={String(n.id ?? i)} style={{ marginBottom: 8, fontSize: 12 }}>
                  <strong style={{ color: '#fbbf24' }}>{n.authorName || 'Staff'}: </strong>{n.content}
                </div>
              ))}
            </div>
            <form onSubmit={(e) => void handlePostNote(e)}>
              <textarea className="ticket-textarea" rows={2} style={{ width: '100%', marginBottom: 8 }} value={noteText} onChange={(e) => setNoteText(e.target.value)} placeholder="Add internal staff note..." />
              <button type="submit" className="ticket-btn ticket-btn-primary" disabled={submitting}>Save Internal Note</button>
            </form>
          </div>
        )}

        {tab === 'attachments' && (
          <div style={{ background: '#1e293b', padding: 12, borderRadius: 6 }}>
            {attachments.length === 0 ? <span style={{ color: '#64748b', fontSize: 12 }}>No attachments uploaded.</span> : attachments.map((a) => (
              <div key={String(a.id)} style={{ padding: '6px 0', borderBottom: '1px solid #334155', fontSize: 12, display: 'flex', justifyContent: 'space-between' }}>
                <span>{a.fileName}</span><SupportStatusBadge value={a.scanStatus || 'CLEAN'} />
              </div>
            ))}
          </div>
        )}

        {tab === 'reroute' && (
          <form onSubmit={async (e) => {
            e.preventDefault();
            await supportAgentApi.rerouteTicket(ref, rerouteQueue, rerouteReason);
            onUpdated();
            onClose();
          }} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            <select className="ticket-select" value={rerouteQueue} onChange={(e) => setRerouteQueue(e.target.value)}>
              <option value="TECHNICAL_SUPPORT">Technical Support</option>
              <option value="BILLING_SUPPORT">Billing Support</option>
              <option value="TRUST_SAFETY">Trust &amp; Safety</option>
              <option value="ESCALATION_DESK">Escalation Desk</option>
            </select>
            <textarea className="ticket-textarea" rows={2} value={rerouteReason} onChange={(e) => setRerouteReason(e.target.value)} placeholder="Escalation or rerouting reason..." required />
            <button type="submit" className="ticket-btn ticket-btn-primary">Escalate &amp; Reroute Ticket</button>
          </form>
        )}
      </div>
    </div>
  );
};
