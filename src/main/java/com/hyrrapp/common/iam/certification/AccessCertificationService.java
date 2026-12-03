package com.hyrrapp.common.iam.certification;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus;
import com.hyrrapp.common.iam.pam.PrivilegedSessionEntity;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodModels.EnforcementMode;
import com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;
import com.hyrrapp.common.iam.sod.SodRuleEntity;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestEntity;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.certification.CertificationModels.*;

@Service
public class AccessCertificationService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 50;
    private static final String SCHEDULER_LOCK_KEY = "IAM_ACCESS_CERTIFICATION_PROCESSOR";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final CertificationCampaignRepository campaigns;
    private final CertificationItemRepository items;
    private final CertificationHistoryRepository history;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository assignmentAudit;
    private final RoleHierarchyService roleHierarchy;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final SodRuleRepository sodRules;
    private final PermissionRegistryService permissionRegistry;
    private final RoleRegistryService roleRegistry;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;
    private final String instanceId;

    @Autowired
    public AccessCertificationService(
            CertificationCampaignRepository campaigns, CertificationItemRepository items,
            CertificationHistoryRepository history, UserRepository users,
            CompanyMemberRepository companyMembers, RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants, AccessAssignmentAuditRepository assignmentAudit,
            RoleHierarchyService roleHierarchy, TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions, SodRuleRepository sodRules,
            PermissionRegistryService permissionRegistry, RoleRegistryService roleRegistry,
            GovernanceEnrollmentRepository governanceEnrollments, GrantAuthorityService grantAuthority,
            ProcessingOutboxEventRepository outboxEvents, ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization) {
        this(campaigns, items, history, users, companyMembers, roleAssignments, permissionGrants,
                assignmentAudit, roleHierarchy, temporalRequests, pamSessions, sodRules,
                permissionRegistry, roleRegistry, governanceEnrollments, grantAuthority,
                outboxEvents, scheduledLocks, tenantAuthorization, Clock.systemUTC());
    }

    AccessCertificationService(
            CertificationCampaignRepository campaigns, CertificationItemRepository items,
            CertificationHistoryRepository history, UserRepository users,
            CompanyMemberRepository companyMembers, RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants, AccessAssignmentAuditRepository assignmentAudit,
            RoleHierarchyService roleHierarchy, TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions, SodRuleRepository sodRules,
            PermissionRegistryService permissionRegistry, RoleRegistryService roleRegistry,
            GovernanceEnrollmentRepository governanceEnrollments, GrantAuthorityService grantAuthority,
            ProcessingOutboxEventRepository outboxEvents, ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization, Clock clock) {
        this.campaigns = campaigns;
        this.items = items;
        this.history = history;
        this.users = users;
        this.companyMembers = companyMembers;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.assignmentAudit = assignmentAudit;
        this.roleHierarchy = roleHierarchy;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.sodRules = sodRules;
        this.permissionRegistry = permissionRegistry;
        this.roleRegistry = roleRegistry;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = Objects.requireNonNull(clock);
        this.instanceId = "cert-worker-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Transactional
    public CampaignResponse createCampaign(CreateCampaignRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<CertificationCampaignEntity> existing = campaigns.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                if (!existing.get().getCreatedBy().equals(actor.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toCampaignResponse(existing.get());
            }
        }

        authorizeAdminScope(input.scopeType(), input.tenantId(), actor);
        if (!input.dueAt().isAfter(input.scheduledStartAt())) {
            throw new BadRequestException("Campaign dueAt must be strictly after scheduledStartAt");
        }
        OverduePolicy policy = input.overduePolicy() == null ? OverduePolicy.ESCALATE : input.overduePolicy();

        CertificationCampaignEntity saved = campaigns.save(CertificationCampaignEntity.builder()
                .campaignCode(input.campaignCode().trim().toUpperCase(Locale.ROOT))
                .title(input.title().trim())
                .campaignType(input.campaignType())
                .scopeType(input.scopeType())
                .tenantId(input.tenantId())
                .department(normalize(input.department()))
                .workspace(normalize(input.workspace()))
                .status(CampaignStatus.DRAFT)
                .scheduledStartAt(input.scheduledStartAt())
                .dueAt(input.dueAt())
                .overduePolicy(policy)
                .createdBy(actor.getId())
                .idempotencyKey(idempotencyKey)
                .securityRevision(0L)
                .build());

        recordHistory(saved.getId(), null, null, saved.getTenantId(), "CAMPAIGN_CREATED",
                null, CampaignStatus.DRAFT.name(), actor.getId(), actor.getUsername(),
                "Created " + saved.getCampaignType() + " campaign (" + saved.getCampaignCode() + ")", 0L);
        publishOutbox("iam.certification.campaign-created", saved.getId(), saved.getTenantId(), CampaignStatus.DRAFT.name(), 0L, actor.getId());
        return toCampaignResponse(saved);
    }

    @Transactional
    public CampaignResponse launchCampaign(long campaignId, LaunchCampaignRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        CertificationCampaignEntity campaign = campaigns.findByIdForUpdate(campaignId)
                .orElseThrow(() -> new BadRequestException("Certification campaign was not found"));
        checkVersion(campaign.getVersion(), input.expectedVersion());
        if (!Set.of(CampaignStatus.DRAFT, CampaignStatus.SCHEDULED).contains(campaign.getStatus())) {
            throw new BadRequestException("Campaign cannot be launched from state " + campaign.getStatus());
        }
        authorizeAdminScope(campaign.getScopeType(), campaign.getTenantId(), actor);
        User reviewer = activeUser(input.defaultReviewerId());
        if (campaign.getScopeType() != CertScopeType.PLATFORM) {
            validateTenantMembership(campaign.getTenantId(), reviewer.getId());
        }

        Instant now = clock.instant();
        int captured = captureSnapshots(campaign, reviewer.getId(), input.targetPrincipalId(), now);
        if (captured == 0) {
            throw new BadRequestException("No eligible access assignments found for certification snapshot");
        }

        CampaignStatus prev = campaign.getStatus();
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setSecurityRevision(campaign.getSecurityRevision() + 1);
        CertificationCampaignEntity saved = campaigns.save(campaign);

        recordHistory(saved.getId(), null, null, saved.getTenantId(), "CAMPAIGN_LAUNCHED",
                prev.name(), CampaignStatus.ACTIVE.name(), actor.getId(), actor.getUsername(),
                "Captured " + captured + " immutable access snapshots", saved.getSecurityRevision());
        publishOutbox("iam.certification.campaign-launched", saved.getId(), saved.getTenantId(),
                CampaignStatus.ACTIVE.name(), saved.getSecurityRevision(), actor.getId());
        return toCampaignResponse(saved);
    }

    @Transactional
    public CertificationItemResponse decideItem(long itemId, ItemDecisionRequest input, UserPrincipal reviewer) {
        requireEligibleActor(reviewer);
        CertificationItemEntity item = items.findByIdForUpdate(itemId)
                .orElseThrow(() -> new BadRequestException("Certification item was not found"));
        checkVersion(item.getVersion(), input.expectedVersion());
        if (item.getDecision() != ReviewDecision.UNREVIEWED) {
            throw new BadRequestException("Certification decision is immutable once recorded");
        }
        if (input.decision() == ReviewDecision.UNREVIEWED) {
            throw new BadRequestException("Decision must be RETAIN, REVOKE, or ESCALATE");
        }
        CertificationCampaignEntity campaign = campaigns.findById(item.getCampaignId())
                .orElseThrow(() -> new BadRequestException("Certification campaign was not found"));
        if (!Set.of(CampaignStatus.ACTIVE, CampaignStatus.OVERDUE).contains(campaign.getStatus())) {
            throw new BadRequestException("Campaign is not open for review decisions");
        }
        if (reviewer.getId().equals(item.getPrincipalId())) {
            throw new AccessDeniedException("Self-certification is strictly prohibited");
        }
        boolean authorizedReviewer = reviewer.getId().equals(item.getReviewerId())
                || reviewer.getId().equals(item.getEscalatedToId())
                || isScopeAdmin(campaign.getScopeType(), campaign.getTenantId(), reviewer);
        if (!authorizedReviewer) {
            throw new AccessDeniedException("Reviewer is not authorized for this certification item");
        }

        Instant now = clock.instant();
        if (hasSnapshotDrifted(item)) {
            item.setRemediationStatus(RemediationStatus.DRIFT_DETECTED);
            item.setRemediationNotes("Underlying access state changed after snapshot creation");
        }

        if (input.decision() == ReviewDecision.RETAIN) {
            validateRetentionAllowed(item, campaign);
        }

        item.setDecision(input.decision());
        item.setDecisionJustification(input.justification().trim());
        item.setDecidedBy(reviewer.getId());
        item.setDecidedAt(now);

        if (input.decision() == ReviewDecision.ESCALATE) {
            if (input.escalateToReviewerId() == null || input.escalateToReviewerId().equals(item.getPrincipalId())) {
                throw new BadRequestException("Valid independent escalation reviewer ID is required");
            }
            activeUser(input.escalateToReviewerId());
            item.setEscalatedToId(input.escalateToReviewerId());
            item.setRemediationStatus(RemediationStatus.NONE);
        } else if (input.decision() == ReviewDecision.REVOKE && item.getRemediationStatus() != RemediationStatus.DRIFT_DETECTED) {
            item.setRemediationStatus(RemediationStatus.PENDING);
            executeRemediation(item, campaign, reviewer, now);
        }

        CertificationItemEntity saved = items.save(item);
        recordHistory(campaign.getId(), saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "ITEM_DECIDED_" + input.decision().name(), ReviewDecision.UNREVIEWED.name(), input.decision().name(),
                reviewer.getId(), reviewer.getUsername(), input.justification().trim(), campaign.getSecurityRevision());
        publishOutbox("iam.certification.item-decided", saved.getId(), saved.getTenantId(),
                input.decision().name(), campaign.getSecurityRevision(), reviewer.getId());
        return toItemResponse(saved);
    }

    @Transactional
    public List<CertificationItemResponse> bulkDecide(BulkDecisionRequest input, UserPrincipal reviewer) {
        List<CertificationItemResponse> results = new ArrayList<>();
        for (BulkDecisionEntry entry : input.items()) {
            results.add(decideItem(entry.itemId(), new ItemDecisionRequest(
                    input.decision(), input.justification(), input.escalateToReviewerId(), entry.expectedVersion()), reviewer));
        }
        return List.copyOf(results);
    }

    @Transactional
    public CampaignResponse completeCampaign(long campaignId, UserPrincipal actor) {
        requireEligibleActor(actor);
        CertificationCampaignEntity campaign = campaigns.findByIdForUpdate(campaignId)
                .orElseThrow(() -> new BadRequestException("Certification campaign was not found"));
        authorizeAdminScope(campaign.getScopeType(), campaign.getTenantId(), actor);
        long unreviewed = items.countByCampaignIdAndDecision(campaignId, ReviewDecision.UNREVIEWED);
        if (unreviewed > 0) {
            throw new BadRequestException("Cannot complete campaign with " + unreviewed + " unreviewed items (auto-retention is prohibited)");
        }
        long unresolvedRemediation = items.countByCampaignIdAndRemediationStatusIn(campaignId,
                List.of(RemediationStatus.PENDING, RemediationStatus.REMEDIATION_BLOCKED, RemediationStatus.DRIFT_DETECTED));
        CampaignStatus prev = campaign.getStatus();
        CampaignStatus next = unresolvedRemediation > 0 ? CampaignStatus.COMPLETED_PENDING_REMEDIATION : CampaignStatus.COMPLETED;
        campaign.setStatus(next);
        campaign.setCompletedAt(clock.instant());
        campaign.setSecurityRevision(campaign.getSecurityRevision() + 1);
        CertificationCampaignEntity saved = campaigns.save(campaign);

        recordHistory(saved.getId(), null, null, saved.getTenantId(), "CAMPAIGN_" + next.name(),
                prev.name(), next.name(), actor.getId(), actor.getUsername(),
                unresolvedRemediation > 0 ? "Completed with " + unresolvedRemediation + " unresolved remediations" : "All items reviewed and remediated",
                saved.getSecurityRevision());
        publishOutbox("iam.certification.campaign-completed", saved.getId(), saved.getTenantId(), next.name(), saved.getSecurityRevision(), actor.getId());
        return toCampaignResponse(saved);
    }

    @Transactional
    public int processScheduledAndOverdue(Instant overrideNow) {
        Instant now = overrideNow == null ? clock.instant() : overrideNow;
        if (!acquireSchedulerLease(now)) return 0;
        int processed = 0;
        try {
            for (CertificationCampaignEntity due : campaigns.findDueOverdue(CampaignStatus.ACTIVE, now, PageRequest.of(0, SCHEDULER_BATCH_SIZE))) {
                due.setStatus(CampaignStatus.OVERDUE);
                due.setSecurityRevision(due.getSecurityRevision() + 1);
                campaigns.save(due);
                for (CertificationItemEntity item : items.findByCampaignIdAndDecision(due.getId(), ReviewDecision.UNREVIEWED)) {
                    if (item.getOverdueProcessedAt() != null) continue;
                    item.setOverdueProcessedAt(now);
                    if (due.getOverduePolicy() == OverduePolicy.REVOKE_FAIL_CLOSED) {
                        item.setDecision(ReviewDecision.REVOKE);
                        item.setDecisionJustification("Overdue unreviewed access fail-closed revocation");
                        item.setDecidedAt(now);
                        item.setRemediationStatus(RemediationStatus.PENDING);
                        executeRemediation(item, due, null, now);
                    } else if (due.getOverduePolicy() == OverduePolicy.ESCALATE) {
                        item.setDecision(ReviewDecision.ESCALATE);
                        item.setDecisionJustification("Overdue unreviewed access escalated");
                        item.setDecidedAt(now);
                    }
                    items.save(item);
                }
                recordHistory(due.getId(), null, null, due.getTenantId(), "CAMPAIGN_OVERDUE",
                        CampaignStatus.ACTIVE.name(), CampaignStatus.OVERDUE.name(), null, "SYSTEM_SCHEDULER",
                        "Overdue policy applied: " + due.getOverduePolicy(), due.getSecurityRevision());
                processed++;
            }
            completeSchedulerLease(now, "COMPLETED");
        } catch (RuntimeException ex) {
            completeSchedulerLease(now, "FAILED");
            throw ex;
        }
        return processed;
    }

    @Transactional(readOnly = true)
    public CertificationDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        DelegationAuthorityEvaluator eval = new DelegationAuthorityEvaluator();
        return new CertificationDashboardResponse(
                countCamp(tenantId, CampaignStatus.ACTIVE),
                countCamp(tenantId, CampaignStatus.SCHEDULED),
                countCamp(tenantId, CampaignStatus.OVERDUE),
                countCamp(tenantId, CampaignStatus.COMPLETED_PENDING_REMEDIATION),
                countCamp(tenantId, CampaignStatus.COMPLETED),
                tenantId == null ? items.countByDecision(ReviewDecision.UNREVIEWED) : items.countByTenantIdAndDecision(tenantId, ReviewDecision.UNREVIEWED),
                tenantId == null ? items.countByRemediationStatus(RemediationStatus.PENDING) : items.countByTenantIdAndRemediationStatus(tenantId, RemediationStatus.PENDING),
                tenantId == null ? items.countByRemediationStatus(RemediationStatus.DRIFT_DETECTED) : items.countByTenantIdAndRemediationStatus(tenantId, RemediationStatus.DRIFT_DETECTED),
                false,
                eval.activationBlockers(false, false)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> listCampaigns(Long tenantId, CampaignStatus status, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        Page<CertificationCampaignEntity> result = campaigns.findFiltered(tenantId, status,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, this::toCampaignResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<CertificationItemResponse> listItems(long campaignId, ReviewDecision decision, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        CertificationCampaignEntity c = campaigns.findById(campaignId).orElseThrow(() -> new BadRequestException("Campaign not found"));
        authorizeReadScope(c.getTenantId(), actor);
        return PageResponse.of(items.findByCampaign(campaignId, decision,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE))), this::toItemResponse);
    }

    @Transactional(readOnly = true)
    public List<CertificationHistoryResponse> history(long campaignId, UserPrincipal actor) {
        requireEligibleActor(actor);
        CertificationCampaignEntity c = campaigns.findById(campaignId).orElseThrow(() -> new BadRequestException("Campaign not found"));
        authorizeReadScope(c.getTenantId(), actor);
        return history.findByCampaignIdOrderByCreatedAtDescIdDesc(campaignId).stream()
                .map(h -> new CertificationHistoryResponse(h.getId(), h.getCampaignId(), h.getItemId(),
                        h.getPrincipalId(), h.getTenantId(), h.getEventType(), h.getPreviousStatus(),
                        h.getNewStatus(), h.getActorId(), h.getActorUsername(), h.getDetails(),
                        h.getSecurityRevision(), h.getCreatedAt()))
                .toList();
    }

    private int captureSnapshots(CertificationCampaignEntity campaign, long defaultReviewerId, Long targetPrincipalId, Instant now) {
        int count = 0;
        for (RoleAssignmentEntity role : roleAssignments.findAll()) {
            if (role.getStatus() != AssignmentStatus.ACTIVE) continue;
            if (!matchesScope(campaign, role.getTenantId(), role.getPrincipalId(), targetPrincipalId)) continue;
            if (role.getPrincipalId().equals(defaultReviewerId)) continue;
            String digest = sha256("ROLE|" + role.getId() + "|" + role.getPrincipalId() + "|" + role.getCanonicalRole() + "|" + role.getStatus() + "|" + role.getSecurityRevision());
            items.save(CertificationItemEntity.builder()
                    .campaignId(campaign.getId()).principalId(role.getPrincipalId()).reviewerId(defaultReviewerId)
                    .tenantId(role.getTenantId()).itemType(CertItemType.ROLE_ASSIGNMENT).sourceRecordId(role.getId())
                    .canonicalIdentifier(role.getCanonicalRole()).inherited(false).privileged(role.getCanonicalRole().contains("ADMIN"))
                    .snapshotDigest(digest).snapshotCapturedAt(now).build());
            count++;
        }
        for (PermissionGrantEntity grant : permissionGrants.findAll()) {
            if (grant.getStatus() != AssignmentStatus.ACTIVE) continue;
            if (!matchesScope(campaign, grant.getTenantId(), grant.getPrincipalId(), targetPrincipalId)) continue;
            if (grant.getPrincipalId().equals(defaultReviewerId)) continue;
            boolean isProtected = isProtectedPermission(grant.getCanonicalPermission());
            String digest = sha256("PERM|" + grant.getId() + "|" + grant.getPrincipalId() + "|" + grant.getCanonicalPermission() + "|" + grant.getStatus() + "|" + grant.getSecurityRevision());
            items.save(CertificationItemEntity.builder()
                    .campaignId(campaign.getId()).principalId(grant.getPrincipalId()).reviewerId(defaultReviewerId)
                    .tenantId(grant.getTenantId()).itemType(CertItemType.DIRECT_PERMISSION).sourceRecordId(grant.getId())
                    .canonicalIdentifier(grant.getCanonicalPermission()).inherited(false).protectedPermission(isProtected)
                    .snapshotDigest(digest).snapshotCapturedAt(now).build());
            count++;
        }
        for (PrivilegedSessionEntity pam : pamSessions.findAll()) {
            if (pam.getStatus() != PamSessionStatus.ACTIVE) continue;
            if (!matchesScope(campaign, pam.getTenantId(), pam.getPrincipalId(), targetPrincipalId)) continue;
            if (pam.getPrincipalId().equals(defaultReviewerId)) continue;
            String digest = sha256("PAM|" + pam.getId() + "|" + pam.getPrincipalId() + "|" + pam.getCanonicalIdentifier() + "|" + pam.getStatus() + "|" + pam.getSecurityRevision());
            items.save(CertificationItemEntity.builder()
                    .campaignId(campaign.getId()).principalId(pam.getPrincipalId()).reviewerId(defaultReviewerId)
                    .tenantId(pam.getTenantId()).itemType(CertItemType.PRIVILEGED_ACCESS).sourceRecordId(pam.getId())
                    .canonicalIdentifier(pam.getCanonicalIdentifier()).privileged(true)
                    .snapshotDigest(digest).snapshotCapturedAt(now).build());
            count++;
        }
        return count;
    }

    private boolean matchesScope(CertificationCampaignEntity c, Long itemTenantId, Long itemPrincipalId, Long targetPrincipalId) {
        if (targetPrincipalId != null && !targetPrincipalId.equals(itemPrincipalId)) return false;
        if (c.getScopeType() == CertScopeType.PLATFORM) return itemTenantId == null;
        return Objects.equals(c.getTenantId(), itemTenantId);
    }

    private boolean hasSnapshotDrifted(CertificationItemEntity item) {
        if (item.getSourceRecordId() == null) return false;
        if (item.getItemType() == CertItemType.ROLE_ASSIGNMENT) {
            return roleAssignments.findById(item.getSourceRecordId())
                    .map(r -> !item.getSnapshotDigest().equals(sha256("ROLE|" + r.getId() + "|" + r.getPrincipalId() + "|" + r.getCanonicalRole() + "|" + r.getStatus() + "|" + r.getSecurityRevision())))
                    .orElse(true);
        }
        if (item.getItemType() == CertItemType.DIRECT_PERMISSION) {
            return permissionGrants.findById(item.getSourceRecordId())
                    .map(g -> !item.getSnapshotDigest().equals(sha256("PERM|" + g.getId() + "|" + g.getPrincipalId() + "|" + g.getCanonicalPermission() + "|" + g.getStatus() + "|" + g.getSecurityRevision())))
                    .orElse(true);
        }
        return false;
    }

    private void validateRetentionAllowed(CertificationItemEntity item, CertificationCampaignEntity campaign) {
        if (item.getRemediationStatus() == RemediationStatus.DRIFT_DETECTED) {
            throw new BadRequestException("Cannot retain access that drifted after snapshot creation");
        }
        if (item.isProtectedPermission()) {
            throw new AccessDeniedException("Protected permissions cannot be retained via standard certification without explicit governance authority");
        }
        List<SodRuleEntity> activeRules = sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, campaign.getTenantId());
        if (!activeRules.isEmpty()) {
            Set<String> activeRoles = new HashSet<>();
            roleAssignments.findByPrincipalIdOrderByIdAsc(item.getPrincipalId()).stream()
                    .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                    .forEach(a -> activeRoles.add(a.getCanonicalRole().toUpperCase(Locale.ROOT)));
            for (SodRuleEntity rule : activeRules) {
                if (rule.getEnforcementMode() == EnforcementMode.BLOCK
                        && activeRoles.contains(rule.getSubjectA().toUpperCase(Locale.ROOT))
                        && activeRoles.contains(rule.getSubjectB().toUpperCase(Locale.ROOT))) {
                    throw new BadRequestException("Retention blocked by Separation of Duties rule " + rule.getRuleCode());
                }
            }
        }
    }

    private void executeRemediation(CertificationItemEntity item, CertificationCampaignEntity campaign, UserPrincipal actor, Instant now) {
        String actorName = actor != null ? actor.getUsername() : "SYSTEM_CERT_SCHEDULER";
        if (item.getSourceRecordId() == null) {
            item.setRemediationStatus(RemediationStatus.REMEDIATION_BLOCKED);
            item.setRemediationNotes("No source record ID bound to certification item");
            return;
        }
        if (item.getItemType() == CertItemType.ROLE_ASSIGNMENT) {
            roleAssignments.findById(item.getSourceRecordId()).ifPresent(r -> {
                r.setStatus(AssignmentStatus.REVOKED);
                r.setRevokedAt(now);
                r.setSecurityRevision(r.getSecurityRevision() + 1);
                roleAssignments.save(r);
                assignmentAudit.save(AccessAssignmentAuditEntity.builder().targetType("ROLE").targetId(r.getId())
                        .principalId(r.getPrincipalId()).tenantId(r.getTenantId()).action("REVOKE")
                        .actor(actorName).details("Certification revocation (campaign " + campaign.getCampaignCode() + ")").createdAt(now).build());
            });
            item.setRemediationStatus(RemediationStatus.REMEDIATED);
            item.setRemediationNotes("Role assignment revoked");
            item.setRemediatedAt(now);
        } else if (item.getItemType() == CertItemType.DIRECT_PERMISSION) {
            permissionGrants.findById(item.getSourceRecordId()).ifPresent(g -> {
                g.setStatus(AssignmentStatus.REVOKED);
                g.setRevokedAt(now);
                g.setSecurityRevision(g.getSecurityRevision() + 1);
                permissionGrants.save(g);
                assignmentAudit.save(AccessAssignmentAuditEntity.builder().targetType("PERMISSION").targetId(g.getId())
                        .principalId(g.getPrincipalId()).tenantId(g.getTenantId()).action("REVOKE")
                        .actor(actorName).details("Certification revocation (campaign " + campaign.getCampaignCode() + ")").createdAt(now).build());
            });
            item.setRemediationStatus(RemediationStatus.REMEDIATED);
            item.setRemediationNotes("Permission grant revoked");
            item.setRemediatedAt(now);
        } else if (item.getItemType() == CertItemType.PRIVILEGED_ACCESS) {
            pamSessions.findById(item.getSourceRecordId()).ifPresent(s -> {
                s.setStatus(PamSessionStatus.REVOKED);
                s.setRevokedAt(now);
                s.setRevokedBy(actor != null ? actor.getId() : null);
                s.setRevocationReason("Certification revocation");
                s.setSecurityRevision(s.getSecurityRevision() + 1);
                pamSessions.save(s);
            });
            item.setRemediationStatus(RemediationStatus.REMEDIATED);
            item.setRemediationNotes("Privileged session revoked");
            item.setRemediatedAt(now);
        } else {
            item.setRemediationStatus(RemediationStatus.REMEDIATION_BLOCKED);
            item.setRemediationNotes("Inherited/temporal item requires parent role or temporal remediation");
        }
        publishOutbox("IAM_CERTIFICATION_REVOKED", item.getId(), item.getTenantId(), item.getRemediationStatus().name(), campaign.getSecurityRevision(), actor != null ? actor.getId() : 0L);
    }

    private boolean isProtectedPermission(String canonicalPermission) {
        return permissionRegistry.definitions().stream()
                .filter(p -> p.canonicalId().equalsIgnoreCase(canonicalPermission) || p.key().equalsIgnoreCase(canonicalPermission))
                .findFirst()
                .map(p -> !p.assignable() || !p.grantable())
                .orElse(false);
    }

    private boolean acquireSchedulerLease(Instant now) {
        ProcessingScheduledLockEntity lock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY)
                .orElseGet(() -> ProcessingScheduledLockEntity.builder().lockKey(SCHEDULER_LOCK_KEY)
                        .taskName("IAM Access Certification Processor").lastExecutionStatus("IDLE")
                        .missedExecutionsCount(0).updatedAt(now).build());
        if ("RUNNING".equals(lock.getLastExecutionStatus()) && lock.getLockExpiresAt() != null
                && lock.getLockExpiresAt().isAfter(now) && !instanceId.equals(lock.getLockedBy())) {
            return false;
        }
        lock.setLastExecutionStatus("RUNNING");
        lock.setLockedBy(instanceId);
        lock.setLastExecutionStart(now);
        lock.setLockExpiresAt(now.plus(LOCK_LEASE_DURATION));
        lock.setUpdatedAt(now);
        scheduledLocks.saveAndFlush(lock);
        return true;
    }

    private void completeSchedulerLease(Instant now, String status) {
        scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY).ifPresent(lock -> {
            lock.setLastExecutionStatus(status);
            lock.setLastExecutionEnd(now);
            lock.setLockExpiresAt(now);
            lock.setUpdatedAt(now);
            scheduledLocks.save(lock);
        });
    }

    private long countCamp(Long tenantId, CampaignStatus status) {
        return tenantId == null ? campaigns.countByStatus(status) : campaigns.countByTenantIdAndStatus(tenantId, status);
    }

    private User activeUser(Long id) {
        User u = users.findById(id).orElseThrow(() -> new BadRequestException("User was not found"));
        if (!u.isEnabled() || u.isDeleted()) throw new BadRequestException("User is not active");
        return u;
    }

    private void validateTenantMembership(Long tenantId, Long userId) {
        if (companyMembers.findByCompanyIdAndUserId(tenantId, userId).filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            throw new BadRequestException("Reviewer lacks active tenant membership");
        }
    }

    private boolean isScopeAdmin(CertScopeType scope, Long tenantId, UserPrincipal actor) {
        try { authorizeAdminScope(scope, tenantId, actor); return true; } catch (RuntimeException ex) { return false; }
    }

    private void authorizeAdminScope(CertScopeType scope, Long tenantId, UserPrincipal actor) {
        if (scope == CertScopeType.PLATFORM) { if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform certification governance is restricted"); }
        else { if (tenantId == null) throw new BadRequestException("Tenant ID is required"); tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN); }
    }

    private void authorizeReadScope(Long tenantId, UserPrincipal actor) {
        if (tenantId == null) { if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform certification visibility restricted"); }
        else tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN).contains(actor.getRole());
    }

    private void requireEligibleActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked() || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }

    private void checkVersion(long current, Long expected) {
        if (expected == null || expected < 0) throw new BadRequestException("Expected version is required");
        if (current != expected) throw new BadRequestException("Certification record version is stale; reload and retry");
    }

    private String normalize(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable", ex); }
    }

    private void recordHistory(Long campaignId, Long itemId, Long principalId, Long tenantId,
                               String type, String prev, String next, Long actorId, String actorName, String details, long rev) {
        history.save(CertificationHistoryEntity.builder().campaignId(campaignId).itemId(itemId).principalId(principalId)
                .tenantId(tenantId).eventType(type).previousStatus(prev).newStatus(next).actorId(actorId)
                .actorUsername(actorName).details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(rev).correlationId(MDC.get("correlationId")).createdAt(clock.instant()).build());
    }

    private void publishOutbox(String type, Long aggId, Long tenantId, String status, long rev, long actorId) {
        String payload = "{\"aggregateId\":" + aggId + ",\"tenantId\":" + (tenantId == null ? "null" : tenantId)
                + ",\"status\":\"" + status + "\",\"securityRevision\":" + rev + ",\"actorId\":" + actorId + "}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder().eventId(UUID.randomUUID().toString()).eventType(type)
                .aggregateType("IAM_ACCESS_CERTIFICATION").aggregateId(String.valueOf(aggId)).payloadJson(payload)
                .status("PENDING").createdAt(clock.instant()).build());
    }

    private CampaignResponse toCampaignResponse(CertificationCampaignEntity c) {
        long total = items.countByCampaignId(c.getId());
        long unreviewed = items.countByCampaignIdAndDecision(c.getId(), ReviewDecision.UNREVIEWED);
        long pendingRem = items.countByCampaignIdAndRemediationStatusIn(c.getId(),
                List.of(RemediationStatus.PENDING, RemediationStatus.REMEDIATION_BLOCKED, RemediationStatus.DRIFT_DETECTED));
        return new CampaignResponse(c.getId(), c.getCampaignCode(), c.getTitle(), c.getCampaignType(),
                c.getScopeType(), c.getTenantId(), c.getDepartment(), c.getWorkspace(), c.getStatus(),
                c.getScheduledStartAt(), c.getDueAt(), c.getCompletedAt(), c.getOverduePolicy(),
                c.getCreatedBy(), total, unreviewed, pendingRem, c.getSecurityRevision(), c.getVersion(), c.getCreatedAt());
    }

    private CertificationItemResponse toItemResponse(CertificationItemEntity i) {
        return new CertificationItemResponse(i.getId(), i.getCampaignId(), i.getPrincipalId(), i.getReviewerId(),
                i.getEscalatedToId(), i.getTenantId(), i.getItemType(), i.getSourceRecordId(),
                i.getCanonicalIdentifier(), i.isInherited(), i.getInheritedFromRole(),
                i.isProtectedPermission(), i.isPrivileged(), i.getSnapshotDigest(), i.getSnapshotCapturedAt(),
                i.getDecision(), i.getDecisionJustification(), i.getDecidedBy(), i.getDecidedAt(),
                i.getRemediationStatus(), i.getRemediationNotes(), i.getRemediatedAt(), i.getOverdueProcessedAt(), i.getVersion());
    }
}
