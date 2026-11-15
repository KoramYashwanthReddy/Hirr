package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateCustomerInteractionRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerInteractionDto;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.entity.CustomerInteractionEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.CustomerInteractionRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerInteractionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerInteractionServiceImpl implements CustomerInteractionService {

    private final CustomerInteractionRepository interactionRepository;
    private final CompanyRelationshipRepository relationshipRepository;

    @Override
    @Transactional
    public CustomerInteractionDto recordInteraction(String relationshipId, CreateCustomerInteractionRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        String intId = "INT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "CS Team";

        LocalDateTime occurred = request.getOccurredAt() != null ? request.getOccurredAt() : LocalDateTime.now();

        CustomerInteractionEntity entity = CustomerInteractionEntity.builder()
                .interactionId(intId)
                .relationshipId(relationshipId)
                .companyId(rel.getCompanyId())
                .interactionType(request.getInteractionType().toUpperCase())
                .subject(request.getSubject())
                .summary(request.getSummary())
                .internalNotes(request.getInternalNotes())
                .occurredAt(occurred)
                .recordedById(actorId)
                .recordedByName(actorName)
                .visibility(request.getVisibility() != null ? request.getVisibility().toUpperCase() : "INTERNAL_ONLY")
                .relatedTicketReference(request.getRelatedTicketReference())
                .relatedObjectiveId(request.getRelatedObjectiveId())
                .followUpRequired(Boolean.TRUE.equals(request.getFollowUpRequired()))
                .followUpDate(request.getFollowUpDate())
                .followUpOwnerId(request.getFollowUpOwnerId())
                .createdAt(LocalDateTime.now())
                .build();

        CustomerInteractionEntity saved = interactionRepository.save(entity);

        // Update relationship's lastInteractionAt and optionally nextFollowUpAt
        rel.setLastInteractionAt(occurred);
        if (Boolean.TRUE.equals(request.getFollowUpRequired()) && request.getFollowUpDate() != null) {
            rel.setNextFollowUpAt(request.getFollowUpDate());
        }
        rel.setUpdatedAt(LocalDateTime.now());
        relationshipRepository.save(rel);

        log.info("Recorded customer interaction: {} ({}) for relationship: {}", intId, request.getInteractionType(), relationshipId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerInteractionDto getInteraction(String interactionId) {
        CustomerInteractionEntity entity = interactionRepository.findByInteractionId(interactionId)
                .orElseThrow(() -> new IllegalArgumentException("Interaction not found: " + interactionId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerInteractionDto> getInteractionsForRelationship(String relationshipId, Pageable pageable) {
        return interactionRepository.findByRelationshipIdOrderByOccurredAtDesc(relationshipId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerInteractionDto> getInteractionsForCompany(Long companyId) {
        return interactionRepository.findByCompanyIdOrderByOccurredAtDesc(companyId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private CustomerInteractionDto toDto(CustomerInteractionEntity entity) {
        return CustomerInteractionDto.builder()
                .interactionId(entity.getInteractionId())
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .interactionType(entity.getInteractionType())
                .subject(entity.getSubject())
                .summary(entity.getSummary())
                .internalNotes(entity.getInternalNotes())
                .occurredAt(entity.getOccurredAt())
                .recordedById(entity.getRecordedById())
                .recordedByName(entity.getRecordedByName())
                .visibility(entity.getVisibility())
                .relatedTicketReference(entity.getRelatedTicketReference())
                .relatedObjectiveId(entity.getRelatedObjectiveId())
                .followUpRequired(Boolean.TRUE.equals(entity.getFollowUpRequired()))
                .followUpDate(entity.getFollowUpDate())
                .followUpOwnerId(entity.getFollowUpOwnerId())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
