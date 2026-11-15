package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateCustomerObjectiveRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerObjectiveDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateCustomerObjectiveRequest;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.entity.CustomerObjectiveEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.CustomerObjectiveRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerObjectiveService;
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
public class CustomerObjectiveServiceImpl implements CustomerObjectiveService {

    private final CustomerObjectiveRepository objectiveRepository;
    private final CompanyRelationshipRepository relationshipRepository;

    @Override
    @Transactional
    public CustomerObjectiveDto createObjective(String relationshipId, CreateCustomerObjectiveRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        String objId = "OBJ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        CustomerObjectiveEntity entity = CustomerObjectiveEntity.builder()
                .objectiveId(objId)
                .relationshipId(relationshipId)
                .companyId(rel.getCompanyId())
                .title(request.getTitle())
                .description(request.getDescription())
                .status("NOT_STARTED")
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "NORMAL")
                .targetDate(request.getTargetDate())
                .assignedOwnerId(request.getAssignedOwnerId() != null ? request.getAssignedOwnerId() : rel.getAssignedOwnerId())
                .assignedOwnerName(request.getAssignedOwnerName() != null ? request.getAssignedOwnerName() : rel.getAssignedOwnerName())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        CustomerObjectiveEntity saved = objectiveRepository.save(entity);
        log.info("Created customer objective: {} for relationship: {}", objId, relationshipId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerObjectiveDto getObjective(String objectiveId) {
        CustomerObjectiveEntity entity = objectiveRepository.findByObjectiveId(objectiveId)
                .orElseThrow(() -> new IllegalArgumentException("Objective not found: " + objectiveId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public CustomerObjectiveDto updateObjective(String objectiveId, UpdateCustomerObjectiveRequest request, UserPrincipal principal) {
        CustomerObjectiveEntity entity = objectiveRepository.findByObjectiveId(objectiveId)
                .orElseThrow(() -> new IllegalArgumentException("Objective not found: " + objectiveId));

        if (request.getTitle() != null) entity.setTitle(request.getTitle());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getPriority() != null) entity.setPriority(request.getPriority().toUpperCase());
        if (request.getTargetDate() != null) entity.setTargetDate(request.getTargetDate());
        if (request.getAssignedOwnerId() != null) entity.setAssignedOwnerId(request.getAssignedOwnerId());
        if (request.getAssignedOwnerName() != null) entity.setAssignedOwnerName(request.getAssignedOwnerName());
        if (request.getCompletionNotes() != null) entity.setCompletionNotes(request.getCompletionNotes());

        if (request.getStatus() != null) {
            String newStatus = request.getStatus().toUpperCase();
            if ("COMPLETED".equals(newStatus) && !"COMPLETED".equals(entity.getStatus())) {
                entity.setCompletedAt(LocalDateTime.now());
            }
            entity.setStatus(newStatus);
        }

        entity.setUpdatedAt(LocalDateTime.now());
        CustomerObjectiveEntity saved = objectiveRepository.save(entity);
        log.info("Updated objective: {} (status={})", objectiveId, saved.getStatus());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerObjectiveDto> getObjectivesForRelationship(String relationshipId) {
        return objectiveRepository.findByRelationshipIdOrderByCreatedAtDesc(relationshipId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerObjectiveDto> getObjectivesForCompany(Long companyId) {
        return objectiveRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private CustomerObjectiveDto toDto(CustomerObjectiveEntity entity) {
        return CustomerObjectiveDto.builder()
                .objectiveId(entity.getObjectiveId())
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .targetDate(entity.getTargetDate())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .completionNotes(entity.getCompletionNotes())
                .completedAt(entity.getCompletedAt())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

