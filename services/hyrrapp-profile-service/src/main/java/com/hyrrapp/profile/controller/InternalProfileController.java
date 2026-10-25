package com.hyrrapp.profile.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.profile.dto.FullProfileDto;
import com.hyrrapp.profile.dto.SkillDto;
import com.hyrrapp.profile.entity.CandidateProfile;
import com.hyrrapp.profile.service.ProfileService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/v1/profile")
@RequiredArgsConstructor
public class InternalProfileController {

    private final ProfileService profileService;

    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<FullProfileDto>> getInternalProfile(@PathVariable Long userId) {
        FullProfileDto dto = profileService.getFullProfile(userId);
        return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", dto));
    }

    @GetMapping("/users/{userId}/skills")
    public ResponseEntity<ApiResponse<List<SkillDto>>> getInternalUserSkills(@PathVariable Long userId) {
        List<SkillDto> skills = profileService.getSkills(userId);
        return ResponseEntity.ok(ApiResponse.success("User skills retrieved successfully", skills));
    }

    @PostMapping("/users/{userId}/init")
    public ResponseEntity<ApiResponse<CandidateProfile>> initUserProfile(
            @PathVariable Long userId,
            @RequestBody(required = false) InitProfileRequest request) {
        String firstName = request != null ? request.getFirstName() : "Candidate";
        String lastName = request != null ? request.getLastName() : "User";
        String country = request != null ? request.getCountry() : "India";
        String state = request != null ? request.getState() : "Telangana";
        String city = request != null ? request.getCity() : "Hyderabad";

        CandidateProfile profile = profileService.initProfileForUser(userId, firstName, lastName, country, state, city);
        return ResponseEntity.ok(ApiResponse.success("Profile initialized successfully", profile));
    }

    @Data
    public static class InitProfileRequest {
        private String firstName;
        private String lastName;
        private String email;
        private String country;
        private String state;
        private String city;
    }
}
