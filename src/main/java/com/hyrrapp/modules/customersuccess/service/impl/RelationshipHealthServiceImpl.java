package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateHealthAssessmentRequest;
import com.hyrrapp.modules.customersuccess.dto.RelationshipHealthAssessmentDto;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.entity.RelationshipHealthAssessmentEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.RelationshipHealthAssessmentRepository;
import com.hyrrapp.modules.customersuccess.service.RelationshipHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RelationshipHealthServiceImpl implements RelationshipHealthService {

    private final RelationshipHealthAssessmentRepository healthRepository;
    private final CompanyRelationshipRepository relationshipRepository;

    @Override
    @Transactional
    public RelationshipHealthAssessmentDto createAssessment(String relationshipId, CreateHealthAssessmentRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        String assessmentId = "HLT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "CS Specialist";
        String status = request.getHealthStatus().toUpperCase();

        RelationshipHealthAssessmentEntity entity = RelationshipHealthAssessmentEntity.builder()
                .assessmentId(assessmentId)
                .relationshipId(relationshipId)
                .companyId(rel.getCompanyId())
                .healthStatus(status)
                .assessmentSource(request.getAssessmentSource() != null ? request.getAssessmentSource().toUpperCase() : "MANUAL")
                .assessmentSummary(request.getAssessmentSummary())
                .contributingFactors(request.getContributingFactors())
                .recommendedFollowUp(request.getRecommendedFollowUp())
                .assessedById(actorId)
                .assessedByName(actorName)
                .assessedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();

        RelationshipHealthAssessmentEntity saved = healthRepository.save(entity);

        // Update current relationship healthStatus
        rel.setHealthStatus(status);
        rel.setUpdatedAt(LocalDateTime.now());
        relationshipRepository.save(rel);

        log.info("Recorded relationship health assessment: {} ({}) for relationship: {}", assessmentId, status, relationshipId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RelationshipHealthAssessmentDto getLatestAssessment(String relationshipId) {
        return healthRepository.findFirstByRelationshipIdOrderByAssessedAtDesc(relationshipId)
                .map(this::toDto)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelationshipHealthAssessmentDto> getAssessmentHistory(String relationshipId) {
        return healthRepository.findByRelationshipIdOrderByAssessedAtDesc(relationshipId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private RelationshipHealthAssessmentDto toDto(RelationshipHealthAssessmentEntity entity) {
        return RelationshipHealthAssessmentDto.builder()
                .assessmentId(entity.getAssessmentId())
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .healthStatus(entity.getHealthStatus())
                .assessmentSource(entity.getAssessmentSource())
                .assessmentSummary(entity.getAssessmentSummary())
                .contributingFactors(entity.getContributingFactors())
                .recommendedFollowUp(entity.getRecommendedFollowUp())
                .assessedById(entity.getAssessedById())
                .assessedByName(entity.getAssessedByName())
                .assessedAt(entity.getAssessedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

