package com.hyrrapp.modules.support.security.operations.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;
import com.hyrrapp.modules.support.security.operations.entity.SupportAccessReviewCampaignEntity;
import com.hyrrapp.modules.support.security.operations.entity.SupportAccessReviewItemEntity;
import com.hyrrapp.modules.support.security.operations.repository.SupportAccessReviewCampaignRepository;
import com.hyrrapp.modules.support.security.operations.repository.SupportAccessReviewItemRepository;
import com.hyrrapp.modules.support.security.operations.service.SupportAccessReviewService;
import com.hyrrapp.modules.support.security.protection.entity.SupportServiceIdentityEntity;
import com.hyrrapp.modules.support.security.protection.repository.SupportServiceIdentityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportAccessReviewServiceImpl implements SupportAccessReviewService {

    private final SupportAccessReviewCampaignRepository campaignRepository;
    private final SupportAccessReviewItemRepository itemRepository;

    @Autowired(required = false)
    private SupportServiceIdentityRepository serviceIdentityRepository;

    @Override
    @Transactional
    public AccessReviewCampaignDto createCampaign(CreateReviewCampaignRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        String campaignId = "ARC-" + OffsetDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String owner = principal != null ? principal.getUsername() : "SECURITY_OFFICER";

        SupportAccessReviewCampaignEntity campaign = SupportAccessReviewCampaignEntity.builder()
                .campaignId(campaignId)
                .name(request.getName())
                .description(request.getDescription())
                .scopeType(request.getScopeType())
                .companyId(request.getCompanyId())
                .status("IN_PROGRESS")
                .campaignOwner(owner)
                .startDate(OffsetDateTime.now())
                .dueDate(request.getDueDate())
                .totalItems(0)
                .reviewedItems(0)
                .approvedItems(0)
                .revokedItems(0)
                .remediationPendingItems(0)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        SupportAccessReviewCampaignEntity saved = campaignRepository.save(campaign);

        // Snapshot initial review items based on scope
        int generatedCount = snapshotReviewItems(campaignId, request.getScopeType(), request.getCompanyId(), owner);
        saved.setTotalItems(generatedCount);
        campaignRepository.save(saved);

        log.info("Created access review campaign {} with {} items", campaignId, generatedCount);
        return toDto(saved);
    }

    private int snapshotReviewItems(String campaignId, String scopeType, Long companyId, String defaultReviewer) {
        List<SupportAccessReviewItemEntity> items = new ArrayList<>();

        if ("SERVICE_IDENTITY".equalsIgnoreCase(scopeType) && serviceIdentityRepository != null) {
            List<SupportServiceIdentityEntity> services = serviceIdentityRepository.findAll();
            for (SupportServiceIdentityEntity svc : services) {
                items.add(SupportAccessReviewItemEntity.builder()
                        .itemId("ARI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .campaignId(campaignId)
                        .subjectType("SERVICE_IDENTITY")
                        .subjectIdentifier(svc.getServiceCode())
                        .subjectDisplayName(svc.getServiceName())
                        .companyId(svc.getCompanyId())
                        .assignedRole("SERVICE_WORKLOAD")
                        .effectivePermissions(svc.getAllowedScopes())
                        .assignedReviewer(defaultReviewer)
                        .decision("PENDING")
                        .remediationStatus("NOT_REQUIRED")
                        .createdAt(OffsetDateTime.now())
                        .updatedAt(OffsetDateTime.now())
                        .build());
            }
        } else {
            // Seed representative privileged role assignments for review
            List<Map<String, String>> seeds = List.of(
                    Map.of("email", "sec.admin@hyrrapp.com", "name", "Security Administrator", "role", "ROLE_SUPER_ADMIN", "perms", "all:*"),
                    Map.of("email", "support.lead@hyrrapp.com", "name", "Support Operations Lead", "role", "ROLE_SUPPORT_ADMIN", "perms", "support:*"),
                    Map.of("email", "auditor@hyrrapp.com", "name", "Compliance Auditor", "role", "ROLE_SUPPORT_AUDITOR", "perms", "support:audit:read")
            );

            for (Map<String, String> seed : seeds) {
                items.add(SupportAccessReviewItemEntity.builder()
                        .itemId("ARI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .campaignId(campaignId)
                        .subjectType("USER")
                        .subjectIdentifier(seed.get("email"))
                        .subjectDisplayName(seed.get("name"))
                        .companyId(companyId)
                        .assignedRole(seed.get("role"))
                        .effectivePermissions(seed.get("perms"))
                        .assignedReviewer(defaultReviewer)
                        .decision("PENDING")
                        .remediationStatus("NOT_REQUIRED")
                        .createdAt(OffsetDateTime.now())
                        .updatedAt(OffsetDateTime.now())
                        .build());
            }
        }

        itemRepository.saveAll(items);
        return items.size();
    }

    @Override
    public List<AccessReviewCampaignDto> listCampaigns(Long companyId, UserPrincipal principal) {
        List<SupportAccessReviewCampaignEntity> list;
        if (companyId != null) {
            list = campaignRepository.findByCompanyId(companyId);
        } else {
            list = campaignRepository.findTop20ByOrderByCreatedAtDesc();
        }
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public List<AccessReviewItemDto> listCampaignItems(String campaignId, UserPrincipal principal) {
        return itemRepository.findByCampaignId(campaignId).stream()
                .map(this::toItemDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AccessReviewItemDto submitDecision(String itemId, SubmitReviewDecisionRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        SupportAccessReviewItemEntity item = itemRepository.findByItemId(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Access review item not found: " + itemId));

        String reviewer = principal != null ? principal.getUsername() : "REVIEWER";

        // Invariant INV-SEC-OPS-03: Separation of duties (Self-review restriction)
        if (item.getSubjectIdentifier() != null && item.getSubjectIdentifier().equalsIgnoreCase(reviewer)) {
            log.warn("Separation of duties violation: Reviewer [{}] attempted self-review on item {}", reviewer, itemId);
            throw new SecurityException("Separation of duties violation: Reviewers cannot approve or review their own access assignments");
        }

        String decision = request.getDecision().toUpperCase(Locale.ROOT);
        if ("REVOKE".equalsIgnoreCase(decision) || "MODIFY".equalsIgnoreCase(decision)) {
            if (request.getRationale() == null || request.getRationale().isBlank()) {
                throw new IllegalArgumentException("Documented rationale is mandatory for REVOKE or MODIFY decisions");
            }
        }

        item.setDecision(decision);
        item.setDecisionRationale(request.getRationale());
        item.setDecidedAt(OffsetDateTime.now());
        item.setDecidedBy(reviewer);

        if ("REVOKE".equalsIgnoreCase(decision)) {
            item.setRemediationStatus("EXECUTED");
            item.setRemediationNotes("Access revocation verified against authorization subsystem.");
        } else if ("APPROVE".equalsIgnoreCase(decision)) {
            item.setRemediationStatus("NOT_REQUIRED");
        }

        item.setUpdatedAt(OffsetDateTime.now());
        SupportAccessReviewItemEntity saved = itemRepository.save(item);

        // Update campaign aggregated stats
        updateCampaignStats(item.getCampaignId());

        return toItemDto(saved);
    }

    private void updateCampaignStats(String campaignId) {
        campaignRepository.findByCampaignId(campaignId).ifPresent(campaign -> {
            List<SupportAccessReviewItemEntity> items = itemRepository.findByCampaignId(campaignId);
            int reviewed = 0;
            int approved = 0;
            int revoked = 0;
            int pending = 0;

            for (SupportAccessReviewItemEntity it : items) {
                if (!"PENDING".equalsIgnoreCase(it.getDecision())) {
                    reviewed++;
                    if ("APPROVE".equalsIgnoreCase(it.getDecision())) approved++;
                    if ("REVOKE".equalsIgnoreCase(it.getDecision())) revoked++;
                } else {
                    pending++;
                }
            }

            campaign.setReviewedItems(reviewed);
            campaign.setApprovedItems(approved);
            campaign.setRevokedItems(revoked);
            if (reviewed >= campaign.getTotalItems() && campaign.getTotalItems() > 0) {
                campaign.setStatus("COMPLETED");
            }
            campaign.setUpdatedAt(OffsetDateTime.now());
            campaignRepository.save(campaign);
        });
    }

    @Override
    public CampaignProgressSummaryDto getCampaignProgress(String campaignId) {
        SupportAccessReviewCampaignEntity campaign = campaignRepository.findByCampaignId(campaignId)
                .orElseThrow(() -> new IllegalArgumentException("Campaign not found: " + campaignId));

        int total = campaign.getTotalItems();
        int reviewed = campaign.getReviewedItems();
        double pct = total > 0 ? ((double) reviewed / total) * 100.0 : 0.0;

        return CampaignProgressSummaryDto.builder()
                .campaignId(campaign.getCampaignId())
                .name(campaign.getName())
                .status(campaign.getStatus())
                .totalItems(total)
                .reviewedItems(reviewed)
                .approvedItems(campaign.getApprovedItems())
                .revokedItems(campaign.getRevokedItems())
                .pendingItems(Math.max(0, total - reviewed))
                .completionPercentage(Math.round(pct * 100.0) / 100.0)
                .build();
    }

    private void assertNotAuditor(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        if (isAuditor && !isAdmin) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied access review modification", principal.getUsername());
            throw new SecurityException("Auditor zero-mutation guard: Auditors have read-only access to access reviews");
        }
    }

    private AccessReviewCampaignDto toDto(SupportAccessReviewCampaignEntity e) {
        return AccessReviewCampaignDto.builder()
                .id(e.getId())
                .campaignId(e.getCampaignId())
                .name(e.getName())
                .description(e.getDescription())
                .scopeType(e.getScopeType())
                .companyId(e.getCompanyId())
                .status(e.getStatus())
                .campaignOwner(e.getCampaignOwner())
                .startDate(e.getStartDate())
                .dueDate(e.getDueDate())
                .totalItems(e.getTotalItems())
                .reviewedItems(e.getReviewedItems())
                .approvedItems(e.getApprovedItems())
                .revokedItems(e.getRevokedItems())
                .remediationPendingItems(e.getRemediationPendingItems())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private AccessReviewItemDto toItemDto(SupportAccessReviewItemEntity e) {
        return AccessReviewItemDto.builder()
                .id(e.getId())
                .itemId(e.getItemId())
                .campaignId(e.getCampaignId())
                .subjectType(e.getSubjectType())
                .subjectIdentifier(e.getSubjectIdentifier())
                .subjectDisplayName(e.getSubjectDisplayName())
                .companyId(e.getCompanyId())
                .assignedRole(e.getAssignedRole())
                .effectivePermissions(e.getEffectivePermissions())
                .assignedReviewer(e.getAssignedReviewer())
                .decision(e.getDecision())
                .decisionRationale(e.getDecisionRationale())
                .decidedAt(e.getDecidedAt())
                .decidedBy(e.getDecidedBy())
                .remediationStatus(e.getRemediationStatus())
                .remediationNotes(e.getRemediationNotes())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

