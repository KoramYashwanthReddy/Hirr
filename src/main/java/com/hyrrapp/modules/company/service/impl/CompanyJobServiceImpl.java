package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.dto.CompanyJobStatsDto;
import com.hyrrapp.modules.company.service.CompanyJobService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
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

    @Override
    @Transactional
    public PageResponse<CompanyJobDto> getCompanyJobs(Long companyId, String search, String status, String department, String location, String sort, Pageable pageable) {
        ensureInitialJobsSeeded(companyId);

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
        ensureInitialJobsSeeded(companyId);

        List<JobPosting> all = jobPostingRepository.findByCompanyId(companyId);
        int total = all.size();
        int active = (int) all.stream().filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus())).count();
        int paused = (int) all.stream().filter(j -> "PAUSED".equalsIgnoreCase(j.getStatus())).count();
        int closed = (int) all.stream().filter(j -> "CLOSED".equalsIgnoreCase(j.getStatus())).count();
        int draft = (int) all.stream().filter(j -> "DRAFT".equalsIgnoreCase(j.getStatus())).count();

        return CompanyJobStatsDto.builder()
                .totalJobs(total)
                .totalJobsChange("+6 vs last month")
                .activeJobs(active)
                .activeJobsChange("+3 vs last month")
                .pausedJobs(paused)
                .pausedJobsChange("-2 vs last month")
                .closedJobs(closed)
                .closedJobsChange("+1 vs last month")
                .draftJobs(draft)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyJobDto getJobDetails(Long companyId, Long jobId) {
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        return mapToDto(job);
    }

    @Override
    @Transactional
    public CompanyJobDto createJob(Long companyId, CompanyJobDto dto, String currentUsername) {
        JobPosting job = JobPosting.builder()
                .companyId(companyId)
                .title(dto.getTitle() != null ? dto.getTitle() : "Untitled Job")
                .company("HirrApp Workspace")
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
                .postedBy(currentUsername != null ? currentUsername : "Koram Bhopal Reddy")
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
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        job.setStatus(status.toUpperCase());
        JobPosting saved = jobPostingRepository.save(job);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteJob(Long companyId, Long jobId) {
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        jobPostingRepository.delete(job);
    }

    private JobPosting getJobAndVerifyCompany(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        if (job.getCompanyId() != null && companyId != null && !job.getCompanyId().equals(companyId)) {
            throw new ResourceNotFoundException("Job posting " + jobId + " does not belong to company " + companyId);
        }
        if (job.getCompanyId() == null && companyId != null) {
            job.setCompanyId(companyId);
            jobPostingRepository.save(job);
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

    private synchronized void ensureInitialJobsSeeded(Long companyId) {
        Long targetId = companyId != null ? companyId : 1L;

        List<JobPosting> allUnassigned = jobPostingRepository.findAll().stream()
                .filter(j -> j.getCompanyId() == null)
                .collect(Collectors.toList());
        if (!allUnassigned.isEmpty()) {
            allUnassigned.forEach(j -> j.setCompanyId(targetId));
            jobPostingRepository.saveAll(allUnassigned);
        }

        if (jobPostingRepository.countByCompanyId(targetId) > 0) return;

        log.info("Seeding initial 8 sample job postings for companyId: {}", targetId);

        List<JobPosting> seedList = List.of(
                JobPosting.builder().companyId(targetId).title("Frontend Developer").company("HirrApp").department("Engineering").location("Bangalore, KA (Remote)").employmentType("Full-time").experienceLevel("2 – 5 years").openingsCount(3).applicationsCount(48).status("ACTIVE").salaryRange("₹ 8,00,000 – 15,00,000 PA").skills("React, TypeScript, Next.js").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("Backend Developer").company("HirrApp").department("Engineering").location("Hyderabad, TS (Hybrid)").employmentType("Full-time").experienceLevel("3 – 6 years").openingsCount(2).applicationsCount(32).status("ACTIVE").salaryRange("₹ 10,00,000 – 18,00,000 PA").skills("Java, Spring Boot, PostgreSQL").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("UI/UX Designer").company("HirrApp").department("Design").location("Bangalore, KA (On-site)").employmentType("Full-time").experienceLevel("2 – 4 years").openingsCount(1).applicationsCount(18).status("ACTIVE").salaryRange("₹ 7,50,000 – 12,00,000 PA").skills("Figma, User Research, Wireframing").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("Product Manager").company("HirrApp").department("Product").location("Remote (Remote)").employmentType("Full-time").experienceLevel("4 – 8 years").openingsCount(1).applicationsCount(27).status("PAUSED").salaryRange("₹ 16,00,000 – 25,00,000 PA").skills("Product Strategy, Agile, Analytics").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("QA Engineer").company("HirrApp").department("Engineering").location("Pune, MH (Hybrid)").employmentType("Full-time").experienceLevel("2 – 5 years").openingsCount(2).applicationsCount(14).status("ACTIVE").salaryRange("₹ 6,00,000 – 10,00,000 PA").skills("Selenium, JUnit, Automation Testing").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("DevOps Engineer").company("HirrApp").department("Engineering").location("Chennai, TN (On-site)").employmentType("Full-time").experienceLevel("3 – 7 years").openingsCount(1).applicationsCount(9).status("DRAFT").salaryRange("₹ 12,00,000 – 20,00,000 PA").skills("Docker, Kubernetes, AWS, CI/CD").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("Data Analyst").company("HirrApp").department("Data").location("Bangalore, KA (Hybrid)").employmentType("Full-time").experienceLevel("2 – 4 years").openingsCount(2).applicationsCount(36).status("ACTIVE").salaryRange("₹ 8,50,000 – 14,00,000 PA").skills("SQL, Python, Tableau, PowerBI").postedBy("Koram Bhopal Reddy").build(),
                JobPosting.builder().companyId(targetId).title("HR Executive").company("HirrApp").department("Human Resources").location("Hyderabad, TS (On-site)").employmentType("Full-time").experienceLevel("1 – 3 years").openingsCount(1).applicationsCount(12).status("CLOSED").salaryRange("₹ 4,50,000 – 7,00,000 PA").skills("Recruitment, Onboarding, Employee Relations").postedBy("Koram Bhopal Reddy").build()
        );

        jobPostingRepository.saveAll(seedList);
    }
}
