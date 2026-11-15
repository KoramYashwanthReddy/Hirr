package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateRelationshipRiskRequest;
import com.hyrrapp.modules.customersuccess.dto.RelationshipRiskDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateRelationshipRiskRequest;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.entity.RelationshipRiskEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.RelationshipRiskRepository;
import com.hyrrapp.modules.customersuccess.service.RelationshipRiskService;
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
public class RelationshipRiskServiceImpl implements RelationshipRiskService {

    private final RelationshipRiskRepository riskRepository;
    private final CompanyRelationshipRepository relationshipRepository;

    @Override
    @Transactional
    public RelationshipRiskDto createRisk(String relationshipId, CreateRelationshipRiskRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        String riskId = "RSK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;
        String sev = request.getSeverity() != null ? request.getSeverity().toUpperCase() : "MEDIUM";

        RelationshipRiskEntity entity = RelationshipRiskEntity.builder()
                .riskId(riskId)
                .relationshipId(relationshipId)
                .companyId(rel.getCompanyId())
                .title(request.getTitle())
                .description(request.getDescription())
                .riskCategory(request.getRiskCategory().toUpperCase())
                .severity(sev)
                .status("OPEN")
                .assignedOwnerId(request.getAssignedOwnerId() != null ? request.getAssignedOwnerId() : rel.getAssignedOwnerId())
                .assignedOwnerName(request.getAssignedOwnerName() != null ? request.getAssignedOwnerName() : rel.getAssignedOwnerName())
                .identifiedDate(LocalDateTime.now())
                .targetResolutionDate(request.getTargetResolutionDate())
                .mitigationPlan(request.getMitigationPlan())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        RelationshipRiskEntity saved = riskRepository.save(entity);

        // If CRITICAL or HIGH risk, mark relationship risks summary
        if ("CRITICAL".equals(sev) || "HIGH".equals(sev)) {
            rel.setRelationshipRisksSummary("Active " + sev + " risk: " + request.getTitle());
            rel.setUpdatedAt(LocalDateTime.now());
            relationshipRepository.save(rel);
        }

        log.info("Created relationship risk: {} ({}) for relationship: {}", riskId, sev, relationshipId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RelationshipRiskDto getRisk(String riskId) {
        RelationshipRiskEntity entity = riskRepository.findByRiskId(riskId)
                .orElseThrow(() -> new IllegalArgumentException("Risk not found: " + riskId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public RelationshipRiskDto updateRisk(String riskId, UpdateRelationshipRiskRequest request, UserPrincipal principal) {
        RelationshipRiskEntity entity = riskRepository.findByRiskId(riskId)
                .orElseThrow(() -> new IllegalArgumentException("Risk not found: " + riskId));

        if (request.getTitle() != null) entity.setTitle(request.getTitle());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getSeverity() != null) entity.setSeverity(request.getSeverity().toUpperCase());
        if (request.getStatus() != null) entity.setStatus(request.getStatus().toUpperCase());
        if (request.getAssignedOwnerId() != null) entity.setAssignedOwnerId(request.getAssignedOwnerId());
        if (request.getAssignedOwnerName() != null) entity.setAssignedOwnerName(request.getAssignedOwnerName());
        if (request.getTargetResolutionDate() != null) entity.setTargetResolutionDate(request.getTargetResolutionDate());
        if (request.getMitigationPlan() != null) entity.setMitigationPlan(request.getMitigationPlan());
        if (request.getResolutionSummary() != null) entity.setResolutionSummary(request.getResolutionSummary());

        entity.setUpdatedAt(LocalDateTime.now());
        RelationshipRiskEntity saved = riskRepository.save(entity);
        log.info("Updated relationship risk: {} (status={})", riskId, saved.getStatus());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelationshipRiskDto> getRisksForRelationship(String relationshipId) {
        return riskRepository.findByRelationshipIdOrderByIdentifiedDateDesc(relationshipId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelationshipRiskDto> getRisksForCompany(Long companyId) {
        return riskRepository.findByCompanyIdOrderByIdentifiedDateDesc(companyId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private RelationshipRiskDto toDto(RelationshipRiskEntity entity) {
        return RelationshipRiskDto.builder()
                .riskId(entity.getRiskId())
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .riskCategory(entity.getRiskCategory())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .identifiedDate(entity.getIdentifiedDate())
                .targetResolutionDate(entity.getTargetResolutionDate())
                .mitigationPlan(entity.getMitigationPlan())
                .resolutionSummary(entity.getResolutionSummary())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

