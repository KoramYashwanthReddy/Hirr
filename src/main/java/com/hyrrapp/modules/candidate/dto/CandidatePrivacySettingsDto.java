package com.hyrrapp.modules.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidatePrivacySettingsDto {

    private Long candidateId;
    private String visibilityMode; // PUBLIC, AUTHENTICATED, PRIVATE
    private Boolean showEmail;
    private Boolean showPhone;
    private Boolean showResumes;
    private Boolean allowRecruiterDiscovery;
    private Boolean shareUpdates;
    private LocalDateTime updatedAt;
}
