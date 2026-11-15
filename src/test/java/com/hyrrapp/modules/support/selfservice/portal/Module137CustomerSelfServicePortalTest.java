package com.hyrrapp.modules.support.selfservice.portal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeApprovalRequestEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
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
import com.hyrrapp.modules.support.selfservice.portal.service.impl.CustomerSelfServicePortalServiceImpl;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingFlowRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Module137CustomerSelfServicePortalTest {

    @Mock
    private SupportKnowledgeArticleRepository articleRepository;
    @Mock
    private SupportKnowledgeCategoryRepository categoryRepository;
    @Mock
    private SupportKnowledgeArticleRevisionRepository revisionRepository;
    @Mock
    private SupportKnowledgeApprovalRequestRepository approvalRequestRepository;
    @Mock
    private SupportKnowledgeArticleFeedbackRepository feedbackRepository;
    @Mock
    private KnowledgeSearchEventRepository searchEventRepository;
    @Mock
    private SupportTroubleshootingFlowRepository flowRepository;
    @Mock
    private SupportTroubleshootingSessionRepository sessionRepository;
    @Mock
    private SelfServiceArticleMetadataRepository metadataRepository;
    @Mock
    private SelfServiceSessionSnapshotRepository sessionSnapshotRepository;
    @Mock
    private SelfServiceEscalationRepository escalationRepository;
    @Mock
    private SupportTicketService ticketService;

    private KnowledgeContentSanitizer contentSanitizer;
    private ObjectMapper objectMapper;
    private CustomerSelfServicePortalServiceImpl portalService;

    private final Map<String, SupportKnowledgeArticleEntity> articleStore = new LinkedHashMap<>();
    private final Map<String, SelfServiceArticleMetadataEntity> metadataStore = new LinkedHashMap<>();
    private final List<SupportKnowledgeArticleRevisionEntity> revisionStore = new ArrayList<>();
    private final Map<String, SupportTroubleshootingFlowEntity> flowStore = new LinkedHashMap<>();
    private final Map<String, SupportTroubleshootingSessionEntity> sessionStore = new LinkedHashMap<>();
    private final Map<String, SelfServiceSessionSnapshotEntity> snapshotStore = new LinkedHashMap<>();
    private final Map<String, SelfServiceEscalationEntity> escalationByKeyStore = new LinkedHashMap<>();
    private final List<KnowledgeSearchEventEntity> searchEventStore = new ArrayList<>();

    @BeforeEach
    void setUp() {
        contentSanitizer = new KnowledgeContentSanitizer();
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        portalService = new CustomerSelfServicePortalServiceImpl(
                articleRepository,
                categoryRepository,
                revisionRepository,
                approvalRequestRepository,
                feedbackRepository,
                searchEventRepository,
                contentSanitizer,
                flowRepository,
                sessionRepository,
                metadataRepository,
                sessionSnapshotRepository,
                escalationRepository,
                ticketService,
                objectMapper
        );

        lenient().when(articleRepository.save(any(SupportKnowledgeArticleEntity.class))).thenAnswer(inv -> {
            SupportKnowledgeArticleEntity e = inv.getArgument(0);
            if (e.getUpdatedAt() == null) e.setUpdatedAt(LocalDateTime.now());
            articleStore.put(e.getArticleId(), e);
            return e;
        });
        lenient().when(articleRepository.findByArticleId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(articleStore.get(inv.getArgument(0))));
        lenient().when(articleRepository.findAll()).thenAnswer(inv -> new ArrayList<>(articleStore.values()));

        lenient().when(metadataRepository.save(any(SelfServiceArticleMetadataEntity.class))).thenAnswer(inv -> {
            SelfServiceArticleMetadataEntity m = inv.getArgument(0);
            metadataStore.put(m.getArticleId(), m);
            return m;
        });
        lenient().when(metadataRepository.findByArticleId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(metadataStore.get(inv.getArgument(0))));
        lenient().when(metadataRepository.findAll()).thenAnswer(inv -> new ArrayList<>(metadataStore.values()));

        lenient().when(revisionRepository.save(any(SupportKnowledgeArticleRevisionEntity.class))).thenAnswer(inv -> {
            SupportKnowledgeArticleRevisionEntity r = inv.getArgument(0);
            revisionStore.add(r);
            return r;
        });
        lenient().when(revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc(anyString())).thenAnswer(inv -> {
            String id = inv.getArgument(0);
            return revisionStore.stream()
                    .filter(r -> id.equals(r.getArticleId()))
                    .max(Comparator.comparingInt(SupportKnowledgeArticleRevisionEntity::getRevisionNumber));
        });
        lenient().when(revisionRepository.findByArticleIdOrderByRevisionNumberDesc(anyString())).thenAnswer(inv -> {
            String id = inv.getArgument(0);
            return revisionStore.stream()
                    .filter(r -> id.equals(r.getArticleId()))
                    .sorted(Comparator.comparingInt(SupportKnowledgeArticleRevisionEntity::getRevisionNumber).reversed())
                    .toList();
        });

        lenient().when(approvalRequestRepository.save(any(SupportKnowledgeApprovalRequestEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(approvalRequestRepository.findByArticleIdOrderByCreatedAtDesc(anyString())).thenReturn(List.of());

        lenient().when(flowRepository.findByFlowId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(flowStore.get(inv.getArgument(0))));
        lenient().when(flowRepository.findAll()).thenAnswer(inv -> new ArrayList<>(flowStore.values()));

        lenient().when(sessionRepository.save(any(SupportTroubleshootingSessionEntity.class))).thenAnswer(inv -> {
            SupportTroubleshootingSessionEntity s = inv.getArgument(0);
            sessionStore.put(s.getSessionId(), s);
            return s;
        });
        lenient().when(sessionRepository.findBySessionId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(sessionStore.get(inv.getArgument(0))));
        lenient().when(sessionRepository.findAll()).thenAnswer(inv -> new ArrayList<>(sessionStore.values()));

        lenient().when(sessionSnapshotRepository.save(any(SelfServiceSessionSnapshotEntity.class))).thenAnswer(inv -> {
            SelfServiceSessionSnapshotEntity snap = inv.getArgument(0);
            snapshotStore.put(snap.getSessionId(), snap);
            return snap;
        });
        lenient().when(sessionSnapshotRepository.findBySessionId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(snapshotStore.get(inv.getArgument(0))));

        lenient().when(escalationRepository.save(any(SelfServiceEscalationEntity.class))).thenAnswer(inv -> {
            SelfServiceEscalationEntity esc = inv.getArgument(0);
            escalationByKeyStore.put(esc.getIdempotencyKey(), esc);
            return esc;
        });
        lenient().when(escalationRepository.findByIdempotencyKey(anyString())).thenAnswer(inv ->
                Optional.ofNullable(escalationByKeyStore.get(inv.getArgument(0))));
        lenient().when(escalationRepository.findByTroubleshootingSessionIdAndUserId(anyString(), anyLong())).thenAnswer(inv -> {
            String sessId = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return escalationByKeyStore.values().stream()
                    .filter(e -> sessId.equals(e.getTroubleshootingSessionId()) && Objects.equals(uid, e.getUserId()))
                    .findFirst();
        });

        lenient().when(searchEventRepository.save(any(KnowledgeSearchEventEntity.class))).thenAnswer(inv -> {
            KnowledgeSearchEventEntity ev = inv.getArgument(0);
            searchEventStore.add(ev);
            return ev;
        });
        lenient().when(searchEventRepository.findAll()).thenAnswer(inv -> new ArrayList<>(searchEventStore));
    }

    @Test
    @DisplayName("INV-SSP-02: Article lifecycle enforces DRAFT -> IN_REVIEW -> APPROVED -> PUBLISHED, separation of duties, and immutable revisions")
    void shouldEnforceControlledPublishingGateSeparationOfDutiesAndRevisions() {
        SelfServiceAuthContext authorAuth = SelfServiceAuthContext.builder()
                .userId(101L)
                .userEmail("author.km@hirrapp.com")
                .userRole("ROLE_KNOWLEDGE_MANAGER")
                .authenticated(true)
                .contentAdmin(true)
                .build();

        SelfServiceAuthContext reviewerAuth = SelfServiceAuthContext.builder()
                .userId(202L)
                .userEmail("reviewer.admin@hirrapp.com")
                .userRole("ROLE_SUPPORT_ADMIN")
                .authenticated(true)
                .supportStaff(true)
                .contentAdmin(true)
                .build();

        // 1. Create Draft
        SelfServiceArticleDetailDto draft = portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("CREATE_DRAFT")
                        .articleId("KB-SSP-TEST-01")
                        .title("Resetting MFA Authenticator App")
                        .summary("Step-by-step guide to reset your MFA authenticator safely.")
                        .content("<p>Follow the verified recovery steps in Account Security.</p><script>alert(1)</script>")
                        .visibilityScope("PUBLIC")
                        .primaryCategory("ACCOUNT_ACCESS")
                        .supportedFeature("ACCOUNT_ACCESS")
                        .intendedAudience("ALL")
                        .tags(List.of("mfa", "login", "security"))
                        .build(),
                authorAuth
        );

        assertThat(draft.getLifecycleState()).isEqualTo("DRAFT");
        assertThat(draft.getContent()).doesNotContain("<script>");

        // 2. Attempting to publish directly from DRAFT must fail
        assertThatThrownBy(() -> portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("PUBLISH")
                        .articleId("KB-SSP-TEST-01")
                        .build(),
                reviewerAuth
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("APPROVED");

        // 3. Submit for review
        SelfServiceArticleDetailDto inReview = portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("SUBMIT_FOR_REVIEW")
                        .articleId("KB-SSP-TEST-01")
                        .build(),
                authorAuth
        );
        assertThat(inReview.getLifecycleState()).isEqualTo("IN_REVIEW");

        // 4. Separation of duties: Author cannot approve their own submission
        assertThatThrownBy(() -> portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("APPROVE")
                        .articleId("KB-SSP-TEST-01")
                        .build(),
                authorAuth
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Separation of duties");

        // 5. Distinct reviewer approves and publishes
        SelfServiceArticleDetailDto approved = portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("APPROVE")
                        .articleId("KB-SSP-TEST-01")
                        .reviewNotes("Verified technical accuracy")
                        .build(),
                reviewerAuth
        );
        assertThat(approved.getLifecycleState()).isEqualTo("APPROVED");
        assertThat(approved.getReviewerName()).isEqualTo("reviewer.admin@hirrapp.com");

        SelfServiceArticleDetailDto published = portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("PUBLISH")
                        .articleId("KB-SSP-TEST-01")
                        .build(),
                reviewerAuth
        );
        assertThat(published.getLifecycleState()).isEqualTo("PUBLISHED");

        // 6. Updating a published article transitions it back to DRAFT and appends a revision
        SelfServiceArticleDetailDto updatedDraft = portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder()
                        .action("UPDATE_DRAFT")
                        .articleId("KB-SSP-TEST-01")
                        .summary("Updated MFA recovery summary with passkey fallback.")
                        .reviewNotes("Added passkey notes")
                        .build(),
                authorAuth
        );
        assertThat(updatedDraft.getLifecycleState()).isEqualTo("DRAFT");

        List<SupportKnowledgeArticleRevisionEntity> revisions = portalService.getArticleRevisions("KB-SSP-TEST-01", reviewerAuth);
        assertThat(revisions).hasSize(4);
        assertThat(revisions.get(0).getRevisionNumber()).isEqualTo(4);
    }

    @Test
    @DisplayName("INV-SSP-01 & INV-SSP-06: Permission-aware search enforces PUBLIC, AUTHENTICATED, ROLE_SCOPED, COMPANY_SCOPED, and blocks INTERNAL_SUPPORT")
    void shouldEnforceVisibilityRoleAndCompanyIsolationAcrossSearchAndDetail() {
        seedArticle("KB-PUB-01", "Candidate Resume PDF Formatting Guide", "Fix resume PDF upload errors",
                "Ensure PDF is under 10MB.", "PUBLIC", "GLOBAL", null, "RESUME_DOCUMENTS", "ALL", 10);
        seedArticle("KB-REC-01", "Recruiter Interview Scorecard Calibration", "Configure hiring stage scorecards",
                "Recruiters can calibrate interview rubrics.", "ROLE_SCOPED", "GLOBAL", null, "RECRUITMENT_WORKFLOWS", "RECRUITER", 20);
        seedArticle("KB-ACME-01", "Acme Corp Custom SAML SSO Runbook", "Acme tenant SAML federation guide",
                "Acme IdP entity ID configuration.", "COMPANY_SCOPED", "COMPANY", "COMP-ACME-01", "ACCOUNT_ACCESS", "COMPANY_ADMIN", 30);
        seedArticle("KB-INT-99", "Internal Support Escalation Triage Secret Runbook", "Internal agent-only runbook",
                "Never show to customers. Contains internal PagerDuty routing.", "INTERNAL_SUPPORT", "GLOBAL", null, "SUPPORT_TROUBLESHOOTING", "SUPPORT_AGENT", 99999);

        SelfServiceAuthContext anonAuth = SelfServiceAuthContext.builder()
                .userRole("ROLE_ANONYMOUS")
                .authenticated(false)
                .build();

        SelfServiceAuthContext candidateAuth = SelfServiceAuthContext.builder()
                .userId(10L)
                .userEmail("candidate@example.com")
                .userRole("ROLE_CANDIDATE")
                .authenticated(true)
                .build();

        SelfServiceAuthContext betaCompanyAdminAuth = SelfServiceAuthContext.builder()
                .userId(20L)
                .userEmail("admin@beta.com")
                .userRole("ROLE_COMPANY_ADMIN")
                .companyId("COMP-BETA-02")
                .authenticated(true)
                .build();

        SelfServiceAuthContext acmeCompanyAdminAuth = SelfServiceAuthContext.builder()
                .userId(30L)
                .userEmail("admin@acme.com")
                .userRole("ROLE_COMPANY_ADMIN")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .build();

        // 1. Anonymous user sees only PUBLIC article
        SelfServiceSearchResponseDto anonSearch = portalService.searchArticles("", null, null, null, 0, 20, anonAuth);
        assertThat(anonSearch.getResults()).extracting(SelfServiceArticleDetailDto::getArticleId)
                .containsExactly("KB-PUB-01");

        // 2. Candidate cannot see RECRUITER role-scoped, COMPANY_SCOPED, or INTERNAL_SUPPORT
        SelfServiceSearchResponseDto candSearch = portalService.searchArticles("", null, null, null, 0, 20, candidateAuth);
        assertThat(candSearch.getResults()).extracting(SelfServiceArticleDetailDto::getArticleId)
                .containsExactly("KB-PUB-01");
        assertThatThrownBy(() -> portalService.getArticleDetail("KB-REC-01", candidateAuth))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> portalService.getArticleDetail("KB-INT-99", candidateAuth))
                .isInstanceOf(AccessDeniedException.class);

        // 3. Beta Company Admin sees PUBLIC + RECRUITER/COMPANY_ADMIN global articles, but NOT Acme's COMPANY_SCOPED article or INTERNAL_SUPPORT
        SelfServiceSearchResponseDto betaSearch = portalService.searchArticles("", null, null, null, 0, 20, betaCompanyAdminAuth);
        assertThat(betaSearch.getResults()).extracting(SelfServiceArticleDetailDto::getArticleId)
                .containsExactlyInAnyOrder("KB-PUB-01", "KB-REC-01");
        assertThatThrownBy(() -> portalService.getArticleDetail("KB-ACME-01", betaCompanyAdminAuth))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> portalService.getArticleDetail("KB-INT-99", betaCompanyAdminAuth))
                .isInstanceOf(AccessDeniedException.class);

        // 4. Acme Company Admin CAN access Acme's COMPANY_SCOPED article
        SelfServiceArticleDetailDto acmeDetail = portalService.getArticleDetail("KB-ACME-01", acmeCompanyAdminAuth);
        assertThat(acmeDetail.getArticleId()).isEqualTo("KB-ACME-01");
    }

    @Test
    @DisplayName("INV-SSP-03: Guided troubleshooting blocks unsafe secret/MFA steps and pins flow version snapshot across mid-session admin updates")
    void shouldValidateFlowSafetyAndPinSessionVersionAgainstConcurrentEdits() throws Exception {
        // 1. Unsafe flow soliciting password or disabling MFA must fail safety validation
        TroubleshootingFlowDto unsafeFlow = TroubleshootingFlowDto.builder()
                .flowId("FLOW-UNSAFE-01")
                .title("Unsafe Login Flow")
                .entryNodeId("N1")
                .nodes(List.of(
                        TroubleshootingNodeDto.builder()
                                .nodeId("N1")
                                .nodeType("ACTION_GUIDANCE")
                                .title("Disable MFA and share password")
                                .diagnosticQuestion("Please enter your password and disable MFA to continue.")
                                .isTerminal(true)
                                .build()
                ))
                .build();

        TroubleshootingValidationResultDto safetyResult = portalService.validateFlowSafety(unsafeFlow);
        assertThat(safetyResult.isValid()).isFalse();
        assertThat(safetyResult.getErrors()).anyMatch(e -> e.contains("INV-SSP-03"));

        // 2. Seed safe published v1 flow
        List<TroubleshootingNodeDto> v1Nodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("STEP_1")
                        .nodeType("QUESTION")
                        .title("Verify IdP Clock Synchronization")
                        .diagnosticQuestion("Is your Identity Provider NTP clock within 60 seconds of UTC?")
                        .options(List.of(
                                TroubleshootingOptionDto.builder().optionKey("YES_SYNCED").label("Yes, NTP is synced").targetNodeId("STEP_2_V1").build()
                        ))
                        .isTerminal(false)
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("STEP_2_V1")
                        .nodeType("RESOLVED")
                        .title("SAML Clock Skew Verified (v1)")
                        .diagnosticQuestion("Clock skew resolved.")
                        .isTerminal(true)
                        .terminalOutcome("RESOLVED")
                        .build()
        );

        SupportTroubleshootingFlowEntity flowEntity = SupportTroubleshootingFlowEntity.builder()
                .flowId("FLOW-SSO-PIN-01")
                .title("SSO Clock Skew Diagnostic")
                .issueType("SSO_ERROR")
                .applicableContext("ACCOUNT_ACCESS")
                .targetRole("ALL")
                .lifecycleState("PUBLISHED")
                .entryNodeId("STEP_1")
                .nodesJson(objectMapper.writeValueAsString(v1Nodes))
                .flowVersion(1)
                .build();
        flowStore.put(flowEntity.getFlowId(), flowEntity);

        SelfServiceAuthContext userAuth = SelfServiceAuthContext.builder()
                .userId(55L)
                .userEmail("user55@acme.com")
                .userRole("ROLE_COMPANY_ADMIN")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .build();

        // Start session on v1
        TroubleshootingSessionDto sessionV1 = portalService.startVersionPinnedSession(
                StartTroubleshootingSessionRequest.builder().flowId("FLOW-SSO-PIN-01").companyId("COMP-ACME-01").build(),
                userAuth,
                "127.0.0.1"
        );
        assertThat(sessionV1.getFlowVersion()).isEqualTo(1);
        assertThat(sessionV1.getCurrentNodeId()).isEqualTo("STEP_1");

        // Simulate concurrent admin update to Flow v2 that removes STEP_2_V1 and replaces all nodes
        List<TroubleshootingNodeDto> v2Nodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("COMPLETELY_NEW_V2_ENTRY")
                        .nodeType("RESOLVED")
                        .title("New V2 Node")
                        .isTerminal(true)
                        .build()
        );
        flowEntity.setNodesJson(objectMapper.writeValueAsString(v2Nodes));
        flowEntity.setFlowVersion(2);
        flowEntity.setEntryNodeId("COMPLETELY_NEW_V2_ENTRY");

        // User submits answer on their active v1 session — must succeed using pinned v1 snapshot!
        TroubleshootingSessionDto progressed = portalService.submitVersionPinnedAnswer(
                sessionV1.getSessionId(),
                SubmitSessionAnswerRequest.builder().optionKey("YES_SYNCED").notes("Verified NTP").build(),
                userAuth
        );
        assertThat(progressed.getFlowVersion()).isEqualTo(1);
        assertThat(progressed.getCurrentNodeId()).isEqualTo("STEP_2_V1");
        assertThat(progressed.getSessionStatus()).isEqualTo("COMPLETED");
        assertThat(progressed.getFinalOutcome()).isEqualTo("RESOLVED");
    }

    @Test
    @DisplayName("INV-SSP-04 & INV-SSP-05: Escalation preserves full diagnostic context and enforces idempotency key deduplication")
    void shouldPreserveSelfServiceContextOnEscalationAndPreventDuplicateTickets() throws Exception {
        List<TroubleshootingNodeDto> nodes = List.of(
                TroubleshootingNodeDto.builder()
                        .nodeId("N_START")
                        .nodeType("QUESTION")
                        .title("Check Resume File Format")
                        .diagnosticQuestion("What file format is your resume?")
                        .options(List.of(
                                TroubleshootingOptionDto.builder().optionKey("OPT_PDF").label("PDF under 10MB").targetNodeId("N_ESC").build()
                        ))
                        .isTerminal(false)
                        .build(),
                TroubleshootingNodeDto.builder()
                        .nodeId("N_ESC")
                        .nodeType("ESCALATION")
                        .title("Requires Support Investigation")
                        .isTerminal(true)
                        .terminalOutcome("ESCALATED")
                        .build()
        );

        flowStore.put("FLOW-RESUME-01", SupportTroubleshootingFlowEntity.builder()
                .flowId("FLOW-RESUME-01")
                .title("Resume Upload Diagnostic")
                .issueType("UPLOAD_FAILURE")
                .applicableContext("RESUME_DOCUMENTS")
                .targetRole("ALL")
                .lifecycleState("PUBLISHED")
                .entryNodeId("N_START")
                .nodesJson(objectMapper.writeValueAsString(nodes))
                .flowVersion(3)
                .build());

        SelfServiceAuthContext candidateAuth = SelfServiceAuthContext.builder()
                .userId(77L)
                .userEmail("candidate77@hirrapp.com")
                .userName("Elena Rostova")
                .userRole("ROLE_CANDIDATE")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .build();

        TroubleshootingSessionDto session = portalService.startVersionPinnedSession(
                StartTroubleshootingSessionRequest.builder().flowId("FLOW-RESUME-01").build(),
                candidateAuth,
                "127.0.0.1"
        );
        portalService.submitVersionPinnedAnswer(
                session.getSessionId(),
                SubmitSessionAnswerRequest.builder().optionKey("OPT_PDF").notes("Tested on Chrome").build(),
                candidateAuth
        );

        when(ticketService.createTicket(any(CreateTicketRequest.class), eq(77L), eq("candidate77@hirrapp.com"), anyString(), anyString()))
                .thenReturn(TicketDto.builder()
                        .publicReference("TKT-2026-90001")
                        .status("OPEN")
                        .priority("HIGH")
                        .build());

        SelfServiceEscalationRequest escReq = SelfServiceEscalationRequest.builder()
                .idempotencyKey("IDEMP-ESC-77001")
                .selectedCategory("RESUME_DOCUMENTS")
                .featureContext("RESUME_DOCUMENTS")
                .conciseProblemSummary("Resume PDF parser fails with HTTP 422 on valid PDF/A file")
                .stepsAttempted("Flushed browser cache, verified PDF is 1.4MB and not password-protected")
                .confirmedObservations("Parser returns ERR_DOC_PARSE_422")
                .viewedArticleIds(List.of("KB-SSP-102", "KB-SSP-105"))
                .troubleshootingSessionId(session.getSessionId())
                .customerReportedUrgency("HIGH")
                .build();

        // First submission creates the ticket with full context
        SelfServiceEscalationResponseDto firstRes = portalService.escalateToSupportTicket(escReq, candidateAuth, "127.0.0.1");
        assertThat(firstRes.isDeduplicated()).isFalse();
        assertThat(firstRes.getTicketReference()).isEqualTo("TKT-2026-90001");
        assertThat(firstRes.getFlowId()).isEqualTo("FLOW-RESUME-01");
        assertThat(firstRes.getFlowVersion()).isEqualTo(3);
        assertThat(firstRes.getViewedArticleIds()).containsExactly("KB-SSP-102", "KB-SSP-105");

        ArgumentCaptor<CreateTicketRequest> captor = ArgumentCaptor.forClass(CreateTicketRequest.class);
        verify(ticketService, times(1)).createTicket(captor.capture(), eq(77L), anyString(), anyString(), anyString());
        String description = captor.getValue().getDescription();
        assertThat(description)
                .contains("KB-SSP-102, KB-SSP-105")
                .contains("FLOW-RESUME-01")
                .contains("Version: v3")
                .contains("PDF under 10MB")
                .contains("ERR_DOC_PARSE_422");

        // Second submission with the same idempotencyKey returns the existing ticket without creating a duplicate
        SelfServiceEscalationResponseDto secondRes = portalService.escalateToSupportTicket(escReq, candidateAuth, "127.0.0.1");
        assertThat(secondRes.isDeduplicated()).isTrue();
        assertThat(secondRes.getTicketReference()).isEqualTo("TKT-2026-90001");
        verify(ticketService, times(1)).createTicket(any(), anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("INV-SSP-08: Auditor Zero-Mutation Guard blocks mutations while effectiveness report computes real operational gaps")
    void shouldEnforceAuditorZeroMutationAndComputeRealEffectivenessMetrics() {
        seedArticle("KB-EFF-01", "Overdue Billing Guide", "Outdated invoice tax instructions",
                "Content body", "PUBLIC", "GLOBAL", null, "SUBSCRIPTION_BILLING", "ALL", 5);
        // Mark KB-EFF-01 review overdue
        metadataStore.get("KB-EFF-01").setNextReviewDueAt(Instant.now().minus(5, ChronoUnit.DAYS));

        when(metadataRepository.findByNextReviewDueAtBefore(any(Instant.class)))
                .thenReturn(List.of(metadataStore.get("KB-EFF-01")));
        when(feedbackRepository.countByArticleIdAndIsHelpfulTrue("KB-EFF-01")).thenReturn(1L);
        when(feedbackRepository.countByArticleIdAndIsHelpfulFalse("KB-EFF-01")).thenReturn(4L);

        SelfServiceAuthContext auditorAuth = SelfServiceAuthContext.builder()
                .userId(900L)
                .userEmail("auditor@hirrapp.com")
                .userRole("ROLE_SUPPORT_AUDITOR")
                .authenticated(true)
                .auditor(true)
                .build();

        // Auditor is blocked from feedback, lifecycle changes, and ticket escalation
        assertThatThrownBy(() -> portalService.submitArticleFeedback(
                "KB-EFF-01",
                SubmitArticleFeedbackRequest.builder().helpful(false).category("OUTDATED").build(),
                auditorAuth,
                "127.0.0.1"
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Auditor Zero-Mutation Guard");

        assertThatThrownBy(() -> portalService.manageArticleLifecycle(
                ArticleGovernanceLifecycleRequest.builder().action("ARCHIVE").articleId("KB-EFF-01").build(),
                auditorAuth
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Auditor Zero-Mutation Guard");

        // Record a zero-result search by a candidate
        SelfServiceAuthContext candidateAuth = SelfServiceAuthContext.builder()
                .userId(12L)
                .userEmail("cand12@hirrapp.com")
                .userRole("ROLE_CANDIDATE")
                .authenticated(true)
                .build();

        SelfServiceSearchResponseDto zeroRes = portalService.searchArticles(
                "nonexistent quantum blockchain feature", null, null, null, 0, 10, candidateAuth);
        assertThat(zeroRes.getTotalResults()).isZero();
        assertThat(zeroRes.getEmptyResultGuidance()).isNotBlank();

        // Auditor CAN read effectiveness report
        SelfServiceEffectivenessReportDto report = portalService.getEffectivenessReport(auditorAuth);
        assertThat(report.getTotalPublishedArticles()).isEqualTo(1L);
        assertThat(report.getOverdueReviewArticlesCount()).isEqualTo(1L);
        assertThat(report.getZeroResultSearchesCount()).isEqualTo(1L);
        assertThat(report.getArticlesWithNegativeFeedback()).hasSize(1);
    }

    private void seedArticle(
            String articleId,
            String title,
            String summary,
            String content,
            String visibilityScope,
            String scopeType,
            String scopeId,
            String supportedFeature,
            String intendedAudience,
            int viewCount
    ) {
        SupportKnowledgeArticleEntity entity = SupportKnowledgeArticleEntity.builder()
                .articleId(articleId)
                .slug(articleId.toLowerCase(Locale.ROOT))
                .title(title)
                .summary(summary)
                .content(content)
                .articleType("TROUBLESHOOTING_GUIDE")
                .lifecycleState("PUBLISHED")
                .visibilityScope(visibilityScope)
                .scopeType(scopeType)
                .scopeId(scopeId)
                .primaryCategory(supportedFeature)
                .tagsCsv(supportedFeature.toLowerCase(Locale.ROOT))
                .viewCount(viewCount)
                .authorId("100")
                .authorName("support.author@hirrapp.com")
                .lastModifiedBy("support.author@hirrapp.com")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .version(1L)
                .build();
        articleStore.put(articleId, entity);

        SelfServiceArticleMetadataEntity meta = SelfServiceArticleMetadataEntity.builder()
                .articleId(articleId)
                .supportedFeature(supportedFeature)
                .intendedAudience(intendedAudience)
                .applicableProductVersion("2026.1")
                .lastReviewedAt(Instant.now().minus(2, ChronoUnit.DAYS))
                .nextReviewDueAt(Instant.now().plus(88, ChronoUnit.DAYS))
                .reviewerId("200")
                .reviewerName("support.reviewer@hirrapp.com")
                .build();
        metadataStore.put(articleId, meta);
    }
}

