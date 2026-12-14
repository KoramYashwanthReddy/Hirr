package com.hyrrapp.modules.pipeline.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.application.service.RecruitmentPipelineService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.featureflag.dto.RolloutResponse;
import com.hyrrapp.modules.featureflag.entity.RolloutStatus;
import com.hyrrapp.modules.featureflag.service.RolloutService;
import com.hyrrapp.modules.pipeline.dto.EnterprisePipelineDtos.*;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class EnterprisePipelineService {

    public static final String DOMAIN_CANDIDATE_APPLICATIONS = "CANDIDATE_APPLICATIONS";
    public static final String DOMAIN_RECRUITMENT_APPLICATIONS = "RECRUITMENT_APPLICATIONS";
    public static final String DOMAIN_COMPANY_VERIFICATIONS = "COMPANY_VERIFICATIONS";
    public static final String DOMAIN_FEATURE_ROLLOUTS = "FEATURE_ROLLOUTS";
    public static final String DOMAIN_SUPPORT_TICKETS = "SUPPORT_TICKETS";

    private final ApplicationPipelineService applicationPipelineService;
    private final RecruitmentPipelineService recruitmentPipelineService;
    private final CompanyVerificationCaseRepository verificationCaseRepository;
    private final RolloutService rolloutService;
    private final SupportTicketRepository supportTicketRepository;
    private final JobPostingRepository jobPostingRepository;

    @Transactional(readOnly = true)
    public List<PipelineDomainOption> getAuthorizedDomains(UserPrincipal principal) {
        Set<String> roles = extractRoles(principal);
        List<PipelineDomainOption> domains = new ArrayList<>();

        if (isSystemRole(roles)) {
            domains.add(new PipelineDomainOption(DOMAIN_COMPANY_VERIFICATIONS, "Company Verification Pipeline", "Verification cases across review, compliance, and approval stages", "SYSTEM"));
            domains.add(new PipelineDomainOption(DOMAIN_FEATURE_ROLLOUTS, "Feature Rollout Pipeline", "Canary feature rollouts across draft, active, paused, and stopped stages", "SYSTEM"));
            domains.add(new PipelineDomainOption(DOMAIN_SUPPORT_TICKETS, "Support Operations Pipeline", "Customer & tenant support tickets across triage and resolution stages", "SYSTEM"));
            domains.add(new PipelineDomainOption(DOMAIN_RECRUITMENT_APPLICATIONS, "Platform Recruitment Pipeline", "Cross-tenant job applications across hiring workflow stages", "SYSTEM"));
        } else if (isCompanyRole(roles)) {
            domains.add(new PipelineDomainOption(DOMAIN_RECRUITMENT_APPLICATIONS, "Recruitment Pipeline", "Company candidate applications across screening, interview, and offer stages", "COMPANY"));
        } else {
            domains.add(new PipelineDomainOption(DOMAIN_CANDIDATE_APPLICATIONS, "My Application Pipeline", "Your submitted job applications across every hiring stage", "USER"));
        }
        return domains;
    }

    @Transactional(readOnly = true)
    public EnterprisePipelineBoardResponse getBoard(UserPrincipal principal, String requestedDomain, Long jobId, String search, String priority) {
        List<PipelineDomainOption> authorized = getAuthorizedDomains(principal);
        if (authorized.isEmpty()) {
            throw new AccessDeniedException("No pipeline domains available for your role.");
        }
        String domainKey = (requestedDomain != null && !requestedDomain.isBlank())
                ? requestedDomain.trim().toUpperCase()
                : authorized.get(0).getDomainKey();

        PipelineDomainOption activeDomain = authorized.stream()
                .filter(d -> d.getDomainKey().equals(domainKey))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException("Pipeline domain not authorized: " + domainKey));

        String q = search != null ? search.trim().toLowerCase() : "";
        String prio = priority != null && !priority.equalsIgnoreCase("ALL") ? priority.trim().toUpperCase() : "";
        List<PipelineJobOption> availableJobs = new ArrayList<>();
        String[] selectedJobTitle = new String[1];

        List<PipelineColumnDto> columns = switch (domainKey) {
            case DOMAIN_CANDIDATE_APPLICATIONS -> buildCandidateColumns(principal.getUsername(), q);
            case DOMAIN_RECRUITMENT_APPLICATIONS -> buildRecruitmentColumns(principal.getUsername(), jobId, search, availableJobs, selectedJobTitle);
            case DOMAIN_COMPANY_VERIFICATIONS -> buildVerificationColumns(q, prio);
            case DOMAIN_FEATURE_ROLLOUTS -> buildRolloutColumns(q);
            case DOMAIN_SUPPORT_TICKETS -> buildTicketColumns(q, prio);
            default -> throw new BadRequestException("Unsupported pipeline domain: " + domainKey);
        };

        long total = columns.stream().mapToLong(PipelineColumnDto::getCount).sum();
        return EnterprisePipelineBoardResponse.builder()
                .domainKey(activeDomain.getDomainKey())
                .domainLabel(activeDomain.getLabel())
                .activeRole(extractPrimaryRole(principal))
                .selectedJobId(jobId)
                .selectedJobTitle(selectedJobTitle[0])
                .totalItems(total)
                .availableDomains(authorized)
                .availableJobs(availableJobs)
                .columns(columns)
                .build();
    }

    @Transactional
    public PipelineCardDto transition(UserPrincipal principal, PipelineTransitionRequest request) {
        String domainKey = request.getDomainKey().trim().toUpperCase();
        boolean allowed = getAuthorizedDomains(principal).stream().anyMatch(d -> d.getDomainKey().equals(domainKey));
        if (!allowed) {
            throw new AccessDeniedException("Pipeline transition not authorized for domain: " + domainKey);
        }

        return switch (domainKey) {
            case DOMAIN_CANDIDATE_APPLICATIONS -> transitionCandidateApplication(principal.getUsername(), request);
            case DOMAIN_RECRUITMENT_APPLICATIONS -> transitionRecruitmentApplication(principal.getUsername(), request);
            case DOMAIN_COMPANY_VERIFICATIONS -> transitionVerificationCase(request);
            case DOMAIN_FEATURE_ROLLOUTS -> transitionRollout(principal, request);
            case DOMAIN_SUPPORT_TICKETS -> transitionSupportTicket(request);
            default -> throw new BadRequestException("Unsupported pipeline domain: " + domainKey);
        };
    }

    private List<PipelineColumnDto> buildCandidateColumns(String email, String q) {
        ApplicationPipelineResponse pipeline = applicationPipelineService.getPipeline(email);
        Map<String, List<JobApplicationResponse>> buckets = new LinkedHashMap<>();
        buckets.put("APPLIED", pipeline.getApplied());
        buckets.put("SCREENING", pipeline.getScreening());
        buckets.put("INTERVIEW", pipeline.getInterview());
        buckets.put("OFFER", pipeline.getOffer());
        buckets.put("REJECTED", pipeline.getRejected());
        buckets.put("WITHDRAWN", pipeline.getWithdrawn());

        List<PipelineColumnDto> columns = new ArrayList<>();
        buckets.forEach((stage, list) -> {
            List<PipelineCardDto> cards = list.stream()
                    .filter(a -> q.isEmpty() || contains(a.getJobTitle(), q) || contains(a.getCompanyName(), q))
                    .map(a -> PipelineCardDto.builder()
                            .id(a.getId())
                            .referenceCode("APP-" + a.getId())
                            .title(a.getJobTitle() != null ? a.getJobTitle() : "Application #" + a.getId())
                            .subtitle(a.getCompanyName())
                            .stageKey(stage)
                            .priority("STANDARD")
                            .tenantOrOrg(a.getCompanyName())
                            .updatedAt(a.getUpdatedAt() != null ? a.getUpdatedAt().toString() : null)
                            .allowedNextStages(stage.equals("WITHDRAWN") ? List.of() : List.of("WITHDRAWN"))
                            .metadata(Map.of("Status", stage))
                            .build())
                    .toList();
            columns.add(PipelineColumnDto.builder().stageKey(stage).label(formatLabel(stage)).count(cards.size()).cards(cards).build());
        });
        return columns;
    }

    private List<PipelineColumnDto> buildRecruitmentColumns(
            String email, Long jobId, String search, List<PipelineJobOption> availableJobs, String[] selectedJobTitle) {
        PipelineBoardResponse board;
        try {
            board = recruitmentPipelineService.getPipelineBoard(null, jobId, null, null, null, null, search, 0, 100, email);
        } catch (com.hyrrapp.common.exception.UnauthorizedException ex) {
            return List.of();
        }
        selectedJobTitle[0] = board.getJobTitle();
        if (board.getCompanyId() != null) {
            for (JobPosting jp : jobPostingRepository.findByCompanyId(board.getCompanyId())) {
                availableJobs.add(new PipelineJobOption(jp.getId(), jp.getTitle(), jp.getStatus()));
            }
            availableJobs.sort(Comparator.comparing(PipelineJobOption::getTitle, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        }
        List<String> allStages = board.getColumns().stream().map(PipelineStageColumnDto::getStageCode).toList();
        return board.getColumns().stream().map(col -> {
            List<PipelineCardDto> cards = col.getApplications().stream().map(c -> PipelineCardDto.builder()
                    .id(c.getId())
                    .referenceCode(c.getAppId() != null ? c.getAppId() : "APP-" + c.getId())
                    .title(c.getName() != null ? c.getName() : "Candidate #" + c.getId())
                    .subtitle(c.getJob())
                    .stageKey(col.getStageCode())
                    .priority(c.isNextActionOverdue() ? "HIGH" : "STANDARD")
                    .assignee(c.getAssignedRecruiterName())
                    .tenantOrOrg(board.getCompanyName())
                    .updatedAt(c.getAppliedAt() != null ? c.getAppliedAt().toString() : null)
                    .allowedNextStages(allStages.stream().filter(s -> !s.equals(col.getStageCode())).toList())
                    .metadata(Map.of("Match", c.getMatchScore() != null ? c.getMatchScore() + "%" : "—"))
                    .build()).toList();
            return PipelineColumnDto.builder().stageKey(col.getStageCode()).label(col.getStageName() != null ? col.getStageName() : formatLabel(col.getStageCode())).count(cards.size()).cards(cards).build();
        }).toList();
    }

    private List<PipelineColumnDto> buildVerificationColumns(String q, String prio) {
        List<CompanyVerificationCase> all = verificationCaseRepository.findAll(PageRequest.of(0, 150, Sort.by(Sort.Direction.DESC, "updatedAt"))).getContent();
        List<VerificationCaseStatus> stages = List.of(VerificationCaseStatus.SUBMITTED, VerificationCaseStatus.UNDER_REVIEW, VerificationCaseStatus.DOCUMENTS_REQUIRED, VerificationCaseStatus.FINAL_REVIEW, VerificationCaseStatus.APPROVED, VerificationCaseStatus.REJECTED);
        List<String> stageNames = stages.stream().map(Enum::name).toList();
        return stages.stream().map(st -> {
            List<PipelineCardDto> cards = all.stream()
                    .filter(c -> c.getStatus() == st)
                    .filter(c -> q.isEmpty() || contains(c.getCaseNumber(), q) || (c.getCompany() != null && contains(c.getCompany().getName(), q)))
                    .filter(c -> prio.isEmpty() || prio.equalsIgnoreCase(c.getPriority()))
                    .map(c -> PipelineCardDto.builder()
                            .id(c.getId())
                            .referenceCode(c.getCaseNumber())
                            .title(c.getCompany() != null ? c.getCompany().getName() : c.getCaseNumber())
                            .subtitle("Stage: " + (c.getCurrentStage() != null ? c.getCurrentStage().name() : "REVIEW"))
                            .stageKey(st.name())
                            .priority(c.getPriority() != null ? c.getPriority() : "MEDIUM")
                            .assignee(c.getAssignedReviewer() != null ? c.getAssignedReviewer().getEmail() : null)
                            .tenantOrOrg(c.getCompany() != null ? c.getCompany().getName() : null)
                            .updatedAt(c.getUpdatedAt() != null ? c.getUpdatedAt().toString() : null)
                            .allowedNextStages(stageNames.stream().filter(s -> !s.equals(st.name())).toList())
                            .metadata(Map.of("Case", c.getCaseNumber() != null ? c.getCaseNumber() : "—"))
                            .build()).toList();
            return PipelineColumnDto.builder().stageKey(st.name()).label(formatLabel(st.name())).count(cards.size()).cards(cards).build();
        }).toList();
    }

    private List<PipelineColumnDto> buildRolloutColumns(String q) {
        List<RolloutResponse> all = rolloutService.getRollouts(null, null, null, null, q.isEmpty() ? null : q, PageRequest.of(0, 150)).getContent();
        return Arrays.stream(RolloutStatus.values()).map(st -> {
            List<PipelineCardDto> cards = all.stream()
                    .filter(r -> r.getStatus() == st)
                    .map(r -> PipelineCardDto.builder()
                            .id(r.getId())
                            .referenceCode(r.getFeatureFlagKey())
                            .title(r.getName())
                            .subtitle(r.getFeatureFlagKey() + " • " + r.getRolloutPercentage() + "%")
                            .stageKey(st.name())
                            .priority(r.getRolloutUnit() != null ? r.getRolloutUnit().name() : "USER")
                            .tenantOrOrg(r.getEnvironmentKey())
                            .updatedAt(r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : null)
                            .allowedNextStages(allowedRolloutTransitions(st))
                            .metadata(Map.of("Allocation", r.getRolloutPercentage() + "%", "Env", r.getEnvironmentKey() != null ? r.getEnvironmentKey() : "—"))
                            .build()).toList();
            return PipelineColumnDto.builder().stageKey(st.name()).label(formatLabel(st.name())).count(cards.size()).cards(cards).build();
        }).toList();
    }

    private List<PipelineColumnDto> buildTicketColumns(String q, String prio) {
        List<SupportTicketEntity> all = supportTicketRepository.findAll(PageRequest.of(0, 150, Sort.by(Sort.Direction.DESC, "id"))).getContent();
        Set<String> stageSet = new LinkedHashSet<>(List.of("OPEN", "IN_PROGRESS", "PENDING", "RESOLVED", "CLOSED"));
        all.forEach(t -> { if (t.getStatus() != null && !t.getStatus().isBlank()) stageSet.add(t.getStatus().toUpperCase()); });
        List<String> stageList = new ArrayList<>(stageSet);
        return stageList.stream().map(st -> {
            List<PipelineCardDto> cards = all.stream()
                    .filter(t -> st.equalsIgnoreCase(t.getStatus()))
                    .filter(t -> q.isEmpty() || contains(t.getSubject(), q) || contains(t.getPublicReference(), q) || contains(t.getRequesterEmail(), q))
                    .filter(t -> prio.isEmpty() || prio.equalsIgnoreCase(t.getPriority()))
                    .map(t -> PipelineCardDto.builder()
                            .id(t.getId())
                            .referenceCode(t.getPublicReference())
                            .title(t.getSubject())
                            .subtitle(t.getRequesterEmail())
                            .stageKey(st)
                            .priority(t.getPriority() != null ? t.getPriority() : "MEDIUM")
                            .tenantOrOrg(t.getCompanyId())
                            .allowedNextStages(stageList.stream().filter(s -> !s.equals(st)).toList())
                            .metadata(Map.of("Channel", t.getChannel() != null ? t.getChannel() : "WEB"))
                            .build()).toList();
            return PipelineColumnDto.builder().stageKey(st).label(formatLabel(st)).count(cards.size()).cards(cards).build();
        }).toList();
    }

    private PipelineCardDto transitionCandidateApplication(String email, PipelineTransitionRequest req) {
        ApplicationStatus next = ApplicationStatus.valueOf(req.getTargetStage().trim().toUpperCase());
        JobApplicationResponse res = applicationPipelineService.updateStatus(req.getItemId(), next, email);
        return PipelineCardDto.builder().id(res.getId()).referenceCode("APP-" + res.getId()).title(res.getJobTitle()).stageKey(next.name()).build();
    }

    private PipelineCardDto transitionRecruitmentApplication(String email, PipelineTransitionRequest req) {
        PipelineStageMoveRequest move = new PipelineStageMoveRequest();
        move.setApplicationId(req.getItemId());
        move.setToStage(req.getTargetStage().trim().toUpperCase());
        move.setNotes(req.getNotes());
        JobApplicationResponse res = recruitmentPipelineService.moveApplicationStage(req.getItemId(), move, email);
        return PipelineCardDto.builder().id(res.getId()).referenceCode("APP-" + res.getId()).title(res.getJobTitle()).stageKey(move.getToStage()).build();
    }

    private PipelineCardDto transitionVerificationCase(PipelineTransitionRequest req) {
        CompanyVerificationCase entity = verificationCaseRepository.findById(req.getItemId())
                .orElseThrow(() -> new ResourceNotFoundException("CompanyVerificationCase", "id", req.getItemId()));
        VerificationCaseStatus next = VerificationCaseStatus.valueOf(req.getTargetStage().trim().toUpperCase());
        entity.setStatus(next);
        if (req.getNotes() != null && !req.getNotes().isBlank()) entity.setNotes(req.getNotes());
        verificationCaseRepository.save(entity);
        return PipelineCardDto.builder().id(entity.getId()).referenceCode(entity.getCaseNumber()).title(entity.getCaseNumber()).stageKey(next.name()).build();
    }

    private PipelineCardDto transitionRollout(UserPrincipal principal, PipelineTransitionRequest req) {
        RolloutStatus target = RolloutStatus.valueOf(req.getTargetStage().trim().toUpperCase());
        RolloutResponse current = rolloutService.getRolloutById(req.getItemId());
        RolloutResponse updated = switch (target) {
            case ACTIVE -> current.getStatus() == RolloutStatus.PAUSED
                    ? rolloutService.resumeRollout(req.getItemId(), principal.getId(), principal.getUsername())
                    : rolloutService.activateRollout(req.getItemId(), principal.getId(), principal.getUsername());
            case PAUSED -> rolloutService.pauseRollout(req.getItemId(), principal.getId(), principal.getUsername());
            case STOPPED -> rolloutService.stopRollout(req.getItemId(), principal.getId(), principal.getUsername());
            case ARCHIVED -> rolloutService.archiveRollout(req.getItemId(), principal.getId(), principal.getUsername());
            case DRAFT -> throw new BadRequestException("Cannot transition rollout back to DRAFT");
        };
        return PipelineCardDto.builder().id(updated.getId()).referenceCode(updated.getFeatureFlagKey()).title(updated.getName()).stageKey(updated.getStatus().name()).build();
    }

    private PipelineCardDto transitionSupportTicket(PipelineTransitionRequest req) {
        SupportTicketEntity ticket = supportTicketRepository.findById(req.getItemId())
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", req.getItemId()));
        String next = req.getTargetStage().trim().toUpperCase();
        ticket.setStatus(next);
        supportTicketRepository.save(ticket);
        return PipelineCardDto.builder().id(ticket.getId()).referenceCode(ticket.getPublicReference()).title(ticket.getSubject()).stageKey(next).build();
    }

    private List<String> allowedRolloutTransitions(RolloutStatus st) {
        return switch (st) {
            case DRAFT -> List.of("ACTIVE", "ARCHIVED");
            case ACTIVE -> List.of("PAUSED", "STOPPED");
            case PAUSED -> List.of("ACTIVE", "STOPPED", "ARCHIVED");
            case STOPPED -> List.of("ACTIVE", "ARCHIVED");
            case ARCHIVED -> List.of();
        };
    }

    private Set<String> extractRoles(UserPrincipal p) {
        Set<String> out = new HashSet<>();
        if (p == null) return out;
        for (GrantedAuthority auth : p.getAuthorities()) {
            String name = auth.getAuthority();
            if (name != null) out.add(name.replaceFirst("^ROLE_", "").toUpperCase());
        }
        return out;
    }

    private String extractPrimaryRole(UserPrincipal p) {
        return extractRoles(p).stream().findFirst().orElse("USER");
    }

    private boolean isSystemRole(Set<String> r) {
        return r.stream().anyMatch(x -> x.equals("SUPER_ADMIN") || x.equals("SYSTEM_ADMIN") || x.equals("ADMIN")
                || x.endsWith("_ADMIN") && !x.equals("COMPANY_ADMIN")
                || x.startsWith("SUPPORT_") || x.startsWith("BILLING_") || x.contains("SPECIALIST") || x.contains("MANAGER") && !x.equals("HIRING_MANAGER"));
    }

    private boolean isCompanyRole(Set<String> r) {
        return r.stream().anyMatch(x -> x.equals("COMPANY_OWNER") || x.equals("COMPANY_ADMIN")
                || x.equals("RECRUITER") || x.equals("HIRING_MANAGER") || x.equals("INTERVIEWER"));
    }

    private boolean contains(String haystack, String needle) {
        return haystack != null && haystack.toLowerCase().contains(needle);
    }

    private String formatLabel(String raw) {
        return Arrays.stream(raw.split("_"))
                .map(w -> w.isEmpty() ? w : w.charAt(0) + w.substring(1).toLowerCase())
                .reduce((a, b) -> a + " " + b).orElse(raw);
    }
}
