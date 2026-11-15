package com.hyrrapp.modules.support.reply.ai.service;

import com.hyrrapp.modules.support.reply.ai.dto.AiReplyDraftResponse;
import com.hyrrapp.modules.support.reply.ai.dto.GenerateReplyDraftRequest;

import java.util.List;

public interface AgentReplyAssistanceService {

    AiReplyDraftResponse generateReplyDraft(
            String ticketReference,
            GenerateReplyDraftRequest request,
            String actorUserId,
            String actorRole,
            String companyScope
    );

    AiReplyDraftResponse getLatestDraft(String ticketReference);

    List<AiReplyDraftResponse> listDraftsForTicket(String ticketReference);

    AiReplyDraftResponse markDraftInserted(String ticketReference, String draftId, String actorUserId, String actorRole);

    AiReplyDraftResponse discardDraft(String ticketReference, String draftId, String actorUserId, String actorRole);
}

