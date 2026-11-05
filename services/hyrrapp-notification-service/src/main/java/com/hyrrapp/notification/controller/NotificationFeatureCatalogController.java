package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.catalog.*;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.NotificationChannel;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 27: Notification Feature Catalog, Channel Catalog & Eligibility REST API.
 * Provides endpoints for inspecting canonical features, delivery channels, policy dependencies,
 * and performing deterministic channel eligibility evaluation.
 */
@Slf4j
@RestController
@RequestMapping({"/api/notification-catalog", "/api/v1/notification-catalog"})
@RequiredArgsConstructor
public class NotificationFeatureCatalogController {

    private final NotificationFeatureCatalog featureCatalog;
    private final ChannelEligibilityEvaluator eligibilityEvaluator;
    private final PolicyDependencyValidationEngine policyDependencyValidationEngine;

    @GetMapping("/features")
    public ResponseEntity<ApiResponse<List<NotificationFeatureDto>>> getAllFeatures(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel
    ) {
        List<NotificationFeatureDefinition> features;
        if (category != null && !category.isBlank()) {
            features = featureCatalog.getFeaturesByCategory(category.trim());
        } else if (channel != null && !channel.isBlank()) {
            try {
                NotificationChannel ch = NotificationChannel.valueOf(channel.trim().toUpperCase());
                features = featureCatalog.getFeaturesByChannel(ch);
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Invalid channel identifier: " + channel));
            }
        } else {
            features = featureCatalog.getAllFeatures();
        }

        List<NotificationFeatureDto> dtos = features.stream()
                .map(NotificationFeatureDto::fromDefinition)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Notification feature catalog retrieved successfully", dtos));
    }

    @GetMapping("/features/{featureId}")
    public ResponseEntity<ApiResponse<NotificationFeatureDto>> getFeature(
            @PathVariable String featureId
    ) {
        NotificationFeatureDefinition feature = featureCatalog.getFeatureByKey(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification feature not found: " + featureId));

        return ResponseEntity.ok(ApiResponse.success(
                "Notification feature retrieved successfully",
                NotificationFeatureDto.fromDefinition(feature)
        ));
    }

    @GetMapping("/features/{featureId}/policy-dependencies")
    public ResponseEntity<ApiResponse<PolicyDependencyReport>> getFeaturePolicyDependencies(
            @PathVariable String featureId
    ) {
        NotificationFeatureDefinition feature = featureCatalog.getFeatureByKey(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification feature not found: " + featureId));

        PolicyDependencyReport report = policyDependencyValidationEngine.validateFeatureDependencies(feature);
        return ResponseEntity.ok(ApiResponse.success("Policy dependency report evaluated successfully", report));
    }

    @GetMapping("/channels")
    public ResponseEntity<ApiResponse<List<NotificationChannelDto>>> getAllChannels() {
        List<NotificationChannelDto> dtos = featureCatalog.getAllChannels().stream()
                .map(NotificationChannelDto::fromDefinition)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Notification channel catalog retrieved successfully", dtos));
    }

    @GetMapping("/channels/{channel}")
    public ResponseEntity<ApiResponse<NotificationChannelDto>> getChannel(
            @PathVariable String channel
    ) {
        try {
            NotificationChannel ch = NotificationChannel.valueOf(channel.trim().toUpperCase());
            NotificationChannelDefinition def = featureCatalog.getChannel(ch)
                    .orElseThrow(() -> new ResourceNotFoundException("Channel definition not found: " + channel));

            return ResponseEntity.ok(ApiResponse.success(
                    "Notification channel retrieved successfully",
                    NotificationChannelDto.fromDefinition(def)
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid channel name: " + channel));
        }
    }

    @PostMapping("/evaluate-eligibility")
    public ResponseEntity<ApiResponse<ChannelEligibilityResponseDto>> evaluateEligibility(
            @Valid @RequestBody EvaluateEligibilityRequestDto request
    ) {
        NotificationFeatureId featureId;
        try {
            featureId = NotificationFeatureId.valueOf(request.getFeatureId().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid featureId: " + request.getFeatureId()));
        }

        NotificationChannel channel;
        try {
            channel = NotificationChannel.valueOf(request.getChannel().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid channel: " + request.getChannel()));
        }

        ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                .featureId(featureId)
                .channel(channel)
                .userId(request.getUserId())
                .companyId(request.getCompanyId())
                .recipientEmail(request.getRecipientEmail())
                .recipientPhone(request.getRecipientPhone())
                .webhookUrl(request.getWebhookUrl())
                .build();

        ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
        return ResponseEntity.ok(ApiResponse.success(
                "Channel eligibility evaluated successfully",
                ChannelEligibilityResponseDto.fromResult(result)
        ));
    }
}

