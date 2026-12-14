package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserJobPreferencesJsonStore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/users/me/job-preferences")
@RequiredArgsConstructor
public class JobPreferenceController {

    private final UserJobPreferencesJsonStore jobPreferenceRepository;
    private final UserRepository userRepository;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobPreferenceDto {
        private Set<String> desiredJobTitles;
        private Set<String> workModes;
        private Set<String> preferredLocations;
        private Set<String> employmentTypes;
        private String noticePeriod;
        private String expectedSalary;
        private String startDate;
        private String visibility;
        private String jobCategory;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<JobPreferenceDto>> getJobPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Optional<UserJobPreference> prefOpt = jobPreferenceRepository.findByUserId(userPrincipal.getId());

        JobPreferenceDto dto;
        if (prefOpt.isPresent()) {
            UserJobPreference pref = prefOpt.get();
            dto = JobPreferenceDto.builder()
                    .desiredJobTitles(pref.getDesiredJobTitles() != null ? pref.getDesiredJobTitles() : new HashSet<>())
                    .workModes(pref.getWorkModes() != null ? pref.getWorkModes() : new HashSet<>())
                    .preferredLocations(pref.getPreferredLocations() != null ? pref.getPreferredLocations() : new HashSet<>())
                    .employmentTypes(pref.getEmploymentTypes() != null ? pref.getEmploymentTypes() : new HashSet<>())
                    .noticePeriod(pref.getNoticePeriod() != null ? pref.getNoticePeriod() : "")
                    .expectedSalary(pref.getExpectedSalary() != null ? pref.getExpectedSalary() : "")
                    .startDate(pref.getStartDate() != null ? pref.getStartDate() : "")
                    .visibility(pref.getVisibility() != null ? pref.getVisibility() : "everyone")
                    .jobCategory(pref.getJobCategory() != null ? pref.getJobCategory() : "")
                    .build();
        } else {
            dto = JobPreferenceDto.builder()
                    .desiredJobTitles(new HashSet<>())
                    .workModes(new HashSet<>())
                    .preferredLocations(new HashSet<>())
                    .employmentTypes(new HashSet<>())
                    .noticePeriod("")
                    .expectedSalary("")
                    .startDate("")
                    .visibility("everyone")
                    .jobCategory("")
                    .build();
        }

        return ResponseEntity.ok(ApiResponse.success("Job preferences retrieved successfully", dto));
    }

    @PutMapping
    @Transactional
    public ResponseEntity<ApiResponse<JobPreferenceDto>> saveJobPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody JobPreferenceDto request) {

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        UserJobPreference pref = jobPreferenceRepository.findByUserId(userPrincipal.getId())
                .orElseGet(() -> UserJobPreference.builder().user(user).build());

        pref.setJobCategory(request.getJobCategory() != null ? request.getJobCategory() : "Software Development");
        
        if (request.getDesiredJobTitles() != null) pref.setDesiredJobTitles(request.getDesiredJobTitles());
        if (request.getWorkModes() != null) pref.setWorkModes(request.getWorkModes());
        if (request.getPreferredLocations() != null) pref.setPreferredLocations(request.getPreferredLocations());
        if (request.getEmploymentTypes() != null) pref.setEmploymentTypes(request.getEmploymentTypes());
        
        pref.setNoticePeriod(request.getNoticePeriod());
        pref.setExpectedSalary(request.getExpectedSalary());
        pref.setStartDate(request.getStartDate());
        pref.setVisibility(request.getVisibility() != null ? request.getVisibility() : "everyone");

        UserJobPreference saved = jobPreferenceRepository.save(pref);

        JobPreferenceDto response = JobPreferenceDto.builder()
                .desiredJobTitles(saved.getDesiredJobTitles())
                .workModes(saved.getWorkModes())
                .preferredLocations(saved.getPreferredLocations())
                .employmentTypes(saved.getEmploymentTypes())
                .noticePeriod(saved.getNoticePeriod())
                .expectedSalary(saved.getExpectedSalary())
                .startDate(saved.getStartDate())
                .visibility(saved.getVisibility())
                .jobCategory(saved.getJobCategory())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Job preferences saved successfully", response));
    }

    @DeleteMapping
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteJobPreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        jobPreferenceRepository.findByUserId(userPrincipal.getId()).ifPresent(jobPreferenceRepository::delete);
        return ResponseEntity.ok(ApiResponse.success("Job preferences deleted successfully", null));
    }
}
