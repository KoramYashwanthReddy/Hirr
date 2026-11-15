package com.hyrrapp.modules.support.selfservice.portal.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.knowledge.dto.KnowledgeCategoryDto;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeApprovalRequestEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeCategoryEntity;
import com.hyrrapp.modules.support.knowledge.quality.dto.ArticleFeedbackDto;
import com.hyrrapp.modules.support.knowledge.quality.dto.SubmitArticleFeedbackRequest;
import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeArticleFeedbackEntity;
import com.hyrrapp.modules.support.knowledge.quality.repository.SupportKnowledgeArticleFeedbackRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeApprovalRequestRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRevisionRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeCategoryRepository;
import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeSearchEventEntity;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeSearchEventRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeContentSanitizer;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingFlowEntity;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingSessionEntity;
import com.hyrrapp.modules.support.selfservice.portal.dto.*;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceArticleMetadataEntity;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceEscalationEntity;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceSessionSnapshotEntity;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceArticleMetadataRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceEscalationRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceSessionSnapshotRepository;
import com.hyrrapp.modules.support.selfservice.portal.service.CustomerSelfServicePortalService;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingFlowRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerSelfServicePortalServiceImpl implements CustomerSelfServicePortalService {

    private final SupportKnowledgeArticleRepository articleRepository;
    private final SupportKnowledgeCategoryRepository categoryRepository;
    private final SupportKnowledgeArticleRevisionRepository revisionRepository;
    private final SupportKnowledgeApprovalRequestRepository approvalRequestRepository;
    private final SupportKnowledgeArticleFeedbackRepository feedbackRepository;
    private final KnowledgeSearchEventRepository searchEventRepository;
    private final KnowledgeContentSanitizer contentSanitizer;
    private final SupportTroubleshootingFlowRepository flowRepository;
    private final SupportTroubleshootingSessionRepository sessionRepository;
    private final SelfServiceArticleMetadataRepository metadataRepository;
    private final SelfServiceSessionSnapshotRepository sessionSnapshotRepository;
    private final SelfServiceEscalationRepository escalationRepository;
    private final SupportTicketService ticketService;
    private final ObjectMapper objectMapper;

    private static final int MAX_QUERY_LENGTH = 250;
    private static final int MAX_PAGE_SIZE = 50;

    private static final List<String> SUPPORTED_FEATURES = List.of(
            "ACCOUNT_ACCESS",
            "PROFILE_MANAGEMENT",
            "RESUME_DOCUMENTS",
            "JOB_SEARCH",
            "JOB_APPLICATIONS",
            "RECRUITMENT_WORKFLOWS",
            "COMPANY_MANAGEMENT",
            "COMPANY_VERIFICATION",
            "SUBSCRIPTION_BILLING",
            "INTERVIEW_SCHEDULING",
            "NOTIFICATIONS",
            "PRIVACY_SETTINGS",
            "SUPPORT_TROUBLESHOOTING"
    );

    private static final Pattern UNSAFE_SECRET_SOLICITATION_PATTERN = Pattern.compile(
            "(?i)(enter\\s+your\\s+password|share\\s+your\\s+password|paste\\s+your\\s+(api\\s+token|secret\\s+key|private\\s+key|access\\s+token|jwt)|send\\s+us\\s+your\\s+password|provide\\s+your\\s+mfa\\s+recovery\\s+key)"
    );

    private static final Pattern UNSAFE_SECURITY_BYPASS_PATTERN = Pattern.compile(
            "(?i)(disable\\s+mfa|turn\\s+off\\s+2fa|bypass\\s+authentication|disable\\s+sso\\s+verification|turn\\s+off\\s+tenant\\s+isolation|run\\s+as\\s+root)"
    );

    private static final Pattern SCRIPT_INJECTION_PATTERN = Pattern.compile(
            "(?i)(<script\\b|javascript:|onerror\\s*=|onload\\s*=)"
    );

    @Override
    @Transactional(readOnly = true)
    public SelfServiceCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/customer-self-service-knowledge-portal-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, SelfServiceCatalogDto.class);
            }
        } catch (Exception e) {
            log.error("Failed to read customer-self-service-knowledge-portal-catalog.json", e);
            return SelfServiceCatalogDto.builder()
                    .system("HirrApp Ultimate Enterprise Support System")
                    .phase(137)
                    .module(Map.of("moduleNumber", 137, "title", "Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting"))
                    .governance(Map.of())
                    .capabilities(List.of())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SelfServicePortalHomeDto getPortalHome(SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        Map<String, SelfServiceArticleMetadataEntity> metadataMap = loadAllMetadataMap();

        List<SupportKnowledgeArticleEntity> authorizedArticles = articleRepository.findAll().stream()
                .filter(a -> isArticleAuthorizedForSelfService(a, metadataMap.get(a.getArticleId()), safeAuth))
                .collect(Collectors.toList());

        List<KnowledgeCategoryDto> categories = buildAuthorizedCategories(authorizedArticles, safeAuth);

        List<SelfServiceArticleDetailDto> allDtos = authorizedArticles.stream()
                .map(a -> mapArticleToDetailDto(a, metadataMap.get(a.getArticleId()), 1.0, "DETERMINISTIC_METADATA", List.of()))
                .collect(Collectors.toList());

        // Rank featured articles by validated helpfulness and freshness (never raw views alone)
        List<SelfServiceArticleDetailDto> featured = allDtos.stream()
                .sorted(Comparator.comparingDouble(this::computeFeaturedScore).reversed())
                .limit(6)
                .collect(Collectors.toList());

        List<SelfServiceArticleDetailDto> recentlyUpdated = allDtos.stream()
                .sorted(Comparator.comparing(
                        (SelfServiceArticleDetailDto d) -> d.getUpdatedAt() != null ? d.getUpdatedAt() : LocalDateTime.MIN
                ).reversed())
                .limit(6)
                .collect(Collectors.toList());

        List<TroubleshootingFlowDto> flows = getAuthorizedTroubleshootingFlows(null, safeAuth);

        return SelfServicePortalHomeDto.builder()
                .userRole(safeAuth.getUserRole())
                .companyId(safeAuth.getCompanyId())
                .authenticated(safeAuth.isAuthenticated())
                .totalAuthorizedArticles(authorizedArticles.size())
                .categories(categories)
                .featuredArticles(featured)
                .recentlyUpdatedArticles(recentlyUpdated)
                .guidedTroubleshootingFlows(flows)
                .supportedFeatures(SUPPORTED_FEATURES)
                .build();
    }

    @Override
    @Transactional
    public SelfServiceSearchResponseDto searchArticles(
            String query,
            String category,
            String tag,
            String audience,
            int page,
            int size,
            SelfServiceAuthContext auth
    ) {
        long startNs = System.nanoTime();
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);

        String cleanQuery = query != null ? query.trim() : "";
        if (cleanQuery.length() > MAX_QUERY_LENGTH) {
            throw new BadRequestException("Search query cannot exceed " + MAX_QUERY_LENGTH + " characters");
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));

        Map<String, SelfServiceArticleMetadataEntity> metadataMap = loadAllMetadataMap();

        // 1. Permission-aware filter (INV-SSP-01)
        List<SupportKnowledgeArticleEntity> candidates = articleRepository.findAll().stream()
                .filter(a -> isArticleAuthorizedForSelfService(a, metadataMap.get(a.getArticleId()), safeAuth))
                .filter(a -> matchesCategoryFilter(a, category))
                .filter(a -> matchesTagFilter(a, tag))
                .filter(a -> matchesAudienceFilter(metadataMap.get(a.getArticleId()), audience))
                .collect(Collectors.toList());

        // 2. Multi-signal relevance ranking (INV-SSP-06)
        List<SelfServiceArticleDetailDto> scoredResults = new ArrayList<>();
        String normalizedQuery = cleanQuery.toLowerCase(Locale.ROOT);
        List<String> queryTokens = Arrays.stream(normalizedQuery.split("\\s+"))
                .filter(t -> t.length() >= 2)
                .collect(Collectors.toList());

        for (SupportKnowledgeArticleEntity article : candidates) {
            SelfServiceArticleMetadataEntity meta = metadataMap.get(article.getArticleId());
            double score = computeMultiSignalSearchScore(article, meta, normalizedQuery, queryTokens, category, tag);
            if (cleanQuery.isBlank() || score > 0.0) {
                scoredResults.add(mapArticleToDetailDto(
                        article,
                        meta,
                        Math.round(score * 1000.0) / 1000.0,
                        cleanQuery.isBlank() ? "DETERMINISTIC_METADATA" : "FULL_TEXT_RANKED",
                        List.of()
                ));
            }
        }

        scoredResults.sort(Comparator.comparingDouble(SelfServiceArticleDetailDto::getRelevanceScore).reversed()
                .thenComparing(d -> d.getUpdatedAt() != null ? d.getUpdatedAt() : LocalDateTime.MIN, Comparator.reverseOrder()));

        long totalResults = scoredResults.size();
        int totalPages = (int) Math.ceil((double) totalResults / safeSize);
        int fromIndex = Math.min(safePage * safeSize, scoredResults.size());
        int toIndex = Math.min(fromIndex + safeSize, scoredResults.size());
        List<SelfServiceArticleDetailDto> paged = scoredResults.subList(fromIndex, toIndex);

        // 3. Record search telemetry for zero-result & effectiveness tracking (INV-SSP-08)
        if (!cleanQuery.isBlank() && !safeAuth.isAuditor()) {
            long elapsedMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            recordSearchEvent(cleanQuery, safeAuth, paged.size(), paged.isEmpty() ? null : paged.get(0).getArticleId(), elapsedMs);
        }

        String emptyGuidance = null;
        List<String> suggestedCategories = List.of();
        if (paged.isEmpty()) {
            emptyGuidance = "No approved self-service articles matched your search criteria. Try broadening your keywords, browsing one of the suggested categories below, running a Guided Troubleshooting flow, or escalating your issue to Support.";
            suggestedCategories = candidates.stream()
                    .map(SupportKnowledgeArticleEntity::getPrimaryCategory)
                    .filter(Objects::nonNull)
                    .distinct()
                    .limit(5)
                    .collect(Collectors.toList());
        }

        return SelfServiceSearchResponseDto.builder()
                .query(cleanQuery)
                .category(category)
                .tag(tag)
                .audience(audience)
                .page(safePage)
                .size(safeSize)
                .totalResults(totalResults)
                .totalPages(totalPages)
                .aiAssisted(false)
                .rankingStrategy("MULTI_SIGNAL_TITLE_SUMMARY_BODY_TAGS_FRESHNESS_HELPFULNESS")
                .emptyResultGuidance(emptyGuidance)
                .suggestedCategories(suggestedCategories)
                .results(paged)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SelfServiceArticleDetailDto getArticleDetail(String identifier, SelfServiceAuthContext auth) {
        if (identifier == null || identifier.isBlank()) {
            throw new BadRequestException("Article identifier is required");
        }
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);

        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(identifier.trim())
                .or(() -> articleRepository.findBySlug(identifier.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "identifier", identifier));

        SelfServiceArticleMetadataEntity meta = metadataRepository.findByArticleId(article.getArticleId()).orElse(null);

        if (!isArticleAuthorizedForSelfService(article, meta, safeAuth)) {
            throw new AccessDeniedException("You are not authorized to access knowledge article " + identifier);
        }

        List<SelfServiceArticleDetailDto> related = getRelatedArticles(article.getArticleId(), safeAuth);
        return mapArticleToDetailDto(article, meta, 1.0, "DETERMINISTIC_METADATA", related);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SelfServiceArticleDetailDto> getRelatedArticles(String articleId, SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        SupportKnowledgeArticleEntity source = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));
        SelfServiceArticleMetadataEntity sourceMeta = metadataRepository.findByArticleId(articleId).orElse(null);

        if (!isArticleAuthorizedForSelfService(source, sourceMeta, safeAuth)) {
            throw new AccessDeniedException("You are not authorized to view related articles for " + articleId);
        }

        Map<String, SelfServiceArticleMetadataEntity> metadataMap = loadAllMetadataMap();
        Set<String> explicitRelatedIds = parseCsvSet(sourceMeta != null ? sourceMeta.getRelatedArticleIdsCsv() : null);
        Set<String> sourceTags = parseCsvSet(source.getTagsCsv());
        String sourceFeature = sourceMeta != null ? sourceMeta.getSupportedFeature() : null;

        List<SelfServiceArticleDetailDto> related = new ArrayList<>();
        for (SupportKnowledgeArticleEntity candidate : articleRepository.findAll()) {
            if (candidate.getArticleId().equalsIgnoreCase(source.getArticleId())) {
                continue;
            }
            SelfServiceArticleMetadataEntity candMeta = metadataMap.get(candidate.getArticleId());
            // Enforce strict visibility, role, and tenant isolation on related articles (INV-SSP-01, INV-SSP-07)
            if (!isArticleAuthorizedForSelfService(candidate, candMeta, safeAuth)) {
                continue;
            }

            double relScore = 0.0;
            if (explicitRelatedIds.contains(candidate.getArticleId())) {
                relScore += 0.60;
            }
            if (source.getPrimaryCategory() != null && source.getPrimaryCategory().equalsIgnoreCase(candidate.getPrimaryCategory())) {
                relScore += 0.25;
            }
            if (sourceFeature != null && candMeta != null && sourceFeature.equalsIgnoreCase(candMeta.getSupportedFeature())) {
                relScore += 0.25;
            }
            Set<String> candTags = parseCsvSet(candidate.getTagsCsv());
            long sharedTags = candTags.stream().filter(sourceTags::contains).count();
            if (sharedTags > 0) {
                relScore += Math.min(0.20, sharedTags * 0.10);
            }

            if (relScore > 0.0) {
                related.add(mapArticleToDetailDto(
                        candidate,
                        candMeta,
                        Math.round(relScore * 1000.0) / 1000.0,
                        "DETERMINISTIC_METADATA",
                        List.of()
                ));
            }
        }

        related.sort(Comparator.comparingDouble(SelfServiceArticleDetailDto::getRelevanceScore).reversed());
        return related.stream().limit(5).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SelfServiceContextualHelpDto getContextualHelp(String featureContext, SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        String cleanContext = (featureContext != null && !featureContext.isBlank())
                ? featureContext.trim().toUpperCase(Locale.ROOT)
                : "SUPPORT_TROUBLESHOOTING";

        Map<String, SelfServiceArticleMetadataEntity> metadataMap = loadAllMetadataMap();

        List<SelfServiceArticleDetailDto> matchingArticles = articleRepository.findAll().stream()
                .filter(a -> isArticleAuthorizedForSelfService(a, metadataMap.get(a.getArticleId()), safeAuth))
                .filter(a -> matchesFeatureContext(a, metadataMap.get(a.getArticleId()), cleanContext))
                .map(a -> mapArticleToDetailDto(a, metadataMap.get(a.getArticleId()), 1.0, "DETERMINISTIC_METADATA", List.of()))
                .sorted(Comparator.comparingDouble(this::computeFeaturedScore).reversed())
                .limit(6)
                .collect(Collectors.toList());

        List<TroubleshootingFlowDto> matchingFlows = getAuthorizedTroubleshootingFlows(cleanContext, safeAuth);

        return SelfServiceContextualHelpDto.builder()
                .featureContext(cleanContext)
                .userRole(safeAuth.getUserRole())
                .companyId(safeAuth.getCompanyId())
                .recommendationBasis("DETERMINISTIC_METADATA")
                .articles(matchingArticles)
                .troubleshootingFlows(matchingFlows)
                .supportCenterRoute("/app/self-service-portal/index.html?context=" + cleanContext)
                .build();
    }

    @Override
    @Transactional
    public ArticleFeedbackDto submitArticleFeedback(
            String articleId,
            SubmitArticleFeedbackRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (request == null || request.getHelpful() == null) {
            throw new BadRequestException("Helpfulness rating (helpful: true/false) is required");
        }

        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));
        SelfServiceArticleMetadataEntity meta = metadataRepository.findByArticleId(articleId).orElse(null);

        if (!isArticleAuthorizedForSelfService(article, meta, safeAuth)) {
            throw new AccessDeniedException("You are not authorized to submit feedback for article " + articleId);
        }

        String cleanComment = request.getComment() != null
                ? contentSanitizer.sanitizePlainText(request.getComment())
                : null;
        String cleanCategory = (request.getCategory() != null && !request.getCategory().isBlank())
                ? request.getCategory().trim().toUpperCase(Locale.ROOT)
                : (Boolean.TRUE.equals(request.getHelpful()) ? "ACCURATE_AND_CLEAR" : "NEEDS_CLARIFICATION");

        // Deduplicate feedback per authenticated user and article (INV-SSP-08)
        SupportKnowledgeArticleFeedbackEntity entity = null;
        if (safeAuth.getUserId() != null) {
            entity = feedbackRepository.findByArticleIdAndUserId(articleId, safeAuth.getUserId()).orElse(null);
        }

        if (entity != null) {
            entity.setHelpful(Boolean.TRUE.equals(request.getHelpful()));
            entity.setFeedbackCategory(cleanCategory);
            entity.setCommentText(cleanComment);
            entity.setRevisionNumber(article.getVersion() != null ? article.getVersion().intValue() : 1);
        } else {
            entity = SupportKnowledgeArticleFeedbackEntity.builder()
                    .feedbackId("FB-SSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .articleId(articleId)
                    .revisionNumber(article.getVersion() != null ? article.getVersion().intValue() : 1)
                    .userId(safeAuth.getUserId())
                    .userEmail(safeAuth.getUserEmail())
                    .userRole(safeAuth.getUserRole())
                    .companyId(safeAuth.getCompanyId())
                    .isHelpful(Boolean.TRUE.equals(request.getHelpful()))
                    .feedbackCategory(cleanCategory)
                    .commentText(cleanComment)
                    .reviewStatus("NEW")
                    .clientIp(clientIp != null ? clientIp : "127.0.0.1")
                    .build();
        }

        SupportKnowledgeArticleFeedbackEntity saved = feedbackRepository.save(entity);
        return ArticleFeedbackDto.builder()
                .feedbackId(saved.getFeedbackId())
                .articleId(saved.getArticleId())
                .articleTitle(article.getTitle())
                .revisionNumber(saved.getRevisionNumber())
                .userId(saved.getUserId())
                .userEmail(saved.getUserEmail())
                .userRole(saved.getUserRole())
                .companyId(saved.getCompanyId())
                .isHelpful(saved.isHelpful())
                .feedbackCategory(saved.getFeedbackCategory())
                .commentText(saved.getCommentText())
                .reviewStatus(saved.getReviewStatus())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    public TroubleshootingValidationResultDto validateFlowSafety(TroubleshootingFlowDto flow) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (flow == null) {
            return TroubleshootingValidationResultDto.builder()
                    .valid(false)
                    .errors(List.of("Troubleshooting flow definition is required"))
                    .warnings(warnings)
                    .totalNodes(0)
                    .terminalNodes(0)
                    .build();
        }

        if (flow.getFlowId() == null || flow.getFlowId().isBlank()) {
            errors.add("Flow ID is required");
        }
        if (flow.getTitle() == null || flow.getTitle().isBlank()) {
            errors.add("Flow title is required");
        }
        if (flow.getEntryNodeId() == null || flow.getEntryNodeId().isBlank()) {
            errors.add("Entry node ID is required");
        }

        List<TroubleshootingNodeDto> nodes = flow.getNodes() != null ? flow.getNodes() : List.of();
        if (nodes.isEmpty()) {
            errors.add("Flow must contain at least one diagnostic node");
        }

        int terminalNodes = 0;
        Set<String> nodeIds = new HashSet<>();
        for (TroubleshootingNodeDto node : nodes) {
            if (node.getNodeId() == null || node.getNodeId().isBlank()) {
                errors.add("Every troubleshooting node must have a non-empty nodeId");
                continue;
            }
            if (!nodeIds.add(node.getNodeId())) {
                errors.add("Duplicate nodeId detected: " + node.getNodeId());
            }
            if (node.isTerminal() || "RESOLVED".equalsIgnoreCase(node.getNodeType()) || "ESCALATION".equalsIgnoreCase(node.getNodeType())) {
                terminalNodes++;
            }

            String combinedText = ((node.getTitle() != null ? node.getTitle() : "") + " "
                    + (node.getDiagnosticQuestion() != null ? node.getDiagnosticQuestion() : "") + " "
                    + (node.getInstructionContent() != null ? node.getInstructionContent() : "")).trim();

            if (UNSAFE_SECRET_SOLICITATION_PATTERN.matcher(combinedText).find()) {
                errors.add("Safety violation in node '" + node.getNodeId() + "': Troubleshooting steps must never ask users for passwords, API tokens, or secret keys (INV-SSP-03)");
            }
            if (UNSAFE_SECURITY_BYPASS_PATTERN.matcher(combinedText).find()) {
                errors.add("Safety violation in node '" + node.getNodeId() + "': Troubleshooting steps must never instruct users to disable MFA, 2FA, or security controls (INV-SSP-03)");
            }
            if (SCRIPT_INJECTION_PATTERN.matcher(combinedText).find()) {
                errors.add("Security violation in node '" + node.getNodeId() + "':Executable scripts or event handlers are prohibited in troubleshooting nodes (INV-SSP-03)");
            }
        }

        if (!nodes.isEmpty() && flow.getEntryNodeId() != null && !nodeIds.contains(flow.getEntryNodeId())) {
            errors.add("Entry node '" + flow.getEntryNodeId() + "' does not exist in flow nodes");
        }
        if (!nodes.isEmpty() && terminalNodes == 0) {
            errors.add("Flow must contain at least one terminal resolution or escalation node");
        }

        return TroubleshootingValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .totalNodes(nodes.size())
                .terminalNodes(terminalNodes)
                .build();
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto startVersionPinnedSession(
            StartTroubleshootingSessionRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (request == null || request.getFlowId() == null || request.getFlowId().isBlank()) {
            throw new BadRequestException("Flow ID is required to start a guided troubleshooting session");
        }

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(request.getFlowId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", request.getFlowId()));

        if (!"PUBLISHED".equalsIgnoreCase(flow.getLifecycleState()) && !safeAuth.isSupportStaff() && !safeAuth.isContentAdmin()) {
            throw new BadRequestException("Troubleshooting flow '" + flow.getFlowId() + "' is not published");
        }

        if (!isFlowAuthorizedForUser(flow, safeAuth)) {
            throw new AccessDeniedException("You are not authorized to start troubleshooting flow " + flow.getFlowId());
        }

        List<TroubleshootingNodeDto> nodes = deserializeNodes(flow.getNodesJson());
        TroubleshootingFlowDto flowDto = TroubleshootingFlowDto.builder()
                .flowId(flow.getFlowId())
                .title(flow.getTitle())
                .entryNodeId(flow.getEntryNodeId())
                .nodes(nodes)
                .build();

        TroubleshootingValidationResultDto safetyCheck = validateFlowSafety(flowDto);
        if (!safetyCheck.isValid()) {
            throw new BadRequestException("Cannot start unsafe troubleshooting flow: " + String.join("; ", safetyCheck.getErrors()));
        }

        TroubleshootingNodeDto entryNode = findNodeById(nodes, flow.getEntryNodeId());
        if (entryNode == null) {
            throw new BadRequestException("Entry node " + flow.getEntryNodeId() + " not found in flow " + flow.getFlowId());
        }

        String sessionId = "SESS-SSP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();

        List<Map<String, Object>> initialHistory = new ArrayList<>();
        Map<String, Object> step0 = new LinkedHashMap<>();
        step0.put("stepIndex", 0);
        step0.put("nodeId", entryNode.getNodeId());
        step0.put("title", entryNode.getTitle());
        step0.put("nodeType", entryNode.getNodeType());
        step0.put("flowVersion", flow.getFlowVersion());
        step0.put("timestamp", now.toString());
        initialHistory.add(step0);

        String resolvedCompanyId = safeAuth.getCompanyId() != null ? safeAuth.getCompanyId() : request.getCompanyId();

        SupportTroubleshootingSessionEntity session = SupportTroubleshootingSessionEntity.builder()
                .sessionId(sessionId)
                .flowId(flow.getFlowId())
                .flowVersion(flow.getFlowVersion())
                .userId(safeAuth.getUserId())
                .userEmail(safeAuth.getUserEmail())
                .companyId(resolvedCompanyId)
                .currentNodeId(entryNode.getNodeId())
                .sessionStatus("ACTIVE")
                .stepsCompleted(0)
                .historyJson(serializeHistory(initialHistory))
                .startedAt(now)
                .lastActivityAt(now)
                .build();

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);

        // Pin the exact flow version and nodes JSON snapshot for this session (INV-SSP-03)
        SelfServiceSessionSnapshotEntity snapshot = SelfServiceSessionSnapshotEntity.builder()
                .sessionId(sessionId)
                .flowId(flow.getFlowId())
                .flowVersion(flow.getFlowVersion())
                .nodesSnapshotJson(flow.getNodesJson())
                .preconditionsText(flow.getTitle())
                .completionCriteriaText(flow.getApplicableContext())
                .build();
        sessionSnapshotRepository.save(snapshot);

        return mapPinnedSessionToDto(saved, flow.getTitle(), snapshot.getFlowVersion(), entryNode);
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingSessionDto getVersionPinnedSession(String sessionId, SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, safeAuth);

        PinnedFlowDefinition pinned = resolvePinnedFlow(session);
        TroubleshootingNodeDto currentNode = findNodeById(pinned.nodes(), session.getCurrentNodeId());
        return mapPinnedSessionToDto(session, pinned.flowTitle(), pinned.flowVersion(), currentNode);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto submitVersionPinnedAnswer(
            String sessionId,
            SubmitSessionAnswerRequest request,
            SelfServiceAuthContext auth
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, safeAuth);

        if (!"ACTIVE".equalsIgnoreCase(session.getSessionStatus())) {
            throw new BadRequestException("Troubleshooting session " + sessionId + " is not active (status: " + session.getSessionStatus() + ")");
        }

        // Always evaluate against the version-pinned nodes snapshot (INV-SSP-03)
        PinnedFlowDefinition pinned = resolvePinnedFlow(session);
        TroubleshootingNodeDto currentNode = findNodeById(pinned.nodes(), session.getCurrentNodeId());
        if (currentNode == null) {
            throw new BadRequestException("Current node " + session.getCurrentNodeId() + " not found in pinned session snapshot");
        }
        if (currentNode.isTerminal()) {
            throw new BadRequestException("Current node " + currentNode.getNodeId() + " is already a terminal node");
        }

        TroubleshootingOptionDto selectedOption = null;
        if (currentNode.getOptions() != null && request != null && request.getOptionKey() != null) {
            for (TroubleshootingOptionDto opt : currentNode.getOptions()) {
                if (opt.getOptionKey().equalsIgnoreCase(request.getOptionKey().trim())) {
                    selectedOption = opt;
                    break;
                }
            }
        }

        if (selectedOption == null) {
            throw new BadRequestException("Invalid option key '" + (request != null ? request.getOptionKey() : null) + "' for node " + currentNode.getNodeId());
        }

        TroubleshootingNodeDto nextNode = findNodeById(pinned.nodes(), selectedOption.getTargetNodeId());
        if (nextNode == null) {
            throw new BadRequestException("Target node '" + selectedOption.getTargetNodeId() + "' does not exist in pinned flow version " + pinned.flowVersion());
        }

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> history = deserializeHistory(session.getHistoryJson());
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("stepIndex", session.getStepsCompleted() + 1);
        entry.put("nodeId", currentNode.getNodeId());
        entry.put("nodeTitle", currentNode.getTitle());
        entry.put("selectedOptionKey", selectedOption.getOptionKey());
        entry.put("selectedOptionLabel", selectedOption.getLabel());
        entry.put("notes", request.getNotes() != null ? contentSanitizer.sanitizePlainText(request.getNotes()) : null);
        entry.put("flowVersion", pinned.flowVersion());
        entry.put("timestamp", now.toString());
        history.add(entry);

        session.setCurrentNodeId(nextNode.getNodeId());
        session.setStepsCompleted(session.getStepsCompleted() + 1);
        session.setHistoryJson(serializeHistory(history));
        session.setLastActivityAt(now);

        if (nextNode.isTerminal() || "RESOLVED".equalsIgnoreCase(nextNode.getNodeType()) || "ESCALATION".equalsIgnoreCase(nextNode.getNodeType())) {
            if ("RESOLVED".equalsIgnoreCase(nextNode.getNodeType()) || "RESOLVED".equalsIgnoreCase(nextNode.getTerminalOutcome())) {
                session.setSessionStatus("COMPLETED");
                session.setFinalOutcome("RESOLVED");
                session.setCompletedAt(now);
            } else if ("ESCALATION".equalsIgnoreCase(nextNode.getNodeType()) || "ESCALATED".equalsIgnoreCase(nextNode.getTerminalOutcome())) {
                session.setSessionStatus("ESCALATED");
                session.setFinalOutcome("NOT_RESOLVED");
                session.setCompletedAt(now);
            } else if (nextNode.getTerminalOutcome() != null) {
                session.setSessionStatus("COMPLETED");
                session.setFinalOutcome(nextNode.getTerminalOutcome());
                session.setCompletedAt(now);
            }
        }

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        return mapPinnedSessionToDto(saved, pinned.flowTitle(), pinned.flowVersion(), nextNode);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto recordSessionResolution(
            String sessionId,
            RecordResolutionRequest request,
            SelfServiceAuthContext auth
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, safeAuth);

        LocalDateTime now = LocalDateTime.now();
        if (request != null && Boolean.TRUE.equals(request.getResolved())) {
            session.setFinalOutcome("RESOLVED");
            session.setSessionStatus("COMPLETED");
            session.setCompletedAt(now);
        } else {
            session.setFinalOutcome("NOT_RESOLVED");
        }
        session.setLastActivityAt(now);

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        PinnedFlowDefinition pinned = resolvePinnedFlow(saved);
        TroubleshootingNodeDto currentNode = findNodeById(pinned.nodes(), saved.getCurrentNodeId());
        return mapPinnedSessionToDto(saved, pinned.flowTitle(), pinned.flowVersion(), currentNode);
    }

    @Override
    @Transactional
    public SelfServiceEscalationResponseDto escalateToSupportTicket(
            SelfServiceEscalationRequest request,
            SelfServiceAuthContext auth,
            String clientIp
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to escalate an issue to a support ticket");
        }
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new BadRequestException("Idempotency key is required to prevent duplicate ticket escalations");
        }
        if (request.getSelectedCategory() == null || request.getSelectedCategory().isBlank()) {
            throw new BadRequestException("Selected issue category is required");
        }
        if (request.getConciseProblemSummary() == null || request.getConciseProblemSummary().trim().length() < 5) {
            throw new BadRequestException("A concise problem summary (at least 5 characters) is required");
        }

        String idempotencyKey = request.getIdempotencyKey().trim();

        // 1. Check idempotency key first (INV-SSP-05)
        Optional<SelfServiceEscalationEntity> existingOpt = escalationRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            SelfServiceEscalationEntity existing = existingOpt.get();
            if (!Objects.equals(existing.getUserId(), safeAuth.getUserId()) && !safeAuth.isSupportStaff()) {
                throw new AccessDeniedException("Idempotency key belongs to another user principal");
            }
            return mapEscalationToDto(existing, true, "OPEN", normalizeUrgency(request.getCustomerReportedUrgency()));
        }

        // 2. If a troubleshooting session is linked, verify ownership and extract session context (INV-SSP-04)
        SupportTroubleshootingSessionEntity linkedSession = null;
        String flowId = null;
        Integer flowVersion = null;
        Map<String, String> extractedAnswers = new LinkedHashMap<>();
        if (request.getTroubleshootingAnswers() != null) {
            extractedAnswers.putAll(request.getTroubleshootingAnswers());
        }

        if (request.getTroubleshootingSessionId() != null && !request.getTroubleshootingSessionId().isBlank()) {
            linkedSession = sessionRepository.findBySessionId(request.getTroubleshootingSessionId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", request.getTroubleshootingSessionId()));
            verifySessionOwnership(linkedSession, safeAuth);

            // Check if this troubleshooting session was already escalated
            Optional<SelfServiceEscalationEntity> existingBySession =
                    escalationRepository.findByTroubleshootingSessionIdAndUserId(linkedSession.getSessionId(), safeAuth.getUserId());
            if (existingBySession.isPresent()) {
                return mapEscalationToDto(existingBySession.get(), true, "OPEN", normalizeUrgency(request.getCustomerReportedUrgency()));
            }

            flowId = linkedSession.getFlowId();
            flowVersion = linkedSession.getFlowVersion();

            List<Map<String, Object>> history = deserializeHistory(linkedSession.getHistoryJson());
            for (Map<String, Object> step : history) {
                Object nodeId = step.get("nodeId");
                Object label = step.get("selectedOptionLabel");
                if (nodeId != null && label != null) {
                    extractedAnswers.putIfAbsent(String.valueOf(nodeId), String.valueOf(label));
                }
            }
        }

        List<String> viewedArticles = request.getViewedArticleIds() != null
                ? request.getViewedArticleIds().stream().filter(Objects::nonNull).map(String::trim).filter(s -> !s.isEmpty()).distinct().collect(Collectors.toList())
                : List.of();

        String cleanSummary = contentSanitizer.sanitizePlainText(request.getConciseProblemSummary().trim());
        String cleanSteps = request.getStepsAttempted() != null ? contentSanitizer.sanitizePlainText(request.getStepsAttempted().trim()) : "";
        String cleanObservations = request.getConfirmedObservations() != null ? contentSanitizer.sanitizePlainText(request.getConfirmedObservations().trim()) : "";
        String cleanCategory = request.getSelectedCategory().trim().toUpperCase(Locale.ROOT);
        String cleanFeature = (request.getFeatureContext() != null && !request.getFeatureContext().isBlank())
                ? request.getFeatureContext().trim().toUpperCase(Locale.ROOT)
                : "SUPPORT_TROUBLESHOOTING";
        String cleanOutcome = (request.getUserConfirmedOutcome() != null && !request.getUserConfirmedOutcome().isBlank())
                ? request.getUserConfirmedOutcome().trim().toUpperCase(Locale.ROOT)
                : "UNRESOLVED";
        String priority = normalizeUrgency(request.getCustomerReportedUrgency());

        // 3. Build structured ticket description preserving all self-service context (INV-SSP-04)
        StringBuilder desc = new StringBuilder();
        desc.append("Customer escalated an unresolved issue from the HirrApp Self-Service Portal.\n\n");
        desc.append("Problem Summary: ").append(cleanSummary).append("\n");
        desc.append("Selected Category: ").append(cleanCategory).append("\n");
        desc.append("Feature Context: ").append(cleanFeature).append("\n");
        desc.append("User-Confirmed Self-Service Outcome: ").append(cleanOutcome).append("\n");

        if (!viewedArticles.isEmpty()) {
            desc.append("Viewed Knowledge Articles: ").append(String.join(", ", viewedArticles)).append("\n");
        }
        if (linkedSession != null) {
            desc.append("Guided Troubleshooting Session: ").append(linkedSession.getSessionId())
                    .append(" (Flow: ").append(flowId).append(", Version: v").append(flowVersion).append(")\n");
        }
        if (!extractedAnswers.isEmpty()) {
            desc.append("\nDiagnostic Answers Provided:\n");
            extractedAnswers.forEach((k, v) -> desc.append("- ").append(k).append(": ").append(v).append("\n"));
        }
        if (!cleanObservations.isEmpty()) {
            desc.append("\nConfirmed Observations:\n").append(cleanObservations).append("\n");
        }
        if (!cleanSteps.isEmpty()) {
            desc.append("\nSteps Already Attempted:\n").append(cleanSteps).append("\n");
        }

        CreateTicketRequest ticketReq = CreateTicketRequest.builder()
                .subject("[Self-Service Escalation] " + cleanSummary)
                .description(desc.toString())
                .companyId(safeAuth.getCompanyId())
                .channel("WEB_PORTAL")
                .priority(priority)
                .build();

        Long requesterId = safeAuth.getUserId() != null ? safeAuth.getUserId() : 1L;
        String requesterEmail = safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "customer@hirrapp.com";
        String requesterName = safeAuth.getUserName() != null ? safeAuth.getUserName() : "HirrApp User";

        TicketDto createdTicket = ticketService.createTicket(
                ticketReq,
                requesterId,
                requesterEmail,
                requesterName,
                clientIp != null ? clientIp : "127.0.0.1"
        );

        if (linkedSession != null) {
            LocalDateTime now = LocalDateTime.now();
            linkedSession.setTicketReference(createdTicket.getPublicReference());
            linkedSession.setSessionStatus("ESCALATED");
            linkedSession.setFinalOutcome("ESCALATED");
            linkedSession.setCompletedAt(now);
            linkedSession.setLastActivityAt(now);
            sessionRepository.save(linkedSession);
        }

        SelfServiceEscalationEntity escalation = SelfServiceEscalationEntity.builder()
                .escalationId("ESC-SSP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT))
                .idempotencyKey(idempotencyKey)
                .userId(requesterId)
                .userEmail(requesterEmail)
                .userRole(safeAuth.getUserRole())
                .companyId(safeAuth.getCompanyId())
                .sourceType(request.getSourceType() != null ? request.getSourceType().trim().toUpperCase(Locale.ROOT) : "SELF_SERVICE_PORTAL")
                .selectedCategory(cleanCategory)
                .featureContext(cleanFeature)
                .viewedArticleIdsJson(String.join(",", viewedArticles))
                .troubleshootingSessionId(linkedSession != null ? linkedSession.getSessionId() : null)
                .flowId(flowId)
                .flowVersion(flowVersion)
                .answersSnapshotJson(serializeMap(extractedAnswers))
                .conciseProblemSummary(cleanSummary)
                .stepsAttempted(cleanSteps)
                .confirmedObservations(cleanObservations)
                .userConfirmedOutcome(cleanOutcome)
                .ticketReference(createdTicket.getPublicReference())
                .build();

        SelfServiceEscalationEntity savedEscalation = escalationRepository.save(escalation);
        return mapEscalationToDto(
                savedEscalation,
                false,
                createdTicket.getStatus() != null ? createdTicket.getStatus() : "OPEN",
                createdTicket.getPriority() != null ? createdTicket.getPriority() : priority
        );
    }

    @Override
    @Transactional
    public SelfServiceArticleDetailDto manageArticleLifecycle(
            ArticleGovernanceLifecycleRequest request,
            SelfServiceAuthContext auth
    ) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isContentAdmin() && !safeAuth.isSupportStaff()) {
            throw new AccessDeniedException("Only authorized knowledge managers or support administrators may manage article lifecycle");
        }
        if (request == null || request.getAction() == null || request.getAction().isBlank()) {
            throw new BadRequestException("Lifecycle governance action is required");
        }

        String action = request.getAction().trim().toUpperCase(Locale.ROOT);
        String actorId = safeAuth.getUserId() != null ? String.valueOf(safeAuth.getUserId()) : safeAuth.getUserEmail();
        String actorName = safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "support.admin@hirrapp.com";

        if ("CREATE_DRAFT".equals(action)) {
            if (request.getTitle() == null || request.getTitle().isBlank()
                    || request.getSummary() == null || request.getSummary().isBlank()
                    || request.getContent() == null || request.getContent().isBlank()) {
                throw new BadRequestException("Title, summary, and content are required to create a draft article");
            }
            String articleId = (request.getArticleId() != null && !request.getArticleId().isBlank())
                    ? request.getArticleId().trim()
                    : "KB-SSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

            if (articleRepository.existsByArticleId(articleId)) {
                throw new BadRequestException("Article with ID '" + articleId + "' already exists");
            }

            String cleanTitle = contentSanitizer.sanitizePlainText(request.getTitle().trim());
            String cleanSummary = contentSanitizer.sanitizePlainText(request.getSummary().trim());
            String cleanContent = contentSanitizer.sanitizeHtmlContent(request.getContent().trim());
            String visibility = normalizeVisibilityScope(request.getVisibilityScope());
            String scopeType = (request.getScopeType() != null && !request.getScopeType().isBlank())
                    ? request.getScopeType().trim().toUpperCase(Locale.ROOT)
                    : ("COMPANY_SCOPED".equals(visibility) ? "COMPANY" : "GLOBAL");
            String scopeId = "COMPANY".equals(scopeType)
                    ? (request.getScopeId() != null ? request.getScopeId().trim() : safeAuth.getCompanyId())
                    : null;

            if ("COMPANY".equals(scopeType) && (scopeId == null || scopeId.isBlank())) {
                throw new BadRequestException("Company scopeId is required for COMPANY_SCOPED articles");
            }

            SupportKnowledgeArticleEntity article = SupportKnowledgeArticleEntity.builder()
                    .articleId(articleId)
                    .slug(generateUniqueSlug(cleanTitle, articleId))
                    .title(cleanTitle)
                    .summary(cleanSummary)
                    .content(cleanContent)
                    .articleType(request.getArticleType() != null ? request.getArticleType().trim().toUpperCase(Locale.ROOT) : "TROUBLESHOOTING_GUIDE")
                    .lifecycleState("DRAFT")
                    .visibilityScope(visibility)
                    .scopeType(scopeType)
                    .scopeId(scopeId)
                    .primaryCategory(request.getPrimaryCategory() != null ? request.getPrimaryCategory().trim().toUpperCase(Locale.ROOT) : "GENERAL")
                    .tagsCsv(request.getTags() != null ? String.join(",", request.getTags()) : "")
                    .estimatedReadTimeMinutes(Math.max(1, cleanContent.split("\\s+").length / 180))
                    .authorId(actorId)
                    .authorName(actorName)
                    .lastModifiedBy(actorName)
                    .build();

            SupportKnowledgeArticleEntity savedArticle = articleRepository.save(article);

            int intervalDays = (request.getReviewIntervalDays() != null && request.getReviewIntervalDays() > 0)
                    ? request.getReviewIntervalDays()
                    : 90;
            SelfServiceArticleMetadataEntity meta = SelfServiceArticleMetadataEntity.builder()
                    .articleId(articleId)
                    .supportedFeature(request.getSupportedFeature() != null ? request.getSupportedFeature().trim().toUpperCase(Locale.ROOT) : "SUPPORT_TROUBLESHOOTING")
                    .intendedAudience(request.getIntendedAudience() != null ? request.getIntendedAudience().trim().toUpperCase(Locale.ROOT) : "ALL")
                    .applicableProductVersion("2026.1")
                    .relatedArticleIdsCsv(request.getRelatedArticleIds() != null ? String.join(",", request.getRelatedArticleIds()) : null)
                    .nextReviewDueAt(Instant.now().plus(intervalDays, ChronoUnit.DAYS))
                    .build();
            SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);

            saveRevisionSnapshot(savedArticle, actorId, actorName, "Initial draft created");
            return mapArticleToDetailDto(savedArticle, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
        }

        if (request.getArticleId() == null || request.getArticleId().isBlank()) {
            throw new BadRequestException("Article ID is required for action " + action);
        }

        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(request.getArticleId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", request.getArticleId()));

        SelfServiceArticleMetadataEntity meta = metadataRepository.findByArticleId(article.getArticleId())
                .orElseGet(() -> SelfServiceArticleMetadataEntity.builder()
                        .articleId(article.getArticleId())
                        .supportedFeature("SUPPORT_TROUBLESHOOTING")
                        .intendedAudience("ALL")
                        .applicableProductVersion("2026.1")
                        .build());

        switch (action) {
            case "UPDATE_DRAFT" -> {
                if (request.getTitle() != null && !request.getTitle().isBlank()) {
                    article.setTitle(contentSanitizer.sanitizePlainText(request.getTitle().trim()));
                }
                if (request.getSummary() != null && !request.getSummary().isBlank()) {
                    article.setSummary(contentSanitizer.sanitizePlainText(request.getSummary().trim()));
                }
                if (request.getContent() != null && !request.getContent().isBlank()) {
                    article.setContent(contentSanitizer.sanitizeHtmlContent(request.getContent().trim()));
                }
                if (request.getVisibilityScope() != null && !request.getVisibilityScope().isBlank()) {
                    article.setVisibilityScope(normalizeVisibilityScope(request.getVisibilityScope()));
                }
                if (request.getPrimaryCategory() != null && !request.getPrimaryCategory().isBlank()) {
                    article.setPrimaryCategory(request.getPrimaryCategory().trim().toUpperCase(Locale.ROOT));
                }
                if (request.getTags() != null) {
                    article.setTagsCsv(String.join(",", request.getTags()));
                }
                if (request.getSupportedFeature() != null && !request.getSupportedFeature().isBlank()) {
                    meta.setSupportedFeature(request.getSupportedFeature().trim().toUpperCase(Locale.ROOT));
                }
                if (request.getIntendedAudience() != null && !request.getIntendedAudience().isBlank()) {
                    meta.setIntendedAudience(request.getIntendedAudience().trim().toUpperCase(Locale.ROOT));
                }
                if (request.getRelatedArticleIds() != null) {
                    meta.setRelatedArticleIdsCsv(String.join(",", request.getRelatedArticleIds()));
                }
                // Editing a published or approved article moves it back to DRAFT for re-approval (INV-SSP-02)
                article.setLifecycleState("DRAFT");
                article.setLastModifiedBy(actorName);
                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                saveRevisionSnapshot(saved, actorId, actorName, request.getReviewNotes() != null ? request.getReviewNotes() : "Draft updated");
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            case "SUBMIT_FOR_REVIEW" -> {
                if (!"DRAFT".equalsIgnoreCase(article.getLifecycleState())
                        && !"NEEDS_REVISION".equalsIgnoreCase(article.getLifecycleState())) {
                    throw new BadRequestException("Only DRAFT or NEEDS_REVISION articles can be submitted for review (current: " + article.getLifecycleState() + ")");
                }
                article.setLifecycleState("IN_REVIEW");
                article.setLastModifiedBy(actorName);
                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                SupportKnowledgeArticleRevisionEntity rev = saveRevisionSnapshot(saved, actorId, actorName, "Submitted for editorial review");

                SupportKnowledgeApprovalRequestEntity approvalReq = SupportKnowledgeApprovalRequestEntity.builder()
                        .requestId("APR-SSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .articleId(saved.getArticleId())
                        .revisionId(rev.getRevisionId())
                        .revisionNumber(rev.getRevisionNumber())
                        .requestingUserId(actorId)
                        .requestingUserName(actorName)
                        .workflowState("PENDING_REVIEW")
                        .scopeType(saved.getScopeType())
                        .scopeId(saved.getScopeId())
                        .build();
                approvalRequestRepository.save(approvalReq);
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            case "APPROVE" -> {
                if (!"IN_REVIEW".equalsIgnoreCase(article.getLifecycleState())) {
                    throw new BadRequestException("Only articles in IN_REVIEW state can be approved (current: " + article.getLifecycleState() + ")");
                }
                // Separation of duties: Author cannot approve their own article unless SUPER_ADMIN (INV-SSP-02)
                boolean sameAuthor = actorId.equalsIgnoreCase(article.getAuthorId())
                        || actorName.equalsIgnoreCase(article.getAuthorName());
                boolean isSuperAdmin = "ROLE_SUPER_ADMIN".equalsIgnoreCase(safeAuth.getUserRole());
                if (sameAuthor && !isSuperAdmin) {
                    throw new AccessDeniedException("Separation of duties violation: The article author (" + article.getAuthorName() + ") cannot approve their own submission (INV-SSP-02)");
                }

                article.setLifecycleState("APPROVED");
                article.setLastModifiedBy(actorName);
                Instant now = Instant.now();
                int intervalDays = (request.getReviewIntervalDays() != null && request.getReviewIntervalDays() > 0) ? request.getReviewIntervalDays() : 90;
                meta.setLastReviewedAt(now);
                meta.setNextReviewDueAt(now.plus(intervalDays, ChronoUnit.DAYS));
                meta.setReviewerId(actorId);
                meta.setReviewerName(actorName);
                meta.setRequiredCorrections(request.getReviewNotes());

                List<SupportKnowledgeApprovalRequestEntity> pendingReqs = approvalRequestRepository.findByArticleIdOrderByCreatedAtDesc(article.getArticleId());
                for (SupportKnowledgeApprovalRequestEntity req : pendingReqs) {
                    if ("PENDING_REVIEW".equalsIgnoreCase(req.getWorkflowState())) {
                        req.setWorkflowState("APPROVED");
                        req.setDecisionMakerId(actorId);
                        req.setDecisionMakerName(actorName);
                        req.setDecisionTimestamp(LocalDateTime.now());
                        req.setReviewComments(request.getReviewNotes());
                        approvalRequestRepository.save(req);
                    }
                }

                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            case "REQUEST_REVISION" -> {
                if (!"IN_REVIEW".equalsIgnoreCase(article.getLifecycleState())
                        && !"PUBLISHED".equalsIgnoreCase(article.getLifecycleState())
                        && !"APPROVED".equalsIgnoreCase(article.getLifecycleState())) {
                    throw new BadRequestException("Cannot request revision for article in state " + article.getLifecycleState());
                }
                article.setLifecycleState("NEEDS_REVISION");
                article.setLastModifiedBy(actorName);
                meta.setReviewerId(actorId);
                meta.setReviewerName(actorName);
                meta.setRequiredCorrections(request.getReviewNotes());

                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            case "PUBLISH" -> {
                if (!"APPROVED".equalsIgnoreCase(article.getLifecycleState())) {
                    throw new BadRequestException("Controlled publishing gate violation: Article must be APPROVED before it can be PUBLISHED (current state: " + article.getLifecycleState() + ") (INV-SSP-02)");
                }
                article.setLifecycleState("PUBLISHED");
                article.setPublishedBy(actorName);
                article.setPublishedAt(LocalDateTime.now());
                article.setLastModifiedBy(actorName);
                if (meta.getLastReviewedAt() == null) {
                    Instant now = Instant.now();
                    int intervalDays = (request.getReviewIntervalDays() != null && request.getReviewIntervalDays() > 0) ? request.getReviewIntervalDays() : 90;
                    meta.setLastReviewedAt(now);
                    meta.setNextReviewDueAt(now.plus(intervalDays, ChronoUnit.DAYS));
                }
                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                saveRevisionSnapshot(saved, actorId, actorName, "Published approved article to Self-Service Portal");
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            case "ARCHIVE" -> {
                article.setLifecycleState("ARCHIVED");
                article.setArchivedAt(LocalDateTime.now());
                article.setLastModifiedBy(actorName);
                SupportKnowledgeArticleEntity saved = articleRepository.save(article);
                SelfServiceArticleMetadataEntity savedMeta = metadataRepository.save(meta);
                saveRevisionSnapshot(saved, actorId, actorName, "Archived article");
                return mapArticleToDetailDto(saved, savedMeta, 1.0, "DETERMINISTIC_METADATA", List.of());
            }
            default -> throw new BadRequestException("Unsupported governance action: " + action);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportKnowledgeArticleRevisionEntity> getArticleRevisions(String articleId, SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isContentAdmin() && !safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
            throw new AccessDeniedException("Only authorized knowledge staff or auditors may view revision history");
        }
        return revisionRepository.findByArticleIdOrderByRevisionNumberDesc(articleId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SelfServiceArticleDetailDto> listGovernanceArticles(String lifecycleState, SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isContentAdmin() && !safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
            throw new AccessDeniedException("Only authorized knowledge staff or auditors may list governance articles");
        }
        Map<String, SelfServiceArticleMetadataEntity> metadataMap = loadAllMetadataMap();
        return articleRepository.findAll().stream()
                .filter(a -> lifecycleState == null || lifecycleState.isBlank() || lifecycleState.trim().equalsIgnoreCase(a.getLifecycleState()))
                .map(a -> mapArticleToDetailDto(a, metadataMap.get(a.getArticleId()), 1.0, "DETERMINISTIC_METADATA", List.of()))
                .sorted(Comparator.comparing(
                        (SelfServiceArticleDetailDto d) -> d.getUpdatedAt() != null ? d.getUpdatedAt() : LocalDateTime.MIN
                ).reversed())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SelfServiceEffectivenessReportDto getEffectivenessReport(SelfServiceAuthContext auth) {
        SelfServiceAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isContentAdmin() && !safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
            throw new AccessDeniedException("Only authorized knowledge managers, support staff, or auditors may view effectiveness reports");
        }

        List<SupportKnowledgeArticleEntity> allArticles = articleRepository.findAll();
        long publishedCount = allArticles.stream().filter(a -> "PUBLISHED".equalsIgnoreCase(a.getLifecycleState())).count();
        long draftCount = allArticles.stream().filter(a -> !"PUBLISHED".equalsIgnoreCase(a.getLifecycleState()) && !"ARCHIVED".equalsIgnoreCase(a.getLifecycleState())).count();

        Instant now = Instant.now();
        List<SelfServiceArticleMetadataEntity> overdueMeta = metadataRepository.findByNextReviewDueAtBefore(now);
        Map<String, SupportKnowledgeArticleEntity> articleById = allArticles.stream()
                .collect(Collectors.toMap(SupportKnowledgeArticleEntity::getArticleId, a -> a, (a, b) -> a));

        List<Map<String, Object>> overdueList = new ArrayList<>();
        for (SelfServiceArticleMetadataEntity m : overdueMeta) {
            SupportKnowledgeArticleEntity art = articleById.get(m.getArticleId());
            if (art != null && "PUBLISHED".equalsIgnoreCase(art.getLifecycleState())) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("articleId", art.getArticleId());
                item.put("title", art.getTitle());
                item.put("supportedFeature", m.getSupportedFeature());
                item.put("nextReviewDueAt", m.getNextReviewDueAt().toString());
                overdueList.add(item);
            }
        }

        List<KnowledgeSearchEventEntity> searchEvents = searchEventRepository.findAll();
        long totalSearches = searchEvents.size();
        List<KnowledgeSearchEventEntity> zeroResultEvents = searchEvents.stream()
                .filter(e -> e.getResultCount() != null && e.getResultCount() == 0)
                .collect(Collectors.toList());

        Map<String, Long> zeroQueryCounts = zeroResultEvents.stream()
                .map(KnowledgeSearchEventEntity::getSanitizedQueryPreview)
                .filter(q -> q != null && !q.isBlank())
                .collect(Collectors.groupingBy(q -> q.toLowerCase(Locale.ROOT), Collectors.counting()));

        List<Map<String, Object>> zeroResultQueries = zeroQueryCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("query", e.getKey());
                    m.put("occurrences", e.getValue());
                    return m;
                })
                .collect(Collectors.toList());

        List<SupportTroubleshootingSessionEntity> allSessions = sessionRepository.findAll();
        long totalSessions = allSessions.size();
        // Only count explicit user-confirmed resolutions (INV-SSP-04, INV-SSP-08)
        long confirmedResolutions = allSessions.stream()
                .filter(s -> "RESOLVED".equalsIgnoreCase(s.getFinalOutcome()))
                .count();
        long escalatedSessions = allSessions.stream()
                .filter(s -> "ESCALATED".equalsIgnoreCase(s.getSessionStatus()) || "ESCALATED".equalsIgnoreCase(s.getFinalOutcome()))
                .count();
        long abandonedSessions = allSessions.stream()
                .filter(s -> "ABANDONED".equalsIgnoreCase(s.getSessionStatus()) || "ABANDONED".equalsIgnoreCase(s.getFinalOutcome()))
                .count();

        List<Map<String, Object>> negativeArticles = new ArrayList<>();
        for (SupportKnowledgeArticleEntity art : allArticles) {
            long helpful = feedbackRepository.countByArticleIdAndIsHelpfulTrue(art.getArticleId());
            long notHelpful = feedbackRepository.countByArticleIdAndIsHelpfulFalse(art.getArticleId());
            if (notHelpful > 0 && notHelpful >= helpful) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("articleId", art.getArticleId());
                item.put("title", art.getTitle());
                item.put("helpfulCount", helpful);
                item.put("notHelpfulCount", notHelpful);
                negativeArticles.add(item);
            }
        }

        Map<String, Long> escalationsByFlow = allSessions.stream()
                .filter(s -> "ESCALATED".equalsIgnoreCase(s.getSessionStatus()) || "ESCALATED".equalsIgnoreCase(s.getFinalOutcome()))
                .filter(s -> s.getFlowId() != null)
                .collect(Collectors.groupingBy(SupportTroubleshootingSessionEntity::getFlowId, Collectors.counting()));

        List<Map<String, Object>> highEscalationFlows = escalationsByFlow.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("flowId", e.getKey());
                    m.put("escalatedCount", e.getValue());
                    return m;
                })
                .collect(Collectors.toList());

        return SelfServiceEffectivenessReportDto.builder()
                .totalPublishedArticles(publishedCount)
                .totalDraftArticles(draftCount)
                .overdueReviewArticlesCount(overdueList.size())
                .totalSearchesExecuted(totalSearches)
                .zeroResultSearchesCount(zeroResultEvents.size())
                .totalTroubleshootingSessions(totalSessions)
                .userConfirmedResolutionsCount(confirmedResolutions)
                .escalatedSessionsCount(escalatedSessions)
                .abandonedSessionsCount(abandonedSessions)
                .totalDirectEscalations(escalationRepository.count())
                .zeroResultQueries(zeroResultQueries)
                .articlesWithNegativeFeedback(negativeArticles)
                .overdueReviewArticles(overdueList)
                .highEscalationFlows(highEscalationFlows)
                .build();
    }

    // =========================================================================
    // INTERNAL HELPERS & AUTHORIZATION ENFORCEMENT
    // =========================================================================

    private SelfServiceAuthContext normalizeAuth(SelfServiceAuthContext auth) {
        if (auth == null) {
            return SelfServiceAuthContext.builder()
                    .userRole("ROLE_ANONYMOUS")
                    .authenticated(false)
                    .supportStaff(false)
                    .contentAdmin(false)
                    .auditor(false)
                    .build();
        }
        String role = auth.getUserRole() != null ? auth.getUserRole().trim().toUpperCase(Locale.ROOT) : "ROLE_ANONYMOUS";
        boolean isAuditor = auth.isAuditor() || role.contains("AUDITOR");
        return SelfServiceAuthContext.builder()
                .userId(auth.getUserId())
                .userEmail(auth.getUserEmail())
                .userName(auth.getUserName())
                .userRole(role)
                .companyId(auth.getCompanyId())
                .authenticated(auth.isAuthenticated())
                .supportStaff(auth.isSupportStaff())
                .contentAdmin(auth.isContentAdmin())
                .auditor(isAuditor)
                .build();
    }

    private void enforceNotAuditor(SelfServiceAuthContext auth) {
        if (auth != null && auth.isAuditor()) {
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: ROLE_AUDITOR is strictly read-only and cannot modify articles, sessions, feedback, or escalations (INV-SSP-08)");
        }
    }

    private boolean isArticleAuthorizedForSelfService(
            SupportKnowledgeArticleEntity article,
            SelfServiceArticleMetadataEntity meta,
            SelfServiceAuthContext auth
    ) {
        if (article == null) {
            return false;
        }
        // Only PUBLISHED articles are exposed in customer self-service (INV-SSP-01, INV-SSP-02)
        if (!"PUBLISHED".equalsIgnoreCase(article.getLifecycleState())) {
            return false;
        }

        String vis = article.getVisibilityScope() != null
                ? article.getVisibilityScope().trim().toUpperCase(Locale.ROOT)
                : "INTERNAL_SUPPORT";

        // 1. Internal Support / Restricted Specialist articles are NEVER exposed to customers (INV-SSP-01)
        if ("INTERNAL_SUPPORT".equals(vis) || "RESTRICTED_SPECIALISTS".equals(vis) || "RESTRICTED_ADMIN".equals(vis)) {
            return auth.isSupportStaff();
        }

        // 2. Tenant / Company Scope enforcement (INV-SSP-01)
        boolean isCompanyScoped = "COMPANY_SCOPED".equals(vis) || "COMPANY".equalsIgnoreCase(article.getScopeType());
        if (isCompanyScoped) {
            if (!auth.isAuthenticated()) {
                return false;
            }
            if (auth.isSupportStaff() && (auth.getCompanyId() == null || auth.getCompanyId().isBlank())) {
                return true;
            }
            if (article.getScopeId() == null || auth.getCompanyId() == null
                    || !article.getScopeId().trim().equalsIgnoreCase(auth.getCompanyId().trim())) {
                return false;
            }
        }

        // 3. Public articles
        if ("PUBLIC".equals(vis)) {
            return isAudiencePermitted(meta, auth);
        }

        // 4. Authenticated customer/user articles
        if ("AUTHENTICATED_CUSTOMERS".equals(vis) || "AUTHENTICATED_USERS".equals(vis) || "COMPANY_SCOPED".equals(vis)) {
            if (!auth.isAuthenticated()) {
                return false;
            }
            return isAudiencePermitted(meta, auth);
        }

        // 5. Role-scoped articles
        if ("ROLE_SCOPED".equals(vis)) {
            if (!auth.isAuthenticated()) {
                return false;
            }
            return isAudiencePermitted(meta, auth);
        }

        return false;
    }

    private boolean isAudiencePermitted(SelfServiceArticleMetadataEntity meta, SelfServiceAuthContext auth) {
        if (meta == null || meta.getIntendedAudience() == null || meta.getIntendedAudience().isBlank()
                || "ALL".equalsIgnoreCase(meta.getIntendedAudience())) {
            return true;
        }
        if (auth.isSupportStaff() || auth.isContentAdmin()) {
            return true;
        }
        String audience = meta.getIntendedAudience().trim().toUpperCase(Locale.ROOT);
        String userRole = auth.getUserRole() != null ? auth.getUserRole().toUpperCase(Locale.ROOT) : "ROLE_ANONYMOUS";

        return switch (audience) {
            case "CANDIDATE" -> userRole.contains("CANDIDATE");
            case "RECRUITER" -> userRole.contains("RECRUITER") || userRole.contains("HIRING_MANAGER")
                    || userRole.contains("INTERVIEWER") || userRole.contains("COMPANY_ADMIN") || userRole.contains("COMPANY_OWNER");
            case "COMPANY_ADMIN", "COMPANY_OWNER" -> userRole.contains("COMPANY_ADMIN") || userRole.contains("COMPANY_OWNER");
            case "HIRING_MANAGER" -> userRole.contains("HIRING_MANAGER") || userRole.contains("COMPANY_ADMIN") || userRole.contains("COMPANY_OWNER");
            case "INTERVIEWER" -> userRole.contains("INTERVIEWER") || userRole.contains("HIRING_MANAGER")
                    || userRole.contains("RECRUITER") || userRole.contains("COMPANY_ADMIN");
            case "SUPPORT_AGENT" -> auth.isSupportStaff();
            default -> userRole.contains(audience);
        };
    }

    private boolean isFlowAuthorizedForUser(SupportTroubleshootingFlowEntity flow, SelfServiceAuthContext auth) {
        if (flow == null) {
            return false;
        }
        String targetRole = flow.getTargetRole() != null ? flow.getTargetRole().trim().toUpperCase(Locale.ROOT) : "ALL";
        if ("ALL".equals(targetRole) || "PUBLIC".equals(targetRole)) {
            return true;
        }
        if (auth.isSupportStaff() || auth.isContentAdmin()) {
            return true;
        }
        if (!auth.isAuthenticated()) {
            return false;
        }
        String userRole = auth.getUserRole() != null ? auth.getUserRole().toUpperCase(Locale.ROOT) : "";
        if ("INTERNAL_SUPPORT".equals(targetRole) || "SUPPORT_AGENT".equals(targetRole)) {
            return false;
        }
        if ("CANDIDATE".equals(targetRole)) {
            return userRole.contains("CANDIDATE");
        }
        if ("RECRUITER".equals(targetRole)) {
            return userRole.contains("RECRUITER") || userRole.contains("HIRING_MANAGER")
                    || userRole.contains("COMPANY_ADMIN") || userRole.contains("COMPANY_OWNER");
        }
        if ("COMPANY_ADMIN".equals(targetRole)) {
            return userRole.contains("COMPANY_ADMIN") || userRole.contains("COMPANY_OWNER");
        }
        return userRole.contains(targetRole);
    }

    private List<TroubleshootingFlowDto> getAuthorizedTroubleshootingFlows(String featureContext, SelfServiceAuthContext auth) {
        String cleanContext = (featureContext != null && !featureContext.isBlank()) ? featureContext.trim().toUpperCase(Locale.ROOT) : null;
        return flowRepository.findAll().stream()
                .filter(f -> "PUBLISHED".equalsIgnoreCase(f.getLifecycleState()))
                .filter(f -> isFlowAuthorizedForUser(f, auth))
                .filter(f -> cleanContext == null || cleanContext.equalsIgnoreCase(f.getApplicableContext()) || cleanContext.equalsIgnoreCase(f.getIssueType()))
                .map(this::mapFlowEntityToDto)
                .collect(Collectors.toList());
    }

    private double computeMultiSignalSearchScore(
            SupportKnowledgeArticleEntity article,
            SelfServiceArticleMetadataEntity meta,
            String normalizedQuery,
            List<String> queryTokens,
            String categoryFilter,
            String tagFilter
    ) {
        double score = 0.0;
        String title = article.getTitle() != null ? article.getTitle().toLowerCase(Locale.ROOT) : "";
        String summary = article.getSummary() != null ? article.getSummary().toLowerCase(Locale.ROOT) : "";
        String body = article.getContent() != null ? article.getContent().toLowerCase(Locale.ROOT) : "";
        String tags = article.getTagsCsv() != null ? article.getTagsCsv().toLowerCase(Locale.ROOT) : "";
        String cat = article.getPrimaryCategory() != null ? article.getPrimaryCategory().toLowerCase(Locale.ROOT) : "";
        String feature = (meta != null && meta.getSupportedFeature() != null) ? meta.getSupportedFeature().toLowerCase(Locale.ROOT) : "";

        if (normalizedQuery.isBlank()) {
            score = 0.50;
        } else {
            if (title.contains(normalizedQuery)) {
                score += 0.45;
            }
            if (summary.contains(normalizedQuery)) {
                score += 0.25;
            }
            if (tags.contains(normalizedQuery) || cat.contains(normalizedQuery) || feature.contains(normalizedQuery)) {
                score += 0.20;
            }
            if (body.contains(normalizedQuery)) {
                score += 0.12;
            }

            for (String token : queryTokens) {
                if (title.contains(token)) {
                    score += 0.15;
                }
                if (summary.contains(token)) {
                    score += 0.08;
                }
                if (tags.contains(token) || feature.contains(token)) {
                    score += 0.08;
                }
                if (body.contains(token)) {
                    score += 0.04;
                }
            }
        }

        if (score <= 0.0) {
            return 0.0;
        }

        if (categoryFilter != null && !categoryFilter.isBlank() && cat.equalsIgnoreCase(categoryFilter.trim())) {
            score += 0.10;
        }
        if (tagFilter != null && !tagFilter.isBlank() && tags.contains(tagFilter.trim().toLowerCase(Locale.ROOT))) {
            score += 0.10;
        }

        // Validated helpfulness signal (never raw view counts alone - INV-SSP-06)
        long helpful = feedbackRepository.countByArticleIdAndIsHelpfulTrue(article.getArticleId());
        long notHelpful = feedbackRepository.countByArticleIdAndIsHelpfulFalse(article.getArticleId());
        long totalVotes = helpful + notHelpful;
        if (totalVotes > 0) {
            double ratio = (double) helpful / totalVotes;
            score += (ratio - 0.5) * 0.12;
        }

        // Freshness signal
        if (meta != null && meta.getNextReviewDueAt() != null && meta.getNextReviewDueAt().isAfter(Instant.now())) {
            score += 0.05;
        }

        return Math.max(0.01, score);
    }

    private double computeFeaturedScore(SelfServiceArticleDetailDto dto) {
        double score = dto.getHelpfulnessPercentage() / 100.0 * 0.60;
        if (!dto.isReviewOverdue()) {
            score += 0.30;
        }
        if (dto.getUpdatedAt() != null && dto.getUpdatedAt().isAfter(LocalDateTime.now().minusDays(60))) {
            score += 0.10;
        }
        return score;
    }

    private boolean matchesCategoryFilter(SupportKnowledgeArticleEntity article, String category) {
        if (category == null || category.isBlank()) {
            return true;
        }
        return article.getPrimaryCategory() != null && article.getPrimaryCategory().equalsIgnoreCase(category.trim());
    }

    private boolean matchesTagFilter(SupportKnowledgeArticleEntity article, String tag) {
        if (tag == null || tag.isBlank()) {
            return true;
        }
        Set<String> tags = parseCsvSet(article.getTagsCsv());
        return tags.contains(tag.trim().toLowerCase(Locale.ROOT)) || tags.contains(tag.trim().toUpperCase(Locale.ROOT));
    }

    private boolean matchesAudienceFilter(SelfServiceArticleMetadataEntity meta, String audience) {
        if (audience == null || audience.isBlank()) {
            return true;
        }
        if (meta == null || meta.getIntendedAudience() == null) {
            return "ALL".equalsIgnoreCase(audience.trim());
        }
        return "ALL".equalsIgnoreCase(meta.getIntendedAudience())
                || meta.getIntendedAudience().equalsIgnoreCase(audience.trim());
    }

    private boolean matchesFeatureContext(
            SupportKnowledgeArticleEntity article,
            SelfServiceArticleMetadataEntity meta,
            String featureContext
    ) {
        if (meta != null && meta.getSupportedFeature() != null
                && meta.getSupportedFeature().equalsIgnoreCase(featureContext)) {
            return true;
        }
        if (article.getPrimaryCategory() != null && article.getPrimaryCategory().equalsIgnoreCase(featureContext)) {
            return true;
        }
        Set<String> tags = parseCsvSet(article.getTagsCsv());
        return tags.contains(featureContext.toLowerCase(Locale.ROOT)) || tags.contains(featureContext.toUpperCase(Locale.ROOT));
    }

    private Map<String, SelfServiceArticleMetadataEntity> loadAllMetadataMap() {
        return metadataRepository.findAll().stream()
                .collect(Collectors.toMap(SelfServiceArticleMetadataEntity::getArticleId, m -> m, (a, b) -> a));
    }

    private List<KnowledgeCategoryDto> buildAuthorizedCategories(
            List<SupportKnowledgeArticleEntity> authorizedArticles,
            SelfServiceAuthContext auth
    ) {
        Map<String, Long> countsByCat = authorizedArticles.stream()
                .filter(a -> a.getPrimaryCategory() != null)
                .collect(Collectors.groupingBy(a -> a.getPrimaryCategory().toUpperCase(Locale.ROOT), Collectors.counting()));

        List<SupportKnowledgeCategoryEntity> dbCategories = categoryRepository.findAllByOrderByDisplayOrderAsc();
        List<KnowledgeCategoryDto> result = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        for (SupportKnowledgeCategoryEntity entity : dbCategories) {
            if (!"ACTIVE".equalsIgnoreCase(entity.getStatus())) {
                continue;
            }
            if ("COMPANY".equalsIgnoreCase(entity.getScopeType())
                    && (auth.getCompanyId() == null || !auth.getCompanyId().equalsIgnoreCase(entity.getScopeId()))) {
                continue;
            }
            long count = countsByCat.getOrDefault(entity.getCategoryId().toUpperCase(Locale.ROOT),
                    countsByCat.getOrDefault(entity.getName().toUpperCase(Locale.ROOT), 0L));
            seenKeys.add(entity.getCategoryId().toUpperCase(Locale.ROOT));
            result.add(KnowledgeCategoryDto.builder()
                    .categoryId(entity.getCategoryId())
                    .slug(entity.getSlug())
                    .name(entity.getName())
                    .description(entity.getDescription())
                    .parentCategoryId(entity.getParentCategoryId())
                    .status(entity.getStatus())
                    .displayOrder(entity.getDisplayOrder())
                    .scopeType(entity.getScopeType())
                    .scopeId(entity.getScopeId())
                    .articleCount(count)
                    .children(List.of())
                    .build());
        }

        // Also surface any categories present on authorized articles that aren't in the categories table yet
        int order = result.size() + 1;
        for (Map.Entry<String, Long> entry : countsByCat.entrySet()) {
            if (!seenKeys.contains(entry.getKey())) {
                result.add(KnowledgeCategoryDto.builder()
                        .categoryId(entry.getKey())
                        .slug(entry.getKey().toLowerCase(Locale.ROOT).replace('_', '-'))
                        .name(entry.getKey().replace('_', ' '))
                        .description("Approved self-service documentation for " + entry.getKey().replace('_', ' '))
                        .status("ACTIVE")
                        .displayOrder(order++)
                        .scopeType("GLOBAL")
                        .articleCount(entry.getValue())
                        .children(List.of())
                        .build());
            }
        }
        return result;
    }

    private SelfServiceArticleDetailDto mapArticleToDetailDto(
            SupportKnowledgeArticleEntity article,
            SelfServiceArticleMetadataEntity meta,
            double relevanceScore,
            String matchBasis,
            List<SelfServiceArticleDetailDto> related
    ) {
        long helpful = feedbackRepository.countByArticleIdAndIsHelpfulTrue(article.getArticleId());
        long notHelpful = feedbackRepository.countByArticleIdAndIsHelpfulFalse(article.getArticleId());
        long totalFeedback = helpful + notHelpful;
        double helpfulPct = totalFeedback > 0 ? Math.round(((double) helpful * 1000.0) / totalFeedback) / 10.0 : 100.0;

        Instant nextReview = meta != null ? meta.getNextReviewDueAt() : null;
        boolean overdue = nextReview != null && nextReview.isBefore(Instant.now());

        return SelfServiceArticleDetailDto.builder()
                .articleId(article.getArticleId())
                .slug(article.getSlug())
                .title(contentSanitizer.sanitizePlainText(article.getTitle()))
                .summary(contentSanitizer.sanitizePlainText(article.getSummary()))
                .content(contentSanitizer.sanitizeHtmlContent(article.getContent()))
                .articleType(article.getArticleType())
                .lifecycleState(article.getLifecycleState())
                .visibilityScope(article.getVisibilityScope())
                .scopeType(article.getScopeType())
                .scopeId(article.getScopeId())
                .primaryCategory(article.getPrimaryCategory())
                .tags(parseCsvList(article.getTagsCsv()))
                .supportedFeature(meta != null ? meta.getSupportedFeature() : "SUPPORT_TROUBLESHOOTING")
                .intendedAudience(meta != null ? meta.getIntendedAudience() : "ALL")
                .applicableProductVersion(meta != null ? meta.getApplicableProductVersion() : "2026.1")
                .contentVersion(article.getVersion() != null ? article.getVersion() + 1L : 1L)
                .authorName(article.getAuthorName())
                .reviewerName(meta != null ? meta.getReviewerName() : null)
                .publishedAt(article.getPublishedAt())
                .updatedAt(article.getUpdatedAt())
                .lastReviewedAt(meta != null ? meta.getLastReviewedAt() : (article.getPublishedAt() != null ? article.getPublishedAt().toInstant(ZoneOffset.UTC) : null))
                .nextReviewDueAt(nextReview)
                .reviewOverdue(overdue)
                .estimatedReadTimeMinutes(article.getEstimatedReadTimeMinutes())
                .helpfulCount(helpful)
                .notHelpfulCount(notHelpful)
                .helpfulnessPercentage(helpfulPct)
                .relevanceScore(relevanceScore)
                .matchBasis(matchBasis)
                .relatedArticles(related)
                .build();
    }

    private record PinnedFlowDefinition(String flowTitle, int flowVersion, List<TroubleshootingNodeDto> nodes) {}

    private PinnedFlowDefinition resolvePinnedFlow(SupportTroubleshootingSessionEntity session) {
        Optional<SelfServiceSessionSnapshotEntity> snapOpt = sessionSnapshotRepository.findBySessionId(session.getSessionId());
        if (snapOpt.isPresent()) {
            SelfServiceSessionSnapshotEntity snap = snapOpt.get();
            return new PinnedFlowDefinition(
                    snap.getPreconditionsText() != null ? snap.getPreconditionsText() : session.getFlowId(),
                    snap.getFlowVersion(),
                    deserializeNodes(snap.getNodesSnapshotJson())
            );
        }
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(session.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", session.getFlowId()));
        return new PinnedFlowDefinition(
                flow.getTitle(),
                session.getFlowVersion(),
                deserializeNodes(flow.getNodesJson())
        );
    }

    private void verifySessionOwnership(SupportTroubleshootingSessionEntity session, SelfServiceAuthContext auth) {
        if (auth.isSupportStaff() || auth.isAuditor()) {
            return;
        }
        if (session.getUserId() != null) {
            if (!auth.isAuthenticated() || !Objects.equals(session.getUserId(), auth.getUserId())) {
                throw new AccessDeniedException("You do not have permission to access troubleshooting session " + session.getSessionId());
            }
        }
        if (session.getCompanyId() != null && !session.getCompanyId().isBlank() && auth.getCompanyId() != null) {
            if (!session.getCompanyId().equalsIgnoreCase(auth.getCompanyId())) {
                throw new AccessDeniedException("Cross-tenant access to troubleshooting session " + session.getSessionId() + " is denied");
            }
        }
    }

    private TroubleshootingSessionDto mapPinnedSessionToDto(
            SupportTroubleshootingSessionEntity session,
            String flowTitle,
            int pinnedVersion,
            TroubleshootingNodeDto currentNode
    ) {
        return TroubleshootingSessionDto.builder()
                .sessionId(session.getSessionId())
                .flowId(session.getFlowId())
                .flowTitle(flowTitle)
                .flowVersion(pinnedVersion)
                .userId(session.getUserId())
                .userEmail(session.getUserEmail())
                .companyId(session.getCompanyId())
                .currentNodeId(session.getCurrentNodeId())
                .currentNode(currentNode)
                .sessionStatus(session.getSessionStatus())
                .finalOutcome(session.getFinalOutcome())
                .stepsCompleted(session.getStepsCompleted())
                .history(deserializeHistory(session.getHistoryJson()))
                .ticketReference(session.getTicketReference())
                .startedAt(session.getStartedAt())
                .lastActivityAt(session.getLastActivityAt())
                .completedAt(session.getCompletedAt())
                .build();
    }

    private TroubleshootingFlowDto mapFlowEntityToDto(SupportTroubleshootingFlowEntity entity) {
        return TroubleshootingFlowDto.builder()
                .flowId(entity.getFlowId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .issueType(entity.getIssueType())
                .applicableContext(entity.getApplicableContext())
                .targetRole(entity.getTargetRole())
                .lifecycleState(entity.getLifecycleState())
                .entryNodeId(entity.getEntryNodeId())
                .nodes(deserializeNodes(entity.getNodesJson()))
                .flowVersion(entity.getFlowVersion())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private SelfServiceEscalationResponseDto mapEscalationToDto(
            SelfServiceEscalationEntity entity,
            boolean deduplicated,
            String ticketStatus,
            String ticketPriority
    ) {
        return SelfServiceEscalationResponseDto.builder()
                .escalationId(entity.getEscalationId())
                .idempotencyKey(entity.getIdempotencyKey())
                .deduplicated(deduplicated)
                .ticketReference(entity.getTicketReference())
                .ticketStatus(ticketStatus)
                .ticketPriority(ticketPriority)
                .companyId(entity.getCompanyId())
                .selectedCategory(entity.getSelectedCategory())
                .featureContext(entity.getFeatureContext())
                .viewedArticleIds(parseCsvList(entity.getViewedArticleIdsJson()))
                .troubleshootingSessionId(entity.getTroubleshootingSessionId())
                .flowId(entity.getFlowId())
                .flowVersion(entity.getFlowVersion())
                .userConfirmedOutcome(entity.getUserConfirmedOutcome())
                .conciseProblemSummary(entity.getConciseProblemSummary())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private SupportKnowledgeArticleRevisionEntity saveRevisionSnapshot(
            SupportKnowledgeArticleEntity article,
            String authorId,
            String authorName,
            String changeSummary
    ) {
        int nextRev = revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc(article.getArticleId())
                .map(r -> r.getRevisionNumber() + 1)
                .orElse(1);

        SupportKnowledgeArticleRevisionEntity rev = SupportKnowledgeArticleRevisionEntity.builder()
                .revisionId("REV-SSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .articleId(article.getArticleId())
                .revisionNumber(nextRev)
                .title(article.getTitle())
                .summary(article.getSummary())
                .content(article.getContent())
                .articleType(article.getArticleType())
                .visibilityScope(article.getVisibilityScope())
                .categoryId(article.getPrimaryCategory())
                .tagsCsv(article.getTagsCsv())
                .authorId(authorId)
                .authorName(authorName)
                .changeSummary(changeSummary)
                .build();
        return revisionRepository.save(rev);
    }

    private void recordSearchEvent(
            String query,
            SelfServiceAuthContext auth,
            int resultCount,
            String topArticleId,
            long elapsedMs
    ) {
        try {
            String preview = contentSanitizer.sanitizePlainText(query);
            if (preview.length() > 120) {
                preview = preview.substring(0, 120);
            }
            KnowledgeSearchEventEntity event = KnowledgeSearchEventEntity.builder()
                    .eventId("SRCH-SSP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT))
                    .userId(auth.getUserId() != null ? String.valueOf(auth.getUserId()) : "ANONYMOUS")
                    .userRole(auth.getUserRole() != null ? auth.getUserRole() : "ROLE_ANONYMOUS")
                    .companyId(auth.getCompanyId())
                    .anonymizedQueryHash(sha256Hex(preview.toLowerCase(Locale.ROOT)))
                    .sanitizedQueryPreview(preview)
                    .extractedIntent("SELF_SERVICE_SEARCH")
                    .contextType("SELF_SERVICE_PORTAL")
                    .resultCount(resultCount)
                    .topArticleId(topArticleId)
                    .aiAssisted(false)
                    .executionTimeMs(elapsedMs)
                    .build();
            searchEventRepository.save(event);
        } catch (Exception e) {
            log.warn("Non-fatal error recording search telemetry event", e);
        }
    }

    private String normalizeVisibilityScope(String raw) {
        if (raw == null || raw.isBlank()) {
            return "AUTHENTICATED_CUSTOMERS";
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("AUTHENTICATED_USERS".equals(upper)) {
            return "AUTHENTICATED_CUSTOMERS";
        }
        Set<String> allowed = Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS", "ROLE_SCOPED", "COMPANY_SCOPED", "INTERNAL_SUPPORT", "RESTRICTED_SPECIALISTS");
        if (!allowed.contains(upper)) {
            throw new BadRequestException("Unsupported visibility scope: " + raw);
        }
        return upper;
    }

    private String normalizeUrgency(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return "NORMAL";
        }
        String u = urgency.trim().toUpperCase(Locale.ROOT);
        if ("LOW".equals(u) || "NORMAL".equals(u) || "HIGH".equals(u)) {
            return u;
        }
        return "NORMAL";
    }

    private String generateUniqueSlug(String title, String articleId) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
                .replaceAll("[^\\p{ASCII}]", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (normalized.isEmpty()) {
            normalized = "article";
        }
        return normalized + "-" + articleId.toLowerCase(Locale.ROOT);
    }

    private List<String> parseCsvList(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private Set<String> parseCsvSet(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        Set<String> set = new HashSet<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                set.add(trimmed);
                set.add(trimmed.toLowerCase(Locale.ROOT));
                set.add(trimmed.toUpperCase(Locale.ROOT));
            }
        }
        return set;
    }

    private List<TroubleshootingNodeDto> deserializeNodes(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<TroubleshootingNodeDto>>() {});
        } catch (Exception e) {
            log.warn("Failed to deserialize troubleshooting nodes JSON", e);
            return List.of();
        }
    }

    private TroubleshootingNodeDto findNodeById(List<TroubleshootingNodeDto> nodes, String nodeId) {
        if (nodes == null || nodeId == null) {
            return null;
        }
        for (TroubleshootingNodeDto node : nodes) {
            if (nodeId.equalsIgnoreCase(node.getNodeId())) {
                return node;
            }
        }
        return null;
    }

    private List<Map<String, Object>> deserializeHistory(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String serializeHistory(List<Map<String, Object>> history) {
        try {
            return objectMapper.writeValueAsString(history);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String serializeMap(Map<String, String> map) {
        try {
            return objectMapper.writeValueAsString(map != null ? map : Map.of());
        } catch (Exception e) {
            return "{}";
        }
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}

