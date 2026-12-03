import {
  SupportTicket,
  SupportKpis,
  SlaPolicy,
  TriageRule,
  MajorIncident,
  SupportAgent,
  KnowledgeMacro,
  SupportAuditRecord,
  TicketMessage,
} from '../types/system-admin-support.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { mapBackendTicket } from './system-admin-support.mappers';

export const systemAdminSupportApiPart2 = {
  async getTicketMessages(ticketRef: string): Promise<TicketMessage[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const [convRes, notesRes] = await Promise.all([
        adminFetch(`/api/v1/support/tickets/${ticketRef}/conversation`, h),
        adminFetch(`/api/v1/support/tickets/${ticketRef}/internal-notes`, h),
      ]);

      const convJson = await convRes?.json().catch(() => null);
      const notesJson = await notesRes?.json().catch(() => null);

      const convList = convJson?.data || convJson || [];
      const notesList = notesJson?.data || notesJson || [];

      const messages: TicketMessage[] = [];

      if (Array.isArray(convList)) {
        convList.forEach((m: Record<string, any>, idx: number) => {
          messages.push({
            id: String(m.id || `msg-${idx}`),
            senderName: String(m.senderName || m.authorName || 'Support Agent'),
            senderRole: (m.senderRole || (m.isCustomer ? 'CUSTOMER' : 'AGENT')) as TicketMessage['senderRole'],
            content: String(m.content || m.body || m.message || ''),
            timestamp: String(m.createdAt || m.timestamp || new Date().toISOString()),
            isInternalNote: false,
          });
        });
      }

      if (Array.isArray(notesList)) {
        notesList.forEach((n: Record<string, any>, idx: number) => {
          messages.push({
            id: String(n.id || `note-${idx}`),
            senderName: String(n.authorName || n.createdBy || 'Staff Specialist'),
            senderRole: 'AGENT',
            content: String(n.note || n.content || ''),
            timestamp: String(n.createdAt || n.timestamp || new Date().toISOString()),
            isInternalNote: true,
          });
        });
      }

      messages.sort((a, b) => new Date(a.timestamp).getTime() - new Date(b.timestamp).getTime());
      return messages;
    } catch {
      return [];
    }
  },

  async createTicket(data: Partial<SupportTicket>): Promise<SupportTicket> {
    const h = await ensureAdminAuthHeaders();
    const payload = {
      subject: data.subject,
      description: data.description || data.subject,
      priority: data.priority || 'P3_MEDIUM',
      category: data.category || 'GENERAL_INQUIRY',
      channel: data.channel || 'PORTAL',
      tags: data.tags || [],
    };

    const res = await adminFetch('/api/v1/support/tickets', h, {
      method: 'POST',
      body: JSON.stringify(payload),
    });

    const json = await res?.json().catch(() => null);
    const created = json?.data || json;
    if (created && (created.id || created.publicReference)) {
      return mapBackendTicket(created);
    }

    return mapBackendTicket({
      id: Date.now(),
      publicReference: `HYRR-SUP-${Math.floor(1000 + Math.random() * 9000)}`,
      subject: data.subject,
      requesterEmail: data.customerEmail,
      requesterName: data.customerName,
      companyName: data.companyName,
      priority: data.priority || 'P2_HIGH',
      status: 'NEW',
      channel: 'PORTAL',
      description: data.description,
      createdAt: new Date().toISOString(),
    });
  },

  async updateTicketStatus(reference: string, status: SupportTicket['status']): Promise<SupportTicket | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/support/tickets/${reference}/transitions`, h, {
        method: 'POST',
        body: JSON.stringify({
          targetStatus: status,
          reason: 'System Admin Console Transition',
        }),
      });

      const json = await res?.json().catch(() => null);
      const updated = json?.data || json;
      if (updated && (updated.id || updated.publicReference)) {
        return mapBackendTicket(updated);
      }
    } catch {}
    return null;
  },
};


