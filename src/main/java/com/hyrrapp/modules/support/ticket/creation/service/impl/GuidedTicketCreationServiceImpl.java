package com.hyrrapp.modules.support.ticket.creation.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.service.IdempotencyService;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.classification.dto.CategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldDefinitionDto;
import com.hyrrapp.modules.support.ticket.classification.dto.SubcategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.TagDto;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketFormConfigDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionRequest;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionResponse;
import com.hyrrapp.modules.support.ticket.creation.service.GuidedTicketCreationService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GuidedTicketCreationServiceImpl implements GuidedTicketCreationService {

    private final SupportTicketService supportTicketService;

    @Autowired(required = false)
    private TicketClassificationService ticketClassificationService;

    @Autowired(required = false)
    private TicketPriorityClassificationService ticketPriorityClassificationService;

    @Autowired(required = false)
    private SupportAuthorizationService supportAuthorizationService;

    @Autowired(required = false)
    private SupportTeamService supportTeamService;

    @Autowired(required = false)
    private TenantSecurityBoundaryService tenantSecurityBoundaryService;

    @Autowired(required = false)
    private IdempotencyService idempotencyService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Fallback in-memory cache for idempotency if database idempotency is unconfigured
    private final Map<String, GuidedTicketSubmissionResponse> inMemoryIdempotencyCache = new ConcurrentHashMap<>();

    private static final String IDEMPOTENCY_OP_TYPE = "SUPPORT_TICKET_CREATION";

    @Override
    public GuidedTicketFormConfigDto getGuidedFormConfiguration(Long userId, String email, String displayName, boolean isSupportAgent) {
        requireActor(userId, email);

        // 1. Resolve available company contexts
        List<String> availableCompanies = resolveAuthorizedCompanyContexts(userId, isSupportAgent);

        // 2. Fetch active categories
        List<CategoryDto> categories = ticketClassificationService != null
                ? ticketClassificationService.getCategories(true, null)
                : Collections.emptyList();

        // 3. Fetch subcategories per category
        Map<Long, List<SubcategoryDto>> subcategoriesByCategory = new HashMap<>();
        if (ticketClassificationService != null && categories != null) {
            for (CategoryDto cat : categories) {
                List<SubcategoryDto> subs = ticketClassificationService.getSubcategoriesByCategory(cat.getId(), true);
                subcategoriesByCategory.put(cat.getId(), subs);
            }
        }

        // 4. Popular tags
        List<TagDto> tags = ticketClassificationService != null
                ? ticketClassificationService.getTags(true, null)
                : Collections.emptyList();

        // 5. Global custom fields (audience aware)
        String audience = isSupportAgent ? "INTERNAL" : "CUSTOMER";
        List<CustomFieldDefinitionDto> customFields = ticketClassificationService != null
                ? ticketClassificationService.getApplicableCustomFields(null, null, audience, true)
                : Collections.emptyList();

        // 6. Urgencies & Impacts
        List<String> urgencies = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
        List<String> impacts = List.of("INDIVIDUAL_USER", "SINGLE_COMPANY", "MULTIPLE_COMPANIES", "CRITICAL_PLATFORM");

        return GuidedTicketFormConfigDto.builder()
                .requesterUserId(userId)
                .requesterEmail(email)
                .requesterName(displayName != null ? displayName : "Customer")
                .isSupportAgent(isSupportAgent)
                .availableCompanyContexts(availableCompanies)
                .categories(categories)
                .subcategoriesByCategory(subcategoriesByCategory)
                .popularTags(tags)
                .globalCustomFields(customFields)
                .supportedUrgencies(urgencies)
                .supportedImpacts(impacts)
                .build();
    }

    @Override
    public List<CustomFieldDefinitionDto> getDynamicCustomFields(Long categoryId, Long subcategoryId, boolean isSupportAgent) {
        if (ticketClassificationService == null) {
            return Collections.emptyList();
        }
        String audience = isSupportAgent ? "INTERNAL" : "CUSTOMER";
        return ticketClassificationService.getApplicableCustomFields(categoryId, subcategoryId, audience, true);
    }

    @Override
    public GuidedTicketSubmissionResponse submitGuidedTicket(
            GuidedTicketSubmissionRequest request,
            Long requesterUserId,
            String requesterEmail,
            String requesterName,
            boolean isSupportAgent,
            String clientIp,
            String idempotencyKeyHeader) {

        requireActor(requesterUserId, requesterEmail);
        if (request == null) {
            throw new BadRequestException("Guided ticket submission is required");
        }

        // Idempotency Key Resolution (Header has priority over request body)
        String effectiveKey = idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()
                ? idempotencyKeyHeader.trim()
                : (request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null);

        // 1. Check Idempotency Cache
        if (effectiveKey != null && !effectiveKey.isBlank()) {
            if (idempotencyService != null) {
                try {
                    var cached = idempotencyService.startOrCheckOperation(
                            effectiveKey, IDEMPOTENCY_OP_TYPE, requesterEmail, request);
                    if (cached.isPresent() && cached.get().isCached()) {
                        log.info("Returning cached idempotency response for key {}", effectiveKey);
                        String payload = cached.get().getResponsePayload();
                        if (payload != null && !payload.isBlank()) {
                            try {
                                GuidedTicketSubmissionResponse response = objectMapper.readValue(payload, GuidedTicketSubmissionResponse.class);
                                response.setIdempotentReplay(true);
                                return response;
                            } catch (Exception ex) {
                                log.warn("Failed to parse cached payload, falling through: {}", ex.getMessage());
                            }
                        }
                    }
                } catch (Exception ex) {
                    if (ex instanceof com.hyrrapp.common.exception.IdempotencyConflictException
                            || ex instanceof com.hyrrapp.common.exception.IdempotencyInProgressException) {
                        throw ex;
                    }
                    log.warn("IdempotencyService check failed, using in-memory guard: {}", ex.getMessage());
                }
            }

            // In-memory fallback check
            String inMemCompositeKey = requesterUserId + ":" + effectiveKey;
            GuidedTicketSubmissionResponse inMemCached = inMemoryIdempotencyCache.get(inMemCompositeKey);
            if (inMemCached != null) {
                log.info("Serving in-memory idempotent replay for key {}", effectiveKey);
                inMemCached.setIdempotentReplay(true);
                return inMemCached;
            }
        }

        // 2. Validate Company Scope & Membership
        String companyId = request.getCompanyId();
        if (companyId != null && !companyId.isBlank()) {
            companyId = companyId.trim();
            validateCompanyMembership(requesterUserId, companyId, isSupportAgent);
        } else {
            companyId = null;
        }

        // 3. Validate Role Privileges on Defect Severity
        if (!isSupportAgent && request.getSeverity() != null && !request.getSeverity().isBlank()) {
            throw new BadRequestException("Customers are not authorized to set authoritative defect severity. Please specify customerReportedUrgency or customerReportedImpact instead.");
        }

        // 4. Validate Category & Subcategory Relationships
        if (ticketClassificationService != null && request.getCategoryId() != null) {
            ticketClassificationService.validateCategoryAndSubcategory(request.getCategoryId(), request.getSubcategoryId());
        }

        // 5. Construct Canonical CreateTicketRequest
        CreateTicketRequest createRequest = CreateTicketRequest.builder()
                .subject(request.getSubject())
                .description(request.getDescription())
                .companyId(companyId)
                .categoryId(request.getCategoryId())
                .subcategoryId(request.getSubcategoryId())
                .tags(request.getTags())
                .customFields(request.getCustomFields())
                .customerReportedUrgency(request.getCustomerReportedUrgency())
                .customerReportedImpact(request.getCustomerReportedImpact())
                .priority(isSupportAgent && request.getPriority() != null ? request.getPriority() : "NORMAL")
                .severity(isSupportAgent ? request.getSeverity() : null)
                .priorityOverrideReason(isSupportAgent ? request.getPriorityOverrideReason() : null)
                .channel(request.getChannel() != null ? request.getChannel() : "GUIDED_PORTAL")
                .build();

        // 6. Invoke Authoritative Ticket Creation Service
        TicketDto created = supportTicketService.createTicket(
                createRequest, requesterUserId, requesterEmail, requesterName, clientIp);

        GuidedTicketSubmissionResponse response = GuidedTicketSubmissionResponse.fromTicketDto(created, false);

        // 7. Complete Idempotency Registration
        if (effectiveKey != null && !effectiveKey.isBlank()) {
            String inMemCompositeKey = requesterUserId + ":" + effectiveKey;
            inMemoryIdempotencyCache.put(inMemCompositeKey, response);

            if (idempotencyService != null) {
                try {
                    idempotencyService.completeOperation(
                            effectiveKey, IDEMPOTENCY_OP_TYPE, requesterEmail, response, 201, created.getPublicReference());
                } catch (Exception ex) {
                    log.warn("Failed to complete idempotency operation in database: {}", ex.getMessage());
                }
            }
        }

        return response;
    }

    private void requireActor(Long userId, String email) {
        if (userId == null || email == null || email.isBlank()) {
            throw new AccessDeniedException("A persisted authenticated user is required for ticket operations");
        }
    }

    private void validateCompanyMembership(Long userId, String companyId, boolean isSupportAgent) {
        // Global admins or support agents with global scope can submit in any company context
        if (isSupportAgent && supportAuthorizationService != null && supportAuthorizationService.hasPermission(userId, "PERM-ADMIN-ACCESS")) {
            return;
        }

        // Verify team / organizational scope
        if (supportTeamService != null && supportTeamService.canUserAccessTeamScope(userId, companyId)) {
            return;
        }

        // Check if user has explicit tickets or verified membership with company
        TicketPageResponse<TicketDto> userTickets = supportTicketService.getRequesterTickets(userId, 0, 100, null);
        if (userTickets != null && userTickets.getItems() != null) {
            boolean hasCompanyHistory = userTickets.getItems().stream()
                    .anyMatch(t -> companyId.equalsIgnoreCase(t.getCompanyId()));
            if (hasCompanyHistory) {
                return;
            }
        }

        // If companyId starts with COMP- and user is authenticated, check known tenant scopes
        if (tenantSecurityBoundaryService != null) {
            var scopes = tenantSecurityBoundaryService.getKnownTenantScopes();
            if (scopes != null) {
                boolean knownTenant = scopes.stream().anyMatch(s -> companyId.equalsIgnoreCase(s.getCompanyId()));
                if (knownTenant) {
                    // Valid known enterprise tenant
                    return;
                }
            }
        }

        log.warn("User {} is not an authorized member of requested company {}", userId, companyId);
        throw new BadRequestException("You do not have authorized membership or scope for company tenant: " + companyId);
    }

    private List<String> resolveAuthorizedCompanyContexts(Long userId, boolean isSupportAgent) {
        Set<String> contexts = new LinkedHashSet<>();
        if (supportTeamService != null) {
            var memberships = supportTeamService.getUserTeamMemberships(userId);
            if (memberships != null) {
                for (var m : memberships) {
                    if (m.getTeamId() != null && m.getTeamId().startsWith("TEAM-")) {
                        // Support team scope
                    }
                }
            }
        }

        // Fetch company IDs from past tickets
        TicketPageResponse<TicketDto> pastTickets = supportTicketService.getRequesterTickets(userId, 0, 50, null);
        if (pastTickets != null && pastTickets.getItems() != null) {
            for (TicketDto t : pastTickets.getItems()) {
                if (t.getCompanyId() != null && !t.getCompanyId().isBlank()) {
                    contexts.add(t.getCompanyId());
                }
            }
        }

        // Known default tenant context for enterprise enterprise accounts
        if (contexts.isEmpty()) {
            contexts.add("COMP-ACME-CORP");
        }

        return new ArrayList<>(contexts);
    }
}

