package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.entity.RelationshipOwnershipHistoryEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.RelationshipOwnershipHistoryRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerSuccessRelationshipService;
import com.hyrrapp.modules.customersuccess.service.CustomerSuccessOwnerResolver;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
public class CustomerSuccessRelationshipServiceImpl implements CustomerSuccessRelationshipService {

    private final CompanyRelationshipRepository relationshipRepository;
    private final RelationshipOwnershipHistoryRepository ownershipHistoryRepository;
    private final CompanyRepository companyRepository;
    private final CustomerSuccessOwnerResolver ownerResolver;

    @Override
    @Transactional
    public CompanyRelationshipDto createRelationship(CreateCompanyRelationshipRequest request, UserPrincipal principal) {
        // AC-01: Reference existing canonical company
        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Company not found with id: " + request.getCompanyId()));

        // AC-02: Prevent duplicate relationships
        if (relationshipRepository.existsByCompanyId(request.getCompanyId())) {
            throw new IllegalStateException("Customer success relationship already exists for company: " + request.getCompanyId());
        }

        String relId = "CSR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;
        CustomerSuccessOwnerResolver.Owner owner = request.getAssignedOwnerId() == null ? null
                : ownerResolver.resolve(request.getAssignedOwnerId(), company.getId());

        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId(relId)
                .companyId(company.getId())
                .companyName(company.getName())
                .relationshipStatus("ACTIVE")
                .segment(request.getSegment() != null ? request.getSegment().toUpperCase() : "MID_MARKET")
                .tier(request.getTier() != null ? request.getTier().toUpperCase() : "STANDARD")
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "NORMAL")
                .healthStatus("HEALTHY")
                .assignedOwnerId(owner == null ? null : owner.id())
                .assignedOwnerName(owner == null ? null : owner.name())
                .assignedOwnerEmail(owner == null ? null : owner.email())
                .relationshipStartDate(LocalDateTime.now())
                .relationshipSummary(request.getRelationshipSummary())
                .internalOperationalNotes(request.getInternalOperationalNotes())
                .createdByUserId(actorId)
                .updatedByUserId(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        CompanyRelationshipEntity saved = relationshipRepository.save(entity);
        log.info("Created customer-success relationship: {} for company: {} by actor: {}", relId, company.getId(), actorId);

        // Record initial ownership if owner provided
        if (request.getAssignedOwnerId() != null) {
            String historyId = "HOH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            RelationshipOwnershipHistoryEntity history = RelationshipOwnershipHistoryEntity.builder()
                    .historyId(historyId)
                    .relationshipId(relId)
                    .newOwnerId(request.getAssignedOwnerId())
                    .newOwnerName(owner.name())
                    .reassignedById(actorId)
                    .reassignedByName(principal != null ? principal.getUsername() : "Admin")
                    .reassignmentReason("Initial relationship ownership assignment")
                    .reassignedAt(LocalDateTime.now())
                    .build();
            ownershipHistoryRepository.save(history);
        }

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyRelationshipDto getRelationship(String relationshipId) {
        CompanyRelationshipEntity entity = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyRelationshipDto getRelationshipByCompanyId(Long companyId) {
        CompanyRelationshipEntity entity = relationshipRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new IllegalArgumentException("No customer-success relationship found for company: " + companyId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public CompanyRelationshipDto updateRelationship(String relationshipId, UpdateCompanyRelationshipRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity entity = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        if (request.getRelationshipStatus() != null) {
            validateLifecycleTransition(entity.getRelationshipStatus(), request.getRelationshipStatus().toUpperCase());
            entity.setRelationshipStatus(request.getRelationshipStatus().toUpperCase());
        }

        if (request.getSegment() != null) entity.setSegment(request.getSegment().toUpperCase());
        if (request.getTier() != null) entity.setTier(request.getTier().toUpperCase());
        if (request.getPriority() != null) entity.setPriority(request.getPriority().toUpperCase());
        if (request.getHealthStatus() != null) entity.setHealthStatus(request.getHealthStatus().toUpperCase());
        if (request.getNextFollowUpAt() != null) entity.setNextFollowUpAt(request.getNextFollowUpAt());
        if (request.getRelationshipSummary() != null) entity.setRelationshipSummary(request.getRelationshipSummary());
        if (request.getCurrentObjectivesSummary() != null) entity.setCurrentObjectivesSummary(request.getCurrentObjectivesSummary());
        if (request.getRelationshipRisksSummary() != null) entity.setRelationshipRisksSummary(request.getRelationshipRisksSummary());
        if (request.getInternalOperationalNotes() != null) entity.setInternalOperationalNotes(request.getInternalOperationalNotes());

        entity.setUpdatedByUserId(principal != null ? principal.getId() : 1L);
        entity.setUpdatedAt(LocalDateTime.now());

        CompanyRelationshipEntity saved = relationshipRepository.save(entity);
        log.info("Updated customer-success relationship: {}", relationshipId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public CompanyRelationshipDto assignOwner(String relationshipId, AssignRelationshipOwnerRequest request, UserPrincipal principal) {
        CompanyRelationshipEntity entity = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new IllegalArgumentException("Relationship not found: " + relationshipId));

        Long prevOwnerId = entity.getAssignedOwnerId();
        String prevOwnerName = entity.getAssignedOwnerName();
        CustomerSuccessOwnerResolver.Owner owner = ownerResolver.resolve(request.getNewOwnerId(), entity.getCompanyId());
        if (owner.id().equals(prevOwnerId)) {
            return toDto(entity);
        }

        entity.setAssignedOwnerId(owner.id());
        entity.setAssignedOwnerName(owner.name());
        entity.setAssignedOwnerEmail(owner.email());
        entity.setUpdatedByUserId(principal != null ? principal.getId() : 1L);
        entity.setUpdatedAt(LocalDateTime.now());

        relationshipRepository.save(entity);

        // Record history
        String historyId = "HOH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RelationshipOwnershipHistoryEntity history = RelationshipOwnershipHistoryEntity.builder()
                .historyId(historyId)
                .relationshipId(relationshipId)
                .previousOwnerId(prevOwnerId)
                .previousOwnerName(prevOwnerName)
                .newOwnerId(request.getNewOwnerId())
                .newOwnerName(entity.getAssignedOwnerName())
                .reassignedById(principal != null ? principal.getId() : 1L)
                .reassignedByName(principal != null ? principal.getUsername() : "Admin")
                .reassignmentReason(request.getReassignmentReason())
                .reassignedAt(LocalDateTime.now())
                .build();
        ownershipHistoryRepository.save(history);

        log.info("Reassigned relationship {} owner from {} to {}", relationshipId, prevOwnerId, request.getNewOwnerId());
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelationshipOwnershipHistoryDto> getOwnershipHistory(String relationshipId) {
        return ownershipHistoryRepository.findByRelationshipIdOrderByReassignedAtDesc(relationshipId).stream()
                .map(h -> RelationshipOwnershipHistoryDto.builder()
                        .historyId(h.getHistoryId())
                        .relationshipId(h.getRelationshipId())
                        .previousOwnerId(h.getPreviousOwnerId())
                        .previousOwnerName(h.getPreviousOwnerName())
                        .newOwnerId(h.getNewOwnerId())
                        .newOwnerName(h.getNewOwnerName())
                        .reassignedById(h.getReassignedById())
                        .reassignedByName(h.getReassignedByName())
                        .reassignmentReason(h.getReassignmentReason())
                        .reassignedAt(h.getReassignedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompanyRelationshipDto> searchRelationships(String query, String status, String segment, String health, String priority, Long ownerId, Pageable pageable) {
        return relationshipRepository.searchRelationships(query, status, segment, health, priority, ownerId, pageable)
                .map(CustomerSuccessRelationshipServiceImpl::toDto);
    }

    private void validateLifecycleTransition(String current, String target) {
        if (current.equals(target)) return;
        boolean valid = switch (current) {
            case "ACTIVE" -> "AT_RISK".equals(target) || "DORMANT".equals(target) || "OFFBOARDED".equals(target);
            case "AT_RISK" -> "ACTIVE".equals(target) || "DORMANT".equals(target) || "OFFBOARDED".equals(target);
            case "DORMANT" -> "ACTIVE".equals(target) || "OFFBOARDED".equals(target);
            case "OFFBOARDED" -> false; // Terminal state
            default -> false;
        };
        if (!valid) {
            throw new IllegalStateException("Invalid lifecycle state transition from " + current + " to " + target);
        }
    }

    public static CompanyRelationshipDto toDto(CompanyRelationshipEntity entity) {
        return CompanyRelationshipDto.builder()
                .relationshipId(entity.getRelationshipId())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .relationshipStatus(entity.getRelationshipStatus())
                .segment(entity.getSegment())
                .tier(entity.getTier())
                .priority(entity.getPriority())
                .healthStatus(entity.getHealthStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .assignedOwnerEmail(entity.getAssignedOwnerEmail())
                .relationshipStartDate(entity.getRelationshipStartDate())
                .lastInteractionAt(entity.getLastInteractionAt())
                .nextFollowUpAt(entity.getNextFollowUpAt())
                .relationshipSummary(entity.getRelationshipSummary())
                .currentObjectivesSummary(entity.getCurrentObjectivesSummary())
                .relationshipRisksSummary(entity.getRelationshipRisksSummary())
                .internalOperationalNotes(entity.getInternalOperationalNotes())
                .createdByUserId(entity.getCreatedByUserId())
                .updatedByUserId(entity.getUpdatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
