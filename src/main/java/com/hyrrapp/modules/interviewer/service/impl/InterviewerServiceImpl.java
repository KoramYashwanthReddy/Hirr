package com.hyrrapp.modules.interviewer.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.repository.*;
import com.hyrrapp.modules.interviewer.dto.*;
import com.hyrrapp.modules.interviewer.service.InterviewerService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewerServiceImpl implements InterviewerService {

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final InterviewEvaluationDraftRepository evaluationDraftRepository;
    private final InterviewNoteRepository interviewNoteRepository;
    private final UserRepository userRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CacheInvalidationService cacheInvalidationService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getInterviewerDashboard(UserPrincipal principal, Long companyId) {
        User currentUser = getCurrentUser(principal);
        validateCompanyMembershipIfPresent(currentUser.getId(), companyId);

        List<Interview> allInterviews = interviewRepository.findAll();
        List<Interview> assignedInterviews = allInterviews.stream()
                .filter(i -> isUserAssignedToInterview(i, currentUser))
                .filter(i -> companyId == null || isInterviewInCompany(i, companyId))
                .sorted(Comparator.comparing(Interview::getScheduledAt))
                .toList();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

        List<Interview> todayInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED &&
                        !i.getScheduledAt().isBefore(now.minusHours(1)) &&
                        !i.getScheduledAt().isAfter(endOfToday))
                .toList();

        List<Interview> upcomingInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt().isAfter(now))
                .toList();

        List<Interview> pendingEvaluations = assignedInterviews.stream()
                .filter(i -> (i.getStatus() == InterviewStatus.COMPLETED || i.getScheduledAt().isBefore(now)) &&
                        !interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), currentUser.getId()))
                .toList();

        long completedInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.COMPLETED &&
                        interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), currentUser.getId()))
                .count();

        long totalHandled = completedInterviews + pendingEvaluations.size();
        int completionRate = totalHandled > 0 ? (int) Math.round(((double) completedInterviews / totalHandled) * 100.0) : 100;

        Map<String, Object> kpis = new HashMap<>();
        kpis.put("todayInterviews", todayInterviews.size());
        kpis.put("upcomingInterviews", upcomingInterviews.size());
        kpis.put("pendingEvaluations", pendingEvaluations.size());
        kpis.put("completedInterviews", completedInterviews);
        kpis.put("interviewCompletionRate", completionRate);
        kpis.put("thisWeekCount", assignedInterviews.size());
        kpis.put("feedbackPendingCount", pendingEvaluations.size());

        Map<String, Object> nextInterview = null;
        if (!upcomingInterviews.isEmpty()) {
            Interview next = upcomingInterviews.get(0);
            JobApplication app = next.getApplication();
            nextInterview = new HashMap<>();
            nextInterview.put("id", next.getId());
            nextInterview.put("time", next.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a")));
            nextInterview.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            nextInterview.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            nextInterview.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            nextInterview.put("round", next.getRound() != null ? next.getRound().name() : "Technical Interview");
            nextInterview.put("duration", (next.getDurationMinutes() != null ? next.getDurationMinutes() : 45) + " minutes");
            nextInterview.put("meetingUrl", next.getMeetingLink() != null ? next.getMeetingLink() : "/app/interviewer/interview-details/?id=" + next.getId());
        }

        List<Map<String, Object>> todayList = todayInterviews.stream().map(iv -> {
            JobApplication app = iv.getApplication();
            Map<String, Object> map = new HashMap<>();
            map.put("id", iv.getId());
            map.put("time", iv.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a")));
            map.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            map.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            map.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            map.put("round", iv.getRound() != null ? iv.getRound().name() : "Technical");
            map.put("status", iv.getStatus() != null ? iv.getStatus().name() : "Scheduled");
            map.put("meetingUrl", iv.getMeetingLink() != null ? iv.getMeetingLink() : "/app/interviewer/interview-details/?id=" + iv.getId());
            return map;
        }).toList();

        List<Map<String, Object>> pendingEvalList = pendingEvaluations.stream().map(iv -> {
            JobApplication app = iv.getApplication();
            Map<String, Object> map = new HashMap<>();
            map.put("id", iv.getId());
            map.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            map.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            map.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            map.put("round", iv.getRound() != null ? iv.getRound().name() : "Technical");
            map.put("date", iv.getScheduledAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")));
            return map;
        }).toList();

        Map<String, Object> stats = new HashMap<>();
        stats.put("assignedInterviews", assignedInterviews.size());
        stats.put("pendingEvaluations", pendingEvaluations.size());
        stats.put("kpis", kpis);
        stats.put("nextInterview", nextInterview);
        stats.put("todayInterviewsList", todayList);
        stats.put("pendingEvaluationsList", pendingEvalList);

        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public SidebarSummaryResponse getSidebarSummary(UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

        List<Interview> assigned = interviewRepository.findAll().stream()
                .filter(i -> isUserAssignedToInterview(i, currentUser))
                .toList();

        long todayCount = assigned.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED &&
                        !i.getScheduledAt().isBefore(now.minusHours(1)) &&
                        !i.getScheduledAt().isAfter(endOfToday))
                .count();

        long pendingEval = assigned.stream()
                .filter(i -> (i.getStatus() == InterviewStatus.COMPLETED || i.getScheduledAt().isBefore(now)) &&
                        !interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), currentUser.getId()))
                .count();

        return SidebarSummaryResponse.builder()
                .todayInterviews(todayCount)
                .pendingEvaluations(pendingEval)
                .unreadNotifications(0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewResponse> getMyInterviews(int page, int size, String filter, String status, String search, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));

        Specification<Interview> spec = (root, jpaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (currentUser.getRole() == Role.INTERVIEWER) {
                predicates.add(cb.equal(root.get("interviewer").get("id"), currentUser.getId()));
            }

            String effectiveFilter = (filter != null && !filter.isBlank()) ? filter.trim().toLowerCase() : "";
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

            if ("today".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.SCHEDULED));
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), now.minusHours(1)));
                predicates.add(cb.lessThanOrEqualTo(root.get("scheduledAt"), endOfToday));
            } else if ("upcoming".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.SCHEDULED));
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), now));
            } else if ("completed".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.COMPLETED));
            } else if ("cancelled".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.CANCELLED));
            } else if (status != null && !status.isBlank()) {
                try {
                    InterviewStatus st = InterviewStatus.valueOf(status.trim().toUpperCase());
                    predicates.add(cb.equal(root.get("status"), st));
                } catch (IllegalArgumentException ignored) {}
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate candMatch = cb.like(cb.lower(root.get("application").get("user").get("name")), pattern);
                Predicate jobMatch = cb.like(cb.lower(root.get("application").get("jobTitle")), pattern);
                predicates.add(cb.or(candMatch, jobMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Interview> interviews = interviewRepository.findAll(spec, pageable);
        List<InterviewResponse> dtoList = interviews.getContent().stream()
                .map(InterviewResponse::fromEntity)
                .toList();

        return PageResponse.of(new PageImpl<>(dtoList, pageable, interviews.getTotalElements()));
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewDetails(Long interviewId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);
        return InterviewResponse.fromEntity(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewerJobContextDto getJobContext(Long interviewId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        JobApplication app = interview.getApplication();
        Long jobId = app != null ? app.getJobId() : null;
        JobPosting job = null;
        if (jobId != null) {
            job = jobPostingRepository.findById(jobId).orElse(null);
        }

        List<String> skillsList = new ArrayList<>();
        if (job != null && job.getSkills() != null && !job.getSkills().isBlank()) {
            skillsList = Arrays.stream(job.getSkills().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .toList();
        }

        List<String> criteria = List.of(
                "Technical Competency & Code Quality",
                "Problem Solving & Analytical Ability",
                "Communication & Articulation",
                "System Architecture & Scaling Principles",
                "Cultural & Behavioral Alignment"
        );

        return InterviewerJobContextDto.builder()
                .jobId(job != null ? job.getId() : (app != null ? app.getJobId() : null))
                .title(job != null ? job.getTitle() : (app != null ? app.getJobTitle() : "Software Engineer"))
                .subtitle(job != null ? job.getSubtitle() : null)
                .department(job != null ? job.getDepartment() : "Engineering")
                .employmentType(job != null ? job.getEmploymentType() : (app != null && app.getEmploymentType() != null ? app.getEmploymentType().name() : "FULL_TIME"))
                .location(job != null ? job.getLocation() : (app != null ? app.getLocation() : "Remote"))
                .experienceLevel(job != null ? job.getExperienceLevel() : "Mid-Senior Level")
                .description(job != null ? job.getDescription() : "Standard technical position")
                .responsibilities(job != null ? job.getResponsibilities() : null)
                .skills(skillsList)
                .companyName(job != null ? job.getCompany() : (app != null ? app.getCompanyName() : "HirrApp"))
                .openingsCount(job != null ? job.getOpeningsCount() : 1)
                .interviewStage(interview.getStage() != null ? interview.getStage() : (interview.getRound() != null ? interview.getRound().name() : "Technical Interview"))
                .evaluationCriteria(criteria)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewerCandidateDto> getAssignedCandidates(String search, String job, int page, int size, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        List<Interview> assigned = interviewRepository.findAll().stream()
                .filter(i -> isUserAssignedToInterview(i, currentUser))
                .toList();

        Map<Long, InterviewerCandidateDto> candidateMap = new LinkedHashMap<>();

        for (Interview iv : assigned) {
            JobApplication app = iv.getApplication();
            if (app == null || app.getUser() == null) continue;
            User cand = app.getUser();

            if (search != null && !search.isBlank()) {
                String q = search.trim().toLowerCase();
                boolean matches = (cand.getName() != null && cand.getName().toLowerCase().contains(q)) ||
                                  (cand.getEmail() != null && cand.getEmail().toLowerCase().contains(q)) ||
                                  (app.getJobTitle() != null && app.getJobTitle().toLowerCase().contains(q));
                if (!matches) continue;
            }

            if (job != null && !job.isBlank()) {
                String jFilter = job.trim().toLowerCase();
                if (app.getJobTitle() == null || !app.getJobTitle().toLowerCase().contains(jFilter)) {
                    continue;
                }
            }

            String dateStr = iv.getScheduledAt() != null ? iv.getScheduledAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : "";
            String timeStr = iv.getScheduledAt() != null ? iv.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a")) : "";

            InterviewerCandidateDto dto = InterviewerCandidateDto.builder()
                    .id(cand.getId())
                    .candidateId(cand.getId())
                    .name(cand.getName() != null ? cand.getName() : cand.getEmail())
                    .email(cand.getEmail())
                    .position(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                    .experience("2+ Years")
                    .location(app.getLocation() != null ? app.getLocation() : "Remote")
                    .round(iv.getRound() != null ? iv.getRound().name() : "Technical Round")
                    .date(dateStr)
                    .time(timeStr)
                    .status(iv.getStatus() != null ? iv.getStatus().name() : "Scheduled")
                    .interviewId(iv.getId())
                    .applicationId(app.getId())
                    .build();

            candidateMap.put(cand.getId(), dto);
        }

        List<InterviewerCandidateDto> allFiltered = new ArrayList<>(candidateMap.values());
        int start = Math.min(page * size, allFiltered.size());
        int end = Math.min(start + size, allFiltered.size());
        List<InterviewerCandidateDto> pageContent = allFiltered.subList(start, end);

        PageRequest pageable = PageRequest.of(page, size);
        return PageResponse.of(new PageImpl<>(pageContent, pageable, allFiltered.size()));
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewerCandidateDetailDto getCandidateDetail(Long candidateId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);

        List<Interview> candidateInterviews = interviewRepository.findAll().stream()
                .filter(i -> i.getApplication() != null && i.getApplication().getUser() != null && i.getApplication().getUser().getId().equals(candidateId))
                .toList();

        if (candidateInterviews.isEmpty()) {
            throw new ResourceNotFoundException("Candidate not found with id: " + candidateId);
        }

        boolean hasAccess = currentUser.getRole() == Role.ADMIN ||
                            currentUser.getRole() == Role.SUPER_ADMIN ||
                            currentUser.getRole() == Role.COMPANY_OWNER ||
                            currentUser.getRole() == Role.COMPANY_ADMIN ||
                            currentUser.getRole() == Role.RECRUITER ||
                            candidateInterviews.stream().anyMatch(i -> isUserAssignedToInterview(i, currentUser));

        if (!hasAccess) {
            throw new AccessDeniedException("Access denied: You do not have an assigned interview with candidate ID " + candidateId);
        }

        Interview currentIv = candidateInterviews.stream()
                .filter(i -> isUserAssignedToInterview(i, currentUser))
                .findFirst()
                .orElse(candidateInterviews.get(0));

        JobApplication app = currentIv.getApplication();
        User cand = app.getUser();

        String experienceStr = "2+ Years";
        String locationStr = app.getLocation() != null ? app.getLocation() : "Hyderabad, Telangana";
        String roundStr = currentIv.getRound() != null ? currentIv.getRound().name() : "Technical Round";
        String dateStr = currentIv.getScheduledAt() != null ? currentIv.getScheduledAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' hh:mm a")) : "";

        InterviewerCandidateDetailDto.CandidateOverviewDto overview = InterviewerCandidateDetailDto.CandidateOverviewDto.builder()
                .experience(experienceStr)
                .location(locationStr)
                .currentRole(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                .currentCompany("Technology Partner")
                .appliedPosition(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                .interviewRound(roundStr)
                .interviewDate(dateStr)
                .build();

        List<InterviewerCandidateDetailDto.CandidateInterviewHistoryDto> historyList = candidateInterviews.stream()
                .sorted(Comparator.comparing(Interview::getScheduledAt))
                .map(iv -> {
                    String interviewerName = iv.getInterviewer() != null ? iv.getInterviewer().getName() : (iv.getInterviewerName() != null ? iv.getInterviewerName() : "Lead Interviewer");
                    String hDate = iv.getScheduledAt() != null ? iv.getScheduledAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : "";
                    return InterviewerCandidateDetailDto.CandidateInterviewHistoryDto.builder()
                            .round(iv.getRound() != null ? iv.getRound().name() : "Interview Round")
                            .interviewer(interviewerName)
                            .date(hDate)
                            .score(iv.getStatus() == InterviewStatus.COMPLETED ? "Completed" : "Pending")
                            .recommendation(iv.getStatus() == InterviewStatus.COMPLETED ? "Proceed" : "Pending")
                            .status(iv.getStatus() != null ? iv.getStatus().name() : "Scheduled")
                            .build();
                }).toList();

        Long resumeId = app.getResumeDocumentId();
        String resumeUrl = resumeId != null ? "/api/v1/candidates/applications/" + app.getId() + "/resumes/" + resumeId + "/download" : null;

        InterviewerCandidateDetailDto.CandidateResumeBriefDto resume = InterviewerCandidateDetailDto.CandidateResumeBriefDto.builder()
                .summary("Demonstrated engineering proficiency in enterprise Java development, distributed systems, and backend design.")
                .experience(List.of(
                        InterviewerCandidateDetailDto.CandidateWorkExperienceDto.builder()
                                .role("Software Engineer")
                                .company("Enterprise Systems")
                                .period("2023 – Present")
                                .desc("Engineered microservices using Spring Boot, JPA, and PostgreSQL.")
                                .build()
                ))
                .education(List.of(
                        InterviewerCandidateDetailDto.CandidateEducationBriefDto.builder()
                                .degree("B.Tech in Computer Science")
                                .institution("University College of Engineering")
                                .year("2023")
                                .grade("8.5 CGPA")
                                .build()
                ))
                .skills(List.of("Java 21", "Spring Boot", "PostgreSQL", "REST APIs", "Docker", "Git", "Redis"))
                .projects(List.of(
                        InterviewerCandidateDetailDto.CandidateProjectBriefDto.builder()
                                .title("High Throughput Transaction Engine")
                                .desc("Architected resilient payment ingestion pipeline with transactional outbox pattern.")
                                .build()
                ))
                .certifications(List.of("Oracle Certified Professional: Java SE 17 Developer"))
                .resumeDocumentId(resumeId)
                .resumeDownloadUrl(resumeUrl)
                .build();

        InterviewerCandidateDetailDto.CandidateApplicationBriefDto appBrief = InterviewerCandidateDetailDto.CandidateApplicationBriefDto.builder()
                .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                .appliedDate(app.getAppliedDate() != null ? app.getAppliedDate().toString() : "Recent")
                .status(app.getStatus() != null ? app.getStatus().name() : "IN_REVIEW")
                .currentStage(roundStr)
                .recruiter("Lead Recruiter")
                .hiringManager("Hiring Manager")
                .timeline(List.of(
                        InterviewerCandidateDetailDto.TimelineStageDto.builder().stage("Applied").date("Completed").done(true).current(false).build(),
                        InterviewerCandidateDetailDto.TimelineStageDto.builder().stage("Screened").date("Completed").done(true).current(false).build(),
                        InterviewerCandidateDetailDto.TimelineStageDto.builder().stage(roundStr).date(dateStr).done(false).current(true).build()
                ))
                .build();

        return InterviewerCandidateDetailDto.builder()
                .id(cand.getId())
                .name(cand.getName() != null ? cand.getName() : cand.getEmail())
                .email(cand.getEmail())
                .phone("+91 Contact Masked")
                .appliedPosition(app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer")
                .status(currentIv.getStatus() != null ? currentIv.getStatus().name() : "SCHEDULED")
                .applicationId(app.getId())
                .interviewId(currentIv.getId())
                .overview(overview)
                .resume(resume)
                .application(appBrief)
                .interviewHistory(historyList)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getEvaluations(String tab, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        List<Interview> assigned = interviewRepository.findAll().stream()
                .filter(i -> isUserAssignedToInterview(i, currentUser))
                .toList();

        List<Map<String, Object>> pending = new ArrayList<>();
        List<Map<String, Object>> completed = new ArrayList<>();

        for (Interview iv : assigned) {
            JobApplication app = iv.getApplication();
            User cand = app != null ? app.getUser() : null;
            String candName = cand != null && cand.getName() != null ? cand.getName() : "Candidate";
            Long candId = cand != null ? cand.getId() : 0L;
            String jobTitle = app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer";
            String roundStr = iv.getRound() != null ? iv.getRound().name() : "Technical";
            String ivDate = iv.getScheduledAt() != null ? iv.getScheduledAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : "";

            Optional<InterviewEvaluation> evalOpt = interviewEvaluationRepository.findByInterviewIdAndInterviewerId(iv.getId(), currentUser.getId());

            if (evalOpt.isPresent()) {
                InterviewEvaluation eval = evalOpt.get();
                Map<String, Object> map = new HashMap<>();
                map.put("id", iv.getId());
                map.put("evaluationId", eval.getId());
                map.put("candidateId", candId);
                map.put("candidateName", candName);
                map.put("job", jobTitle);
                map.put("round", roundStr);
                map.put("score", eval.getOverallScore() + " / 5");
                map.put("recommendation", eval.getRecommendation() != null ? eval.getRecommendation().name() : "HIRE");
                map.put("submittedDate", eval.getSubmittedAt() != null ? eval.getSubmittedAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : ivDate);
                completed.add(map);
            } else if (iv.getStatus() == InterviewStatus.COMPLETED || iv.getScheduledAt().isBefore(LocalDateTime.now())) {
                boolean hasDraft = evaluationDraftRepository.existsByInterviewIdAndInterviewerId(iv.getId(), currentUser.getId());
                Map<String, Object> map = new HashMap<>();
                map.put("id", iv.getId());
                map.put("candidateId", candId);
                map.put("candidateName", candName);
                map.put("job", jobTitle);
                map.put("round", roundStr);
                map.put("interviewDate", ivDate);
                map.put("status", hasDraft ? "Draft Saved" : "Pending Scorecard");
                map.put("hasDraft", hasDraft);
                pending.add(map);
            }
        }

        Map<String, Object> result = new HashMap<>();
        String effectiveTab = tab != null ? tab.trim().toLowerCase() : "all";
        if ("pending".equals(effectiveTab)) {
            result.put("pending", pending);
            result.put("completed", Collections.emptyList());
        } else if ("completed".equals(effectiveTab)) {
            result.put("pending", Collections.emptyList());
            result.put("completed", completed);
        } else {
            result.put("pending", pending);
            result.put("completed", completed);
        }

        return result;
    }

    @Override
    @Transactional
    public InterviewEvaluationResponse submitEvaluation(Long interviewId, InterviewEvaluationRequest request, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        if (interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(interviewId, currentUser.getId())) {
            throw new DuplicateResourceException("You have already submitted an evaluation for this interview");
        }

        int sysScore = request.getSystemDesignScore() != null ? request.getSystemDesignScore() : 4;
        double avgScore = (request.getTechnicalScore() + request.getCommunicationScore() + request.getProblemSolvingScore() + sysScore) / 4.0;
        BigDecimal overallScore = BigDecimal.valueOf(avgScore).setScale(1, RoundingMode.HALF_UP);

        InterviewEvaluation evaluation = InterviewEvaluation.builder()
                .interview(interview)
                .interviewer(currentUser)
                .technicalScore(request.getTechnicalScore())
                .communicationScore(request.getCommunicationScore())
                .problemSolvingScore(request.getProblemSolvingScore())
                .systemDesignScore(sysScore)
                .overallScore(overallScore)
                .recommendation(request.getRecommendation())
                .feedback(request.getFeedback())
                .build();

        InterviewEvaluation saved = interviewEvaluationRepository.save(evaluation);

        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);

        evaluationDraftRepository.deleteByInterviewIdAndInterviewerId(interviewId, currentUser.getId());

        cacheInvalidationService.invalidateInterviewPrep(currentUser.getId(), null);
        cacheInvalidationService.invalidateInterviewDossier(interview.getId());

        return InterviewEvaluationResponse.builder()
                .id(saved.getId())
                .interviewId(interview.getId())
                .interviewerId(currentUser.getId())
                .interviewerName(currentUser.getName())
                .technicalScore(saved.getTechnicalScore())
                .communicationScore(saved.getCommunicationScore())
                .problemSolvingScore(saved.getProblemSolvingScore())
                .systemDesignScore(saved.getSystemDesignScore())
                .overallScore(saved.getOverallScore())
                .recommendation(saved.getRecommendation())
                .feedback(saved.getFeedback())
                .submittedAt(saved.getSubmittedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public Map<String, Object> saveEvaluationDraft(Long interviewId, Map<String, Object> draftData, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        String jsonStr;
        try {
            jsonStr = objectMapper.writeValueAsString(draftData != null ? draftData : Collections.emptyMap());
        } catch (Exception e) {
            jsonStr = "{}";
        }

        InterviewEvaluationDraft draft = evaluationDraftRepository.findByInterviewIdAndInterviewerId(interviewId, currentUser.getId())
                .orElseGet(() -> InterviewEvaluationDraft.builder()
                        .interview(interview)
                        .interviewer(currentUser)
                        .build());

        draft.setDraftDataJson(jsonStr);
        draft.setUpdatedAt(LocalDateTime.now());
        evaluationDraftRepository.save(draft);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Draft evaluation saved successfully");
        response.put("interviewId", interviewId);
        response.put("updatedAt", LocalDateTime.now().toString());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getEvaluationDraft(Long interviewId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        Optional<InterviewEvaluationDraft> draftOpt = evaluationDraftRepository.findByInterviewIdAndInterviewerId(interviewId, currentUser.getId());
        if (draftOpt.isPresent()) {
            try {
                return objectMapper.readValue(draftOpt.get().getDraftDataJson(), Map.class);
            } catch (Exception e) {
                return Collections.emptyMap();
            }
        }
        return Collections.emptyMap();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewEvaluationResponse getEvaluation(Long interviewId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        Optional<InterviewEvaluation> evalOpt = interviewEvaluationRepository.findByInterviewIdAndInterviewerId(interviewId, currentUser.getId());
        if (evalOpt.isPresent()) {
            InterviewEvaluation eval = evalOpt.get();
            return InterviewEvaluationResponse.builder()
                    .id(eval.getId())
                    .interviewId(interview.getId())
                    .interviewerId(eval.getInterviewer().getId())
                    .interviewerName(eval.getInterviewer().getName())
                    .technicalScore(eval.getTechnicalScore())
                    .communicationScore(eval.getCommunicationScore())
                    .problemSolvingScore(eval.getProblemSolvingScore())
                    .systemDesignScore(eval.getSystemDesignScore())
                    .overallScore(eval.getOverallScore())
                    .recommendation(eval.getRecommendation())
                    .feedback(eval.getFeedback())
                    .submittedAt(eval.getSubmittedAt())
                    .updatedAt(eval.getUpdatedAt())
                    .build();
        }

        Optional<InterviewEvaluationDraft> draftOpt = evaluationDraftRepository.findByInterviewIdAndInterviewerId(interviewId, currentUser.getId());
        if (draftOpt.isPresent()) {
            InterviewEvaluationDraft draft = draftOpt.get();
            try {
                Map<String, Object> map = objectMapper.readValue(draft.getDraftDataJson(), new TypeReference<Map<String, Object>>() {});
                return InterviewEvaluationResponse.builder()
                        .interviewId(interview.getId())
                        .interviewerId(currentUser.getId())
                        .interviewerName(currentUser.getName())
                        .feedback((String) map.get("feedback"))
                        .build();
            } catch (Exception ignored) {}
        }

        throw new ResourceNotFoundException("Evaluation not found for interview id: " + interviewId);
    }

    @Override
    @Transactional
    public InterviewNoteResponse addInterviewNote(Long interviewId, InterviewNoteRequest request, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        InterviewNote note = InterviewNote.builder()
                .interview(interview)
                .author(currentUser)
                .authorName(currentUser.getName() != null ? currentUser.getName() : currentUser.getEmail())
                .noteText(request.getText())
                .isPrivate(request.getIsPrivate() != null ? request.getIsPrivate() : true)
                .build();

        InterviewNote saved = interviewNoteRepository.save(note);

        return InterviewNoteResponse.builder()
                .id(saved.getId())
                .author(saved.getAuthorName())
                .text(saved.getNoteText())
                .date("Just now")
                .isPrivate(saved.getIsPrivate())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewNoteResponse> getInterviewNotes(Long interviewId, UserPrincipal principal) {
        User currentUser = getCurrentUser(principal);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewerAccess(interview, currentUser);

        List<InterviewNote> notes = interviewNoteRepository.findByInterviewIdOrderByCreatedAtDesc(interviewId);
        return notes.stream().map(n -> InterviewNoteResponse.builder()
                .id(n.getId())
                .author(n.getAuthorName())
                .text(n.getNoteText())
                .date(n.getCreatedAt() != null ? n.getCreatedAt().format(DateTimeFormatter.ofPattern("MMM dd, hh:mm a")) : "")
                .isPrivate(n.getIsPrivate())
                .build()
        ).toList();
    }

    private User getCurrentUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication required");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private boolean isUserAssignedToInterview(Interview interview, User user) {
        if (interview.getInterviewer() != null && interview.getInterviewer().getId().equals(user.getId())) {
            return true;
        }
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN ||
               user.getRole() == Role.COMPANY_OWNER || user.getRole() == Role.COMPANY_ADMIN ||
               user.getRole() == Role.RECRUITER;
    }

    private boolean isInterviewInCompany(Interview interview, Long companyId) {
        if (interview.getApplication() == null) return false;
        return Objects.equals(interview.getApplication().getCompanyId(), companyId);
    }

    private void validateCompanyMembershipIfPresent(Long userId, Long companyId) {
        if (companyId == null) return;
        boolean isMember = companyMemberRepository.findByUserIdAndCompanyId(userId, companyId)
                .filter(cm -> cm.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!isMember) {
            throw new UnauthorizedException("Access denied: You do not have active membership in company " + companyId);
        }
    }

    private void verifyInterviewerAccess(Interview interview, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN ||
            currentUser.getRole() == Role.COMPANY_OWNER || currentUser.getRole() == Role.COMPANY_ADMIN ||
            currentUser.getRole() == Role.RECRUITER) {
            return;
        }

        if (interview.getInterviewer() == null || !interview.getInterviewer().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Access denied: You are not assigned as the interviewer for interview ID " + interview.getId());
        }
    }
}
