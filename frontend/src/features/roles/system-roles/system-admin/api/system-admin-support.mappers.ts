import { SupportTicket } from '../types/system-admin-support.types';

export const mapBackendTicket = (t: Record<string, any>): SupportTicket => {
  const ref = t.publicReference || t.referenceNumber || (t.id ? `HYRR-SUP-${t.id}` : 'HYRR-SUP-0000');
  const now = new Date();
  const created = t.createdAt ? new Date(t.createdAt).toISOString() : now.toISOString();
  const updated = t.updatedAt ? new Date(t.updatedAt).toISOString() : created;

  return {
    id: String(t.id || ref),
    referenceNumber: ref,
    subject: String(t.subject || 'Support Ticket'),
    customerName: String(t.requesterName || t.customerName || (t.requesterEmail ? t.requesterEmail.split('@')[0] : 'Customer Contact')),
    customerEmail: String(t.requesterEmail || t.customerEmail || 'contact@client.com'),
    companyName: String(t.companyName || t.companyId || 'Enterprise Client'),
    companyId: t.companyId ? String(t.companyId) : undefined,
    priority: (t.priority || 'P3_MEDIUM') as SupportTicket['priority'],
    status: (t.status || 'NEW') as SupportTicket['status'],
    channel: (t.channel || 'PORTAL') as SupportTicket['channel'],
    tier: (t.tier || 'TIER_1_FRONTLINE') as SupportTicket['tier'],
    assignedAgent: t.assignedAgentName || t.assignedAgent || undefined,
    assignedTeam: String(t.assignedTeamName || t.assignedQueueName || 'General Support Queue'),
    category: String(t.categoryName || t.categoryCode || t.category || 'General Inquiry'),
    createdAt: created,
    updatedAt: updated,
    firstResponseDue: t.firstResponseDue || new Date(new Date(created).getTime() + 60 * 60 * 1000).toISOString(),
    resolutionDue: t.resolutionDue || new Date(new Date(created).getTime() + 240 * 60 * 1000).toISOString(),
    firstResponseBreached: Boolean(t.firstResponseBreached),
    resolutionBreached: Boolean(t.resolutionBreached),
    sentimentScore: (t.sentimentScore || (t.priority === 'P1_CRITICAL' ? 'URGENT' : 'NEUTRAL')) as SupportTicket['sentimentScore'],
    tags: Array.isArray(t.tags) ? t.tags : [],
    description: String(t.description || ''),
    messagesCount: Number(t.messagesCount || t.linkedCaseCount || 1),
    internalNotesCount: Number(t.internalNotesCount || 0),
  };
};




