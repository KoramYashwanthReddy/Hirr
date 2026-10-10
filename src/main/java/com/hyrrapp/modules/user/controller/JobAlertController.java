package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.entity.JobAlert;
import com.hyrrapp.modules.user.repository.JobAlertRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/job-alerts")
@RequiredArgsConstructor
public class JobAlertController {

    private final JobAlertRepository jobAlertRepository;
    private final UserRepository userRepository;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobAlertDto {
        private Long id;
        private String title;
        private String location;
        private String frequency;
        private String notificationType;
        private String status;
    }

    @GetMapping
    @Transactional
    public ResponseEntity<ApiResponse<List<JobAlertDto>>> getJobAlerts(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<JobAlert> alerts = jobAlertRepository.findByUserIdOrderByCreatedAtDesc(userPrincipal.getId());

        // Initialize default alerts if none exist for user
        if (alerts.isEmpty()) {
            User user = userRepository.findById(userPrincipal.getId()).orElse(null);
            if (user != null) {
                JobAlert a1 = JobAlert.builder().user(user).title("Junior Java Developer").location("Bengaluru, Karnataka, India (within 25 miles)").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a2 = JobAlert.builder().user(user).title("Junior Java Developer").location("Hyderabad, Telangana, India (within 25 miles)").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a3 = JobAlert.builder().user(user).title("Frontend Developer").location("Bengaluru, Karnataka, India (within 25 miles)").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a4 = JobAlert.builder().user(user).title("Frontend Developer").location("Pune City, Maharashtra, India (within 25 miles)").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();
                JobAlert a5 = JobAlert.builder().user(user).title("Frontend Developer").location("Hyderabad, Telangana, India (within 25 miles)").frequency("daily").notificationType("email_and_notification").status("ACTIVE").build();

                alerts = jobAlertRepository.saveAll(List.of(a1, a2, a3, a4, a5));
            }
        }

        List<JobAlertDto> dtos = alerts.stream().map(a -> JobAlertDto.builder()
                .id(a.getId())
                .title(a.getTitle())
                .location(a.getLocation())
                .frequency(a.getFrequency())
                .notificationType(a.getNotificationType())
                .status(a.getStatus())
                .build()).toList();

        return ResponseEntity.ok(ApiResponse.success("Job alerts retrieved successfully", dtos));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<JobAlertDto>> createJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody JobAlertDto request) {

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        JobAlert alert = JobAlert.builder()
                .user(user)
                .title(request.getTitle() != null ? request.getTitle() : "Software Engineer")
                .location(request.getLocation() != null ? request.getLocation() : "Remote / India")
                .frequency(request.getFrequency() != null ? request.getFrequency() : "daily")
                .notificationType(request.getNotificationType() != null ? request.getNotificationType() : "email_and_notification")
                .status("ACTIVE")
                .build();

        JobAlert saved = jobAlertRepository.save(alert);

        JobAlertDto response = JobAlertDto.builder()
                .id(saved.getId())
                .title(saved.getTitle())
                .location(saved.getLocation())
                .frequency(saved.getFrequency())
                .notificationType(saved.getNotificationType())
                .status(saved.getStatus())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Job alert created successfully", response));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<JobAlertDto>> updateJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody JobAlertDto request) {

        JobAlert alert = jobAlertRepository.findByIdAndUserId(id, userPrincipal.getId())
                .orElseThrow(() -> new RuntimeException("Job alert not found with id: " + id));

        if (request.getTitle() != null) alert.setTitle(request.getTitle());
        if (request.getLocation() != null) alert.setLocation(request.getLocation());
        if (request.getFrequency() != null) alert.setFrequency(request.getFrequency());
        if (request.getNotificationType() != null) alert.setNotificationType(request.getNotificationType());
        if (request.getStatus() != null) alert.setStatus(request.getStatus());

        JobAlert updated = jobAlertRepository.save(alert);

        JobAlertDto response = JobAlertDto.builder()
                .id(updated.getId())
                .title(updated.getTitle())
                .location(updated.getLocation())
                .frequency(updated.getFrequency())
                .notificationType(updated.getNotificationType())
                .status(updated.getStatus())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Job alert updated successfully", response));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {

        jobAlertRepository.deleteByIdAndUserId(id, userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Job alert deleted successfully", null));
    }
}
