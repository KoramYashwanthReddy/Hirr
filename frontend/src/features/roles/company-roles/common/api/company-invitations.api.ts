import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  InvitationEmailLog,
  InviteMemberPayload,
  OwnershipTransferInfo,
  TeamInvitation,
} from '../types/company-team.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(companyId);
}

export const companyInvitationsApi = {
  async list(): Promise<TeamInvitation[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<TeamInvitation[]>(`/api/company/${cid}/invitations`));
  },

  async invite(payload: InviteMemberPayload): Promise<TeamInvitation> {
    const cid = await requireCompanyId();
    return companyRequest<TeamInvitation>(`/api/company/${cid}/team/invite`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  async resend(invitationId: number): Promise<TeamInvitation> {
    const cid = await requireCompanyId();
    return companyRequest<TeamInvitation>(`/api/company/${cid}/invitations/${invitationId}/resend`, {
      method: 'POST',
    });
  },

  async revoke(invitationId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/invitations/${invitationId}`, {
      method: 'DELETE',
    });
  },

  async getEmailLogs(invitationId: number): Promise<InvitationEmailLog[]> {
    const cid = await requireCompanyId();
    return unwrapList(
      await companyRequest<InvitationEmailLog[]>(`/api/company/${cid}/invitations/${invitationId}/emails`)
    );
  },

  async retryEmail(invitationId: number, emailId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/invitations/${invitationId}/emails/${emailId}/retry`, {
      method: 'POST',
    });
  },

  async getActiveOwnershipTransfer(): Promise<OwnershipTransferInfo | null> {
    const cid = await requireCompanyId();
    return companyRequest<OwnershipTransferInfo | null>(`/api/company/${cid}/ownership-transfer/active`);
  },

  async initiateOwnershipTransfer(proposedOwnerUserId: number): Promise<OwnershipTransferInfo> {
    const cid = await requireCompanyId();
    return companyRequest<OwnershipTransferInfo>(`/api/company/${cid}/ownership-transfer`, {
      method: 'POST',
      body: JSON.stringify({ proposedOwnerUserId }),
    });
  },

  async cancelOwnershipTransfer(): Promise<OwnershipTransferInfo> {
    const cid = await requireCompanyId();
    return companyRequest<OwnershipTransferInfo>(`/api/company/${cid}/ownership-transfer/cancel`, {
      method: 'POST',
    });
  },
};
