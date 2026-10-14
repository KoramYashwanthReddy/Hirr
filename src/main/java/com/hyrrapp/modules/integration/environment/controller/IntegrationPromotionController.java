package com.hyrrapp.modules.integration.environment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.ExecutePromotionRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewResponse;
import com.hyrrapp.modules.integration.environment.dto.PromotionResultDto;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigPromotionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/environments/promotions")
@RequiredArgsConstructor
public class IntegrationPromotionController {

    private final IntegrationConfigPromotionService promotionService;

    @PostMapping("/preview")
    public ApiResponse<PromotionPreviewResponse> previewPromotion(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PromotionPreviewRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(promotionService.previewPromotion(principal, request));
    }

    @PostMapping("/execute")
    public ApiResponse<PromotionResultDto> executePromotion(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ExecutePromotionRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(promotionService.executePromotion(principal, request));
    }

    @GetMapping
    public ApiResponse<Page<PromotionResultDto>> listPromotions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        requireAuth(principal);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 100));
        return ApiResponse.success(promotionService.listPromotions(principal, PageRequest.of(boundedPage, boundedSize)));
    }

    @GetMapping("/instance/{instanceId}")
    public ApiResponse<List<PromotionResultDto>> listPromotionsForInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId
    ) {
        requireAuth(principal);
        return ApiResponse.success(promotionService.listPromotionsForInstance(principal, instanceId));
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required");
        }
    }
}
