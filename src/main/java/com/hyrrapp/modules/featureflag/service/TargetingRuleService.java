package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.TargetingEffect;
import com.hyrrapp.modules.featureflag.entity.TargetingRuleStatus;
import com.hyrrapp.modules.featureflag.entity.TargetingSubjectType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TargetingRuleService {

    TargetingRuleResponse createRule(
            Long featureId,
            Long environmentId,
            CreateTargetingRuleRequest request,
            Long actorId,
            String actorEmail
    );

    Page<TargetingRuleResponse> getRules(
            Long featureId,
            Long environmentId,
            TargetingRuleStatus status,
            TargetingEffect effect,
            TargetingSubjectType subjectType,
            String search,
            Pageable pageable
    );

    TargetingRuleResponse getRuleById(Long ruleId);

    TargetingRuleResponse updateRule(
            Long ruleId,
            UpdateTargetingRuleRequest request,
            Long actorId,
            String actorEmail
    );

    TargetingRuleResponse updateRuleStatus(
            Long ruleId,
            TargetingRuleStatus status,
            Long actorId,
            String actorEmail
    );

    TargetingRuleResponse archiveRule(Long ruleId, Long actorId, String actorEmail);

    TargetingEvaluationResult evaluate(TargetingEvaluationContext context);

    TargetingEvaluationResult previewTargeting(
            Long featureId,
            Long environmentId,
            TargetingPreviewRequest previewRequest
    );
}
