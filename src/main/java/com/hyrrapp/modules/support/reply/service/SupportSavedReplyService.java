package com.hyrrapp.modules.support.reply.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.dto.*;

public interface SupportSavedReplyService {

    SavedReplyPageResponse getSavedReplies(
            String search,
            String category,
            String visibilityScope,
            String communicationContext,
            int page,
            int size,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto getSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto createSavedReply(
            CreateSavedReplyRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto updateSavedReply(
            String templateId,
            UpdateSavedReplyRequest request,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto archiveSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto restoreSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope
    );

    SavedReplyPreviewResponse previewSavedReply(
            String templateId,
            PreviewSavedReplyRequest request,
            UserPrincipal agentPrincipal,
            boolean isSupportStaff,
            String companyScope
    );

    SupportSavedReplyDto toggleFavorite(String templateId, Long callerUserId);

    void recordTemplateUsage(String templateId);
}

