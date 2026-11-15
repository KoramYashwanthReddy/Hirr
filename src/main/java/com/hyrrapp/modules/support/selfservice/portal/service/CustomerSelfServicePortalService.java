package com.hyrrapp.modules.support.selfservice.portal.service;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import com.hyrrapp.modules.support.knowledge.quality.dto.ArticleFeedbackDto;
import com.hyrrapp.modules.support.knowledge.quality.dto.SubmitArticleFeedbackRequest;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.portal.dto.*;

import java.util.List;

public interface CustomerSelfServicePortalService {

    SelfServiceCatalogDto getCatalog();

    SelfServicePortalHomeDto getPortalHome(SelfServiceAuthContext auth);

    SelfServiceSearchResponseDto searchArticles(
            String query,
            String category,
            String tag,
            String audience,
            int page,
            int size,
            SelfServiceAuthContext auth
    );

    SelfServiceArticleDetailDto getArticleDetail(String identifier, SelfServiceAuthContext auth);

    List<SelfServiceArticleDetailDto> getRelatedArticles(String articleId, SelfServiceAuthContext auth);

    SelfServiceContextualHelpDto getContextualHelp(String featureContext, SelfServiceAuthContext auth);

    ArticleFeedbackDto submitArticleFeedback(
            String articleId,
            SubmitArticleFeedbackRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    );

    TroubleshootingValidationResultDto validateFlowSafety(TroubleshootingFlowDto flow);

    TroubleshootingSessionDto startVersionPinnedSession(
            StartTroubleshootingSessionRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    );

    TroubleshootingSessionDto getVersionPinnedSession(String sessionId, SelfServiceAuthContext auth);

    TroubleshootingSessionDto submitVersionPinnedAnswer(
            String sessionId,
            SubmitSessionAnswerRequest request,
            SelfServiceAuthContext auth
    );

    TroubleshootingSessionDto recordSessionResolution(
            String sessionId,
            RecordResolutionRequest request,
            SelfServiceAuthContext auth
    );

    SelfServiceEscalationResponseDto escalateToSupportTicket(
            SelfServiceEscalationRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    );

    SelfServiceArticleDetailDto manageArticleLifecycle(
            ArticleGovernanceLifecycleRequest request,
            SelfServiceAuthContext auth
    );

    List<SupportKnowledgeArticleRevisionEntity> getArticleRevisions(
            String articleId,
            SelfServiceAuthContext auth
    );

    List<SelfServiceArticleDetailDto> listGovernanceArticles(
            String lifecycleState,
            SelfServiceAuthContext auth
    );

    SelfServiceEffectivenessReportDto getEffectivenessReport(SelfServiceAuthContext auth);
}

