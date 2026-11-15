package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateFollowUpActivityRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerFollowUpActivityDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateFollowUpActivityRequest;
import com.hyrrapp.modules.customersuccess.entity.CustomerFollowUpActivityEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.CustomerFollowUpActivityRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerFollowUpService;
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
public class CustomerFollowUpServiceImpl implements CustomerFollowUpService {

    private final CustomerFollowUpActivityRepository followUpRepository;
    private final CompanyRelationshipRepository relationshipRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public CustomerFollowUpActivityDto createFollowUp(String relationshipId, CreateFollowUpActivityRequest request, UserPrincipal principal) {
        var rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Company relationship not found: " + relationshipId));

        String activityId = "ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        String ownerName = request.getAssignedOwnerName();
        if ((ownerName == null || ownerName.isBlank()) && request.getAssignedOwnerId() != null) {
            ownerName = userRepository.findById(request.getAssignedOwnerId())
                    .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                    .filter(s -> !s.isBlank())
                    .orElse("User #" + request.getAssignedOwnerId());
        }

        String priority = request.getPriority() != null && !request.getPriority().isBlank()
                ? request.getPriority().toUpperCase() : "NORMAL";

        CustomerFollowUpActivityEntity entity = CustomerFollowUpActivityEntity.builder()
                .activityId(activityId)
                .relationshipId(rel.getRelationshipId())
                .companyId(rel.getCompanyId())
                .title(request.getTitle())
                .description(request.getDescription())
                .assignedOwnerId(request.getAssignedOwnerId())
                .assignedOwnerName(ownerName)
                .dueDate(request.getDueDate())
                .priority(priority)
                .status("OPEN")
                .relatedObjectiveId(request.getRelatedObjectiveId())
                .relatedInteractionId(request.getRelatedInteractionId())
                .createdById(principal.getId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        entity = followUpRepository.save(entity);
        log.info("Created follow-up activity {} for relationship {} by user {}", activityId, relationshipId, principal.getId());
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerFollowUpActivityDto getFollowUp(String activityId) {
        return followUpRepository.findByActivityId(activityId)
                .map(this::mapToDto)
                .orElseThrow(() -> new IllegalArgumentException("Follow-up activity not found: " + activityId));
    }

    @Override
    @Transactional
    public CustomerFollowUpActivityDto updateFollowUp(String activityId, UpdateFollowUpActivityRequest request, UserPrincipal principal) {
        CustomerFollowUpActivityEntity entity = followUpRepository.findByActivityId(activityId)
                .orElseThrow(() -> new IllegalArgumentException("Follow-up activity not found: " + activityId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            entity.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getAssignedOwnerId() != null) {
            entity.setAssignedOwnerId(request.getAssignedOwnerId());
            String ownerName = request.getAssignedOwnerName();
            if (ownerName == null || ownerName.isBlank()) {
                ownerName = userRepository.findById(request.getAssignedOwnerId())
                        .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                        .filter(s -> !s.isBlank())
                        .orElse("User #" + request.getAssignedOwnerId());
            }
            entity.setAssignedOwnerName(ownerName);
        }
        if (request.getDueDate() != null) {
            entity.setDueDate(request.getDueDate());
        }
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            entity.setPriority(request.getPriority().toUpperCase());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            String newStatus = request.getStatus().toUpperCase();
            entity.setStatus(newStatus);
            if ("COMPLETED".equals(newStatus)) {
                if (entity.getCompletedAt() == null) {
                    entity.setCompletedAt(LocalDateTime.now());
                }
            } else {
                entity.setCompletedAt(null);
            }
        }
        if (request.getCompletionNotes() != null) {
            entity.setCompletionNotes(request.getCompletionNotes());
        }

        entity.setUpdatedAt(LocalDateTime.now());
        entity = followUpRepository.save(entity);
        log.info("Updated follow-up activity {} by user {}", activityId, principal.getId());
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerFollowUpActivityDto> getFollowUpsForRelationship(String relationshipId) {
        return followUpRepository.findByRelationshipIdOrderByDueDateAsc(relationshipId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerFollowUpActivityDto> getFollowUpsForCompany(Long companyId) {
        return followUpRepository.findByCompanyIdOrderByDueDateAsc(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerFollowUpActivityDto> getOverdueFollowUps() {
        return followUpRepository.findOverdueActivities(LocalDateTime.now()).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    private CustomerFollowUpActivityDto mapToDto(CustomerFollowUpActivityEntity entity) {
        boolean isOverdue = !"COMPLETED".equals(entity.getStatus())
                && !"CANCELLED".equals(entity.getStatus())
                && entity.getDueDate() != null
                && entity.getDueDate().isBefore(LocalDateTime.now());

        return CustomerFollowUpActivityDto.builder()
                .activityId(entity.getActivityId())
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .dueDate(entity.getDueDate())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .isOverdue(isOverdue)
                .relatedObjectiveId(entity.getRelatedObjectiveId())
                .relatedInteractionId(entity.getRelatedInteractionId())
                .completionNotes(entity.getCompletionNotes())
                .completedAt(entity.getCompletedAt())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

