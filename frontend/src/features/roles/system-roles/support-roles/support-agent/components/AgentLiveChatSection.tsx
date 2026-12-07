import React, { useEffect, useState } from 'react';
import { supportAgentChatApi } from '../api/support-agent-chat.api';
import { LiveChatMessage, LiveChatSession } from '../types/support-agent.types';

interface LiveChatSectionProps {
  chatQueue: LiveChatSession[];
  activeChats: LiveChatSession[];
  onRefresh: () => void;
}

export const AgentLiveChatSection: React.FC<LiveChatSectionProps> = ({
  chatQueue,
  activeChats,
  onRefresh,
}) => {
  const [selected, setSelected] = useState<LiveChatSession | null>(null);
  const [messages, setMessages] = useState<LiveChatMessage[]>([]);
  const [reply, setReply] = useState('');
  const [banner, setBanner] = useState<string | null>(null);

  useEffect(() => {
    if (!selected) return;
    const id = selected.sessionId || selected.id;
    supportAgentChatApi.getMessages(id).then((res) => {
      if (res.ok) setMessages(res.data || []);
    });
  }, [selected]);

  const handleAccept = async (session: LiveChatSession) => {
    const id = session.sessionId || session.id;
    const res = await supportAgentChatApi.acceptChat(id);
    if (res.ok) {
      onRefresh();
      setSelected(res.data || session);
    }
  };

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selected || !reply.trim()) return;
    const id = selected.sessionId || selected.id;
    const res = await supportAgentChatApi.sendMessage(id, reply);
    if (res.ok) {
      setReply('');
      const refreshed = await supportAgentChatApi.getMessages(id);
      if (refreshed.ok) setMessages(refreshed.data || []);
    }
  };

  return (
    <section className="ticket-card" aria-label="Live Chat Real-Time Queues">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <h3 style={{ margin: 0, fontSize: 15, color: '#f8fafc' }}>Live Chat Real-Time Queues</h3>
          <span className="ticket-badge-pill" style={{ background: 'rgba(16, 185, 129, 0.2)', color: '#34d399' }}>
            {activeChats.length} Active
          </span>
        </div>
        <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onRefresh}>Refresh Queues</button>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: 16 }}>
        <div style={{ background: '#0f172a', padding: 12, borderRadius: 8, border: '1px solid #334155' }}>
          <h4 style={{ margin: '0 0 8px 0', fontSize: 12, color: '#fbbf24' }}>Incoming Unassigned Queue ({chatQueue.length})</h4>
          {chatQueue.length === 0 ? <div style={{ color: '#64748b', fontSize: 12 }}>No incoming chats waiting.</div> : chatQueue.map((c) => (
            <div key={String(c.id)} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 0', borderBottom: '1px solid #1e293b', fontSize: 12 }}>
              <span>{c.topic || c.customerName || `Chat #${c.id}`}</span>
              <button type="button" className="ticket-btn ticket-btn-primary" onClick={() => void handleAccept(c)}>Accept</button>
            </div>
          ))}
        </div>

        <div style={{ background: '#0f172a', padding: 12, borderRadius: 8, border: '1px solid #334155' }}>
          <h4 style={{ margin: '0 0 8px 0', fontSize: 12, color: '#34d399' }}>My Active Chats ({activeChats.length})</h4>
          {activeChats.length === 0 ? <div style={{ color: '#64748b', fontSize: 12 }}>No active chats.</div> : activeChats.map((c) => (
            <div key={String(c.id)} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 0', borderBottom: '1px solid #1e293b', fontSize: 12 }}>
              <span>{c.topic || c.customerName || `Chat #${c.id}`}</span>
              <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setSelected(c)}>Open</button>
            </div>
          ))}
        </div>
      </div>

      {selected && (
        <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Live Chat Session">
          <div className="ticket-drawer">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '1px solid #334155', paddingBottom: 10, marginBottom: 12 }}>
              <h3 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{selected.topic || `Chat #${selected.id}`}</h3>
              <div style={{ display: 'flex', gap: 8 }}>
                <button type="button" className="ticket-btn ticket-btn-secondary" onClick={async () => {
                  const res = await supportAgentChatApi.convertToTicket(selected.sessionId || selected.id);
                  if (res.ok) setBanner('Chat converted to support ticket.');
                }}>Convert to Ticket</button>
                <button type="button" className="ticket-btn ticket-btn-danger" onClick={async () => {
                  await supportAgentChatApi.endChat(selected.sessionId || selected.id);
                  setSelected(null);
                  onRefresh();
                }}>End Chat</button>
                <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setSelected(null)}>&times;</button>
              </div>
            </div>
            {banner && <div style={{ padding: 8, background: 'rgba(16,185,129,0.15)', color: '#34d399', borderRadius: 6, marginBottom: 10, fontSize: 12 }}>{banner}</div>}
            <div style={{ background: '#1e293b', padding: 12, borderRadius: 6, maxHeight: 300, overflowY: 'auto', marginBottom: 12 }}>
              {messages.length === 0 ? <span style={{ color: '#64748b', fontSize: 12 }}>No messages yet.</span> : messages.map((m, i) => (
                <div key={String(m.id ?? i)} style={{ marginBottom: 8, fontSize: 12 }}>
                  <strong style={{ color: '#38bdf8' }}>{m.senderName || m.senderType || 'Participant'}: </strong>{m.content}
                </div>
              ))}
            </div>
            <form onSubmit={(e) => void handleSend(e)} style={{ display: 'flex', gap: 8 }}>
              <input type="text" className="ticket-input" style={{ flex: 1 }} value={reply} onChange={(e) => setReply(e.target.value)} placeholder="Type live chat reply..." />
              <button type="submit" className="ticket-btn ticket-btn-primary">Send</button>
            </form>
          </div>
        </div>
      )}
    </section>
  );
};
