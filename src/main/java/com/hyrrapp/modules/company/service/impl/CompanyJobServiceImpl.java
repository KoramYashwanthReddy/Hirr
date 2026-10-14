package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.dto.CompanyJobStatsDto;
import com.hyrrapp.modules.company.service.CompanyJobService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyJobServiceImpl implements CompanyJobService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;
    private final com.hyrrapp.modules.company.service.CompanyAccessPolicyService companyAccessPolicyService;

    @Override
    @Transactional
    public PageResponse<CompanyJobDto> getCompanyJobs(Long companyId, String search, String status, String department, String location, String sort, Pageable pageable) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOBS");

        String normStatus = (status == null || status.trim().isEmpty() || "all".equalsIgnoreCase(status)) ? "ALL" : status.toUpperCase();
        String normDept = (department == null || department.trim().isEmpty() || "all departments".equalsIgnoreCase(department)) ? "ALL" : department;
        String normLoc = (location == null || location.trim().isEmpty() || "all locations".equalsIgnoreCase(location)) ? "ALL" : location;
        String normSearch = (search == null || search.trim().isEmpty()) ? null : search.trim();

        // Handle custom sorting if requested
        Sort sortOrder = Sort.by(Sort.Direction.DESC, "createdAt");
        if ("recent".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.DESC, "createdAt");
        } else if ("title_asc".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.ASC, "title");
        } else if ("applications_desc".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.DESC, "applicationsCount");
        } else if ("status".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.ASC, "status");
        }

        Pageable sortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sortOrder);

        Page<JobPosting> page = jobPostingRepository.searchCompanyJobs(companyId, normSearch, normStatus, normDept, normLoc, sortedPageable);
        List<CompanyJobDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return PageResponse.of(new PageImpl<>(dtos, sortedPageable, page.getTotalElements()));
    }

    @Override
    @Transactional
    public CompanyJobStatsDto getCompanyJobStats(Long companyId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB_ANALYTICS");

        List<JobPosting> all = jobPostingRepository.findByCompanyId(companyId);
        int total = all.size();
        int active = (int) all.stream().filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus())).count();
        int paused = (int) all.stream().filter(j -> j.getStatus() != null && "PAUSED".equalsIgnoreCase(j.getStatus())).count();
        int closed = (int) all.stream().filter(j -> j.getStatus() != null && ("CLOSED".equalsIgnoreCase(j.getStatus()) || "ARCHIVED".equalsIgnoreCase(j.getStatus()))).count();
        int draft = (int) all.stream().filter(j -> j.getStatus() != null && "DRAFT".equalsIgnoreCase(j.getStatus())).count();

        String companyName = null;
        Company company = companyRepository.findById(companyId).orElse(null);
        if (company != null) {
            companyName = company.getName();
        }

        long appCount = 0;
        long hiresCount = 0;
        if (companyName != null && !companyName.trim().isEmpty()) {
            appCount = jobApplicationRepository.countByCompanyNameIgnoreCase(companyName);
            hiresCount = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(companyName, com.hyrrapp.modules.application.entity.ApplicationStatus.OFFER);
        }

        int sumApps = all.stream().mapToInt(j -> j.getApplicationsCount() != null ? j.getApplicationsCount() : 0).sum();
        int totalApps = (int) Math.max(appCount, sumApps);
        int totalHires = (int) hiresCount;
        int activePipeline = Math.max(0, totalApps - totalHires);

        return CompanyJobStatsDto.builder()
                .totalJobs(total)
                .totalJobsChange("0 vs last mo")
                .activeJobs(active)
                .activeJobsChange("0 vs last mo")
                .pausedJobs(paused)
                .pausedJobsChange("0 vs last mo")
                .closedJobs(closed)
                .closedJobsChange("0 vs last mo")
                .draftJobs(draft)
                .totalApplicants(totalApps)
                .activePipeline(activePipeline)
                .totalHires(totalHires)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyJobDto getJobDetails(Long companyId, Long jobId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB");
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        return mapToDto(job);
    }

    @Override
    @Transactional
    public CompanyJobDto createJob(Long companyId, CompanyJobDto dto, String currentUsername) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);

        String companyName = "HirrApp Technologies Private Limited";
        if (companyId != null) {
            Company c = companyRepository.findById(companyId).orElse(null);
            if (c != null && c.getName() != null && !c.getName().trim().isEmpty()) {
                companyName = c.getName();
            }
        }

        JobPosting job = JobPosting.builder()
                .companyId(companyId)
                .title(dto.getTitle() != null ? dto.getTitle() : "Untitled Job")
                .company(companyName)
                .department(dto.getDepartment() != null ? dto.getDepartment() : "Engineering")
                .location(dto.getLocation() != null ? dto.getLocation() : "Bangalore, KA")
                .employmentType(dto.getEmploymentType() != null ? dto.getEmploymentType() : "Full-time")
                .experienceLevel(dto.getExperienceLevel() != null ? dto.getExperienceLevel() : "Mid-level")
                .openingsCount(dto.getOpeningsCount() != null ? dto.getOpeningsCount() : 1)
                .status(dto.getStatus() != null ? dto.getStatus().toUpperCase() : "ACTIVE")
                .salaryRange(dto.getSalaryRange() != null ? dto.getSalaryRange() : "₹ 8,00,000 – 15,00,000 PA")
                .description(dto.getDescription() != null ? dto.getDescription() : "Key responsibilities and qualifications for this role.")
                .responsibilities(dto.getResponsibilities() != null ? dto.getResponsibilities() : "Build scalable UI components and APIs.")
                .skills(dto.getRequirements() != null ? dto.getRequirements() : "Java, Spring Boot, React, TypeScript")
                .postedBy(dto.getPostedBy() != null ? dto.getPostedBy() : (currentUsername != null ? currentUsername : "Koram Bhopal Reddy"))
                .applicationsCount(0)
                .requireResume(true)
                .autoReply(true)
                .build();

        JobPosting saved = jobPostingRepository.save(job);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto updateJob(Long companyId, Long jobId, CompanyJobDto dto) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        if (dto.getTitle() != null) job.setTitle(dto.getTitle());
        if (dto.getDepartment() != null) job.setDepartment(dto.getDepartment());
        if (dto.getLocation() != null) job.setLocation(dto.getLocation());
        if (dto.getEmploymentType() != null) job.setEmploymentType(dto.getEmploymentType());
        if (dto.getExperienceLevel() != null) job.setExperienceLevel(dto.getExperienceLevel());
        if (dto.getOpeningsCount() != null) job.setOpeningsCount(dto.getOpeningsCount());
        if (dto.getStatus() != null) job.setStatus(dto.getStatus().toUpperCase());
        if (dto.getSalaryRange() != null) job.setSalaryRange(dto.getSalaryRange());
        if (dto.getDescription() != null) job.setDescription(dto.getDescription());
        if (dto.getResponsibilities() != null) job.setResponsibilities(dto.getResponsibilities());
        if (dto.getRequirements() != null) job.setSkills(dto.getRequirements());

        JobPosting saved = jobPostingRepository.save(job);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto updateJobStatus(Long companyId, Long jobId, String status) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        job.setStatus(status.toUpperCase());
        JobPosting saved = jobPostingRepository.save(job);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteJob(Long companyId, Long jobId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        jobPostingRepository.delete(job);
    }

    private JobPosting getJobAndVerifyCompany(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        if (job.getCompanyId() == null || !job.getCompanyId().equals(companyId)) {
            throw new ResourceNotFoundException("Job posting " + jobId + " does not belong to company " + companyId);
        }
        return job;
    }

    private CompanyJobDto mapToDto(JobPosting job) {
        String reqCode = String.format("#HIRR-%03d", job.getId());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM d, yyyy");
        String formattedDate = job.getCreatedAt() != null ? job.getCreatedAt().format(formatter) : "Sep 6, 2025";

        Map<String, Integer> breakdown = new LinkedHashMap<>();
        int totalApps = job.getApplicationsCount() != null ? job.getApplicationsCount() : 0;
        int shortlisted = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.33)) : 0;
        int inReview = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.25)) : 0;
        int interviewed = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.16)) : 0;
        int hired = totalApps > 0 ? Math.max(0, (int) Math.round(totalApps * 0.06)) : 0;
        int rejected = totalApps > 0 ? Math.max(0, totalApps - (shortlisted + inReview + interviewed + hired)) : 0;

        breakdown.put("total", totalApps);
        breakdown.put("shortlisted", shortlisted);
        breakdown.put("inReview", inReview);
        breakdown.put("interviewed", interviewed);
        breakdown.put("hired", hired);
        breakdown.put("rejected", rejected);

        breakdown.put("Total Applications", totalApps);
        breakdown.put("Shortlisted", shortlisted);
        breakdown.put("In Review", inReview);
        breakdown.put("Interviewed", interviewed);
        breakdown.put("Hired", hired);
        breakdown.put("Rejected", rejected);

        return CompanyJobDto.builder()
                .id(job.getId())
                .reqCode(reqCode)
                .title(job.getTitle())
                .department(job.getDepartment() != null ? job.getDepartment() : "Engineering")
                .location(job.getLocation() != null ? job.getLocation() : "Bangalore, KA")
                .workMode(extractWorkMode(job.getLocation()))
                .employmentType(job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time")
                .experienceLevel(job.getExperienceLevel() != null ? job.getExperienceLevel() : "2 – 5 years")
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 2)
                .applicationsCount(totalApps)
                .status(job.getStatus() != null ? job.getStatus() : "ACTIVE")
                .createdOnFormatted(formattedDate)
                .createdAt(job.getCreatedAt())
                .salaryRange(job.getSalaryRange() != null ? job.getSalaryRange() : "₹ 8,00,000 – 15,00,000 PA")
                .currency("INR (₹)")
                .allowOnline(true)
                .allowReferrals(true)
                .description(job.getDescription() != null ? job.getDescription() : "Design and build high-performance web interfaces and modular UI systems.")
                .responsibilities(job.getResponsibilities() != null ? job.getResponsibilities() : "Develop user-facing features using React and TypeScript.")
                .requirements(job.getSkills() != null ? job.getSkills() : "React.js, TypeScript, Next.js, HTML5, CSS3, REST APIs")
                .postedBy(job.getPostedBy() != null ? job.getPostedBy() : "Koram Bhopal Reddy")
                .statusBreakdown(breakdown)
                .build();
    }

    private String extractWorkMode(String location) {
        if (location == null) return "Hybrid";
        String lower = location.toLowerCase();
        if (lower.contains("remote")) return "Remote";
        if (lower.contains("on-site") || lower.contains("onsite")) return "On-site";
        return "Hybrid";
    }

    @Override
    @Transactional
    public Map<String, Object> generateJobShareLink(Long companyId, Long jobId, String channel) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "SHARE_JOB");
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = jobPostingRepository.findById(jobId)
                .filter(found -> companyId.equals(found.getCompanyId()))
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found for this company"));

        Long effectiveJobId = job.getId();
        String title = job.getTitle() != null ? job.getTitle() : "Untitled Job";
        String reqCode = "REQ #HIR-" + String.format("%03d", job.getId());
        String department = job.getDepartment() != null ? job.getDepartment() : "Engineering";
        String location = job.getLocation() != null ? job.getLocation() : "Remote (India)";
        String status = job.getStatus() != null ? job.getStatus() : "DRAFT";

        job.setViewsCount((job.getViewsCount() != null ? job.getViewsCount() : 0) + 1);
        jobPostingRepository.save(job);

        String baseUrl = "https://hyrr.app";
        String sharePath = "/app/company-owner/recruitment/jobs/?job=" + java.net.URLEncoder.encode(title, java.nio.charset.StandardCharsets.UTF_8)
                + "&req=" + java.net.URLEncoder.encode(reqCode.replace("#", ""), java.nio.charset.StandardCharsets.UTF_8)
                + "&jobId=" + effectiveJobId;
        String fullShareUrl = baseUrl + sharePath;
        String shortUrl = baseUrl + "/j/" + effectiveJobId;
        String embedCode = "<iframe src=\"" + fullShareUrl + "&embed=true\" width=\"100%\" height=\"450\" frameborder=\"0\"></iframe>";
        String referralUrl = fullShareUrl + "&ref=" + (channel != null ? channel.toLowerCase() : "direct");
        String qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=220x220&margin=10&data=" + java.net.URLEncoder.encode(fullShareUrl, java.nio.charset.StandardCharsets.UTF_8);

        String encUrl = java.net.URLEncoder.encode(fullShareUrl, java.nio.charset.StandardCharsets.UTF_8);
        String shareText = "We're hiring: " + title + " (" + reqCode + ")! Apply online here:";
        String encText = java.net.URLEncoder.encode(shareText, java.nio.charset.StandardCharsets.UTF_8);

        Map<String, String> platformUrls = new HashMap<>();
        platformUrls.put("linkedin", "https://www.linkedin.com/sharing/share-offsite/?url=" + encUrl);
        platformUrls.put("twitter", "https://twitter.com/intent/tweet?text=" + encText + "&url=" + encUrl);
        platformUrls.put("whatsapp", "https://api.whatsapp.com/send?text=" + encText + "%20" + encUrl);
        platformUrls.put("telegram", "https://t.me/share/url?url=" + encUrl + "&text=" + encText);
        platformUrls.put("facebook", "https://www.facebook.com/sharer/sharer.php?u=" + encUrl);
        platformUrls.put("reddit", "https://www.reddit.com/submit?url=" + encUrl + "&title=" + encText);
        platformUrls.put("email", "mailto:?subject=" + java.net.URLEncoder.encode("Job Requisition: " + title, java.nio.charset.StandardCharsets.UTF_8)
                + "&body=" + java.net.URLEncoder.encode("Hi,\n\nI'm sharing an open job requisition with you:\n\nPosition: " + title + "\nLink: " + fullShareUrl + "\n\nBest regards,", java.nio.charset.StandardCharsets.UTF_8));

        Map<String, Object> response = new HashMap<>();
        response.put("jobId", effectiveJobId);
        response.put("reqCode", reqCode);
        response.put("title", title);
        response.put("department", department);
        response.put("location", location);
        response.put("status", status);
        response.put("shareUrl", fullShareUrl);
        response.put("shortUrl", shortUrl);
        response.put("referralUrl", referralUrl);
        response.put("embedCode", embedCode);
        response.put("qrCodeUrl", qrCodeUrl);
        response.put("channel", channel != null ? channel : "DIRECT_LINK");
        response.put("platformUrls", platformUrls);
        response.put("viewsCount", job.getViewsCount() != null ? job.getViewsCount() : 1);
        response.put("generatedAt", LocalDateTime.now().toString());

        return response;
    }
}
