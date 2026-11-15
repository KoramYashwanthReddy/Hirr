package com.hyrrapp.modules.support.knowledge.quality.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.quality.dto.ArticleFeedbackDto;
import com.hyrrapp.modules.support.knowledge.quality.dto.ArticleFeedbackSummaryDto;
import com.hyrrapp.modules.support.knowledge.quality.dto.SubmitArticleFeedbackRequest;
import com.hyrrapp.modules.support.knowledge.quality.service.KnowledgeQualityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/knowledge/articles/{articleId}/feedback")
@RequiredArgsConstructor
public class KnowledgeFeedbackController {

    private final KnowledgeQualityService qualityService;

    @PostMapping
    public ResponseEntity<ArticleFeedbackDto> submitFeedback(
            @PathVariable String articleId,
            @Valid @RequestBody SubmitArticleFeedbackRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        UserPrincipal user = resolvePrincipal(authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        ArticleFeedbackDto response = qualityService.submitFeedback(articleId, request, user, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/summary")
    public ResponseEntity<ArticleFeedbackSummaryDto> getFeedbackSummary(@PathVariable String articleId) {
        return ResponseEntity.ok(qualityService.getArticleFeedbackSummary(articleId));
    }

    private UserPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return (UserPrincipal) authentication.getPrincipal();
        }
        return null;
    }
}

